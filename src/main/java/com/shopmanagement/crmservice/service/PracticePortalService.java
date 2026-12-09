package com.shopmanagement.crmservice.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.PracticePaymentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticePortalUserEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticePaymentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticePortalUserRepository;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Client portal foundation: CLIENT users see only their linked firm client record. Staff manage
 * portal user links. Not a full production portal product — scoped read + vault upload + requests.
 */
@Service
public class PracticePortalService {

  private final PracticePortalUserRepository portalUserRepository;
  private final CrmAccountRepository accountRepository;
  private final PracticePaymentRepository paymentRepository;
  private final AccountContactService accountContactService;
  private final PracticeInvoiceService invoiceService;
  private final PracticeAssignmentService assignmentService;
  private final PracticeDocumentService documentService;
  private final PracticeDocumentRequestService documentRequestService;
  private final PracticeAuditService auditService;

  public PracticePortalService(
      PracticePortalUserRepository portalUserRepository,
      CrmAccountRepository accountRepository,
      PracticePaymentRepository paymentRepository,
      AccountContactService accountContactService,
      PracticeInvoiceService invoiceService,
      PracticeAssignmentService assignmentService,
      PracticeDocumentService documentService,
      PracticeDocumentRequestService documentRequestService,
      PracticeAuditService auditService) {
    this.portalUserRepository = portalUserRepository;
    this.accountRepository = accountRepository;
    this.paymentRepository = paymentRepository;
    this.accountContactService = accountContactService;
    this.invoiceService = invoiceService;
    this.assignmentService = assignmentService;
    this.documentService = documentService;
    this.documentRequestService = documentRequestService;
    this.auditService = auditService;
  }

  // —— Staff: portal user links ——

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listPortalUsers(Long accountId) {
    String tenantId = TenantIds.require();
    List<PracticePortalUserEntity> rows =
        accountId == null
            ? portalUserRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId)
            : portalUserRepository.findByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    return rows.stream().map(this::toPortalUser).toList();
  }

  @Transactional
  public Map<String, Object> linkPortalUser(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = asLong(body.get("accountId"));
    if (accountId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountId required");
    }
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    String rawUserId = str(body.get("userId"));
    if (rawUserId == null || rawUserId.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "userId required");
    }
    final String userId = rawUserId.trim();
    portalUserRepository
        .findByTenantIdAndUserIdAndDeletedAtIsNull(tenantId, userId)
        .ifPresent(
            existing -> {
              throw new ResponseStatusException(
                  HttpStatus.CONFLICT, "Portal user already linked: " + userId);
            });
    PracticePortalUserEntity e = new PracticePortalUserEntity();
    e.setTenantId(tenantId);
    e.setAccountId(accountId);
    e.setUserId(userId);
    e.setDisplayName(str(body.get("displayName")));
    e.setEmail(str(body.get("email")));
    e.setActive(body.get("active") == null || Boolean.parseBoolean(String.valueOf(body.get("active"))));
    PracticePortalUserEntity saved = portalUserRepository.save(e);
    auditService.record(
        "PORTAL_USER",
        saved.getId(),
        "LINK",
        "Portal user linked: " + userId + " → account " + accountId,
        toPortalUser(saved));
    return toPortalUser(saved);
  }

  @Transactional
  public Map<String, Object> updatePortalUser(Long id, Map<String, Object> body) {
    PracticePortalUserEntity e = requirePortalUser(id);
    if (body.containsKey("displayName")) {
      e.setDisplayName(str(body.get("displayName")));
    }
    if (body.containsKey("email")) {
      e.setEmail(str(body.get("email")));
    }
    if (body.containsKey("active")) {
      e.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
    }
    e.touch();
    PracticePortalUserEntity saved = portalUserRepository.save(e);
    auditService.record(
        "PORTAL_USER", saved.getId(), "UPDATE", "Portal user updated: " + saved.getUserId(), toPortalUser(saved));
    return toPortalUser(saved);
  }

  @Transactional
  public Map<String, Object> unlinkPortalUser(Long id) {
    PracticePortalUserEntity e = requirePortalUser(id);
    e.softDelete();
    portalUserRepository.save(e);
    auditService.record(
        "PORTAL_USER", id, "UNLINK", "Portal user unlinked: " + e.getUserId(), Map.of());
    return Map.of("id", id, "deleted", true);
  }

  // —— Client portal (scoped) ——

  @Transactional(readOnly = true)
  public Map<String, Object> me() {
    PracticePortalUserEntity link = requireCurrentPortalLink();
    Map<String, Object> account = accountContactService.getAccount(link.getAccountId());
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("portalUser", toPortalUser(link));
    out.put("profile", account);
    out.put("role", "CLIENT");
    out.put("scope", "OWN_ACCOUNT_ONLY");
    out.put("stub", false);
    out.put("phase", 7);
    auditService.record(
        "PORTAL",
        link.getAccountId(),
        "VIEW_PROFILE",
        "Portal profile viewed",
        Map.of("accountId", link.getAccountId()));
    return out;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> myInvoices() {
    Long accountId = requireCurrentAccountId();
    auditService.record(
        "PORTAL", accountId, "VIEW_INVOICES", "Portal invoices listed", Map.of("accountId", accountId));
    return invoiceService.list(accountId, null);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> myPayments() {
    Long accountId = requireCurrentAccountId();
    List<PracticePaymentEntity> rows =
        paymentRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByPaymentDateDescIdDesc(
            TenantIds.require(), accountId);
    auditService.record(
        "PORTAL", accountId, "VIEW_PAYMENTS", "Portal payments listed", Map.of("accountId", accountId));
    List<Map<String, Object>> out = new ArrayList<>();
    for (PracticePaymentEntity p : rows) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", p.getId());
      m.put("invoiceId", p.getInvoiceId());
      m.put("accountId", p.getAccountId());
      m.put("receiptNumber", p.getReceiptNumber());
      m.put("amount", p.getAmount());
      m.put("paymentDate", p.getPaymentDate() == null ? null : p.getPaymentDate().toString());
      m.put("method", p.getMethod());
      m.put("reference", p.getReference());
      out.add(m);
    }
    return out;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> myAssignments() {
    Long accountId = requireCurrentAccountId();
    auditService.record(
        "PORTAL",
        accountId,
        "VIEW_ASSIGNMENTS",
        "Portal assignment status listed",
        Map.of("accountId", accountId));
    return assignmentService.list(accountId, null, null);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> myDocuments() {
    Long accountId = requireCurrentAccountId();
    auditService.record(
        "PORTAL", accountId, "VIEW_DOCS", "Portal documents listed", Map.of("accountId", accountId));
    return documentService.listDocuments(accountId, null, null);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> myDocumentRequests() {
    Long accountId = requireCurrentAccountId();
    auditService.record(
        "PORTAL",
        accountId,
        "VIEW_DOC_REQUESTS",
        "Portal document requests listed",
        Map.of("accountId", accountId));
    return documentRequestService.list(accountId, null);
  }

  @Transactional
  public Map<String, Object> uploadDocument(Map<String, Object> body) {
    Long accountId = requireCurrentAccountId();
    Map<String, Object> payload = new LinkedHashMap<>(body == null ? Map.of() : body);
    payload.put("accountId", accountId);
    if (payload.get("uploadedBy") == null) {
      payload.put("uploadedBy", TenantIds.currentUserOrDemo());
    }
    Map<String, Object> saved = documentService.uploadJson(payload);
    auditService.record(
        "PORTAL",
        accountId,
        "UPLOAD_DOC",
        "Portal document uploaded into vault",
        Map.of("accountId", accountId, "documentId", saved.get("id")));
    return saved;
  }

  private Long requireCurrentAccountId() {
    return requireCurrentPortalLink().getAccountId();
  }

  private PracticePortalUserEntity requireCurrentPortalLink() {
    String userId = TenantIds.currentUserOrNull();
    if (userId == null || userId.isBlank()) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "X-User-Id required for portal");
    }
    String role = TenantContextFilter.getCurrentAuthRole();
    if (role != null
        && !role.isBlank()
        && !"CLIENT".equalsIgnoreCase(role)
        && !"PORTAL".equalsIgnoreCase(role)) {
      // Staff may preview portal as a specific userId via header only when linked; still require link.
    }
    return portalUserRepository
        .findByTenantIdAndUserIdAndActiveTrueAndDeletedAtIsNull(TenantIds.require(), userId.trim())
        .orElseThrow(
            () ->
                new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "No active portal link for user — client sees only own firm-linked record"));
  }

  private PracticePortalUserEntity requirePortalUser(Long id) {
    return portalUserRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Portal user not found"));
  }

  private Map<String, Object> toPortalUser(PracticePortalUserEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("accountId", e.getAccountId());
    m.put("userId", e.getUserId());
    m.put("displayName", e.getDisplayName());
    m.put("email", e.getEmail());
    m.put("active", e.isActive());
    return m;
  }

  private static String str(Object o) {
    if (o == null) {
      return null;
    }
    String s = String.valueOf(o).trim();
    return s.isEmpty() ? null : s;
  }

  private static Long asLong(Object o) {
    if (o == null) {
      return null;
    }
    if (o instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
