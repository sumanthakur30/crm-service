package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmContactEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmContactRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Insurance policy book (IV-1). Additive — does not touch retail ERP lead convert.
 */
@Service
public class PolicyService {

  private static final Set<String> STATUSES =
      Set.of("DRAFT", "ACTIVE", "LAPSED", "CANCELLED", "EXPIRED", "RENEWED");
  private static final Set<String> FREQUENCIES =
      Set.of("MONTHLY", "QUARTERLY", "HALF_YEARLY", "YEARLY");
  private static final Set<String> RENEWAL_WINDOWS = Set.of("ALL", "DUE", "UPCOMING", "PAST_DUE");
  private static final int DUE_WITHIN_DAYS = 7;

  private final CrmPolicyRepository policyRepository;
  private final CrmAccountRepository accountRepository;
  private final CrmContactRepository contactRepository;
  private final TimelineService timelineService;
  private final PolicyRenewalService policyRenewalService;
  private final CommissionService commissionService;

  public PolicyService(
      CrmPolicyRepository policyRepository,
      CrmAccountRepository accountRepository,
      CrmContactRepository contactRepository,
      TimelineService timelineService,
      PolicyRenewalService policyRenewalService,
      CommissionService commissionService) {
    this.policyRepository = policyRepository;
    this.accountRepository = accountRepository;
    this.contactRepository = contactRepository;
    this.timelineService = timelineService;
    this.policyRenewalService = policyRenewalService;
    this.commissionService = commissionService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String status, Long accountId, String renewalWindow, String q) {
    String tenantId = TenantIds.require();
    String normalizedStatus = blankToNull(status) == null ? null : normalizeStatus(status);
    List<CrmPolicyEntity> rows;
    if (accountId != null && normalizedStatus != null) {
      rows =
          policyRepository.findByTenantIdAndAccountIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId, normalizedStatus);
    } else if (accountId != null) {
      rows =
          policyRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId);
    } else if (normalizedStatus != null) {
      rows =
          policyRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, normalizedStatus);
    } else {
      rows = policyRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    }

    String window = normalizeRenewalWindow(renewalWindow);
    String query = blankToNull(q);
    LocalDate today = LocalDate.now();
    List<Map<String, Object>> out = new ArrayList<>();
    for (CrmPolicyEntity p : rows) {
      if (!matchesRenewalWindow(p, window, today)) {
        continue;
      }
      if (query != null && !matchesQuery(p, query)) {
        continue;
      }
      out.add(toMap(p));
    }
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = longReq(body, "accountId");
    requireAccount(tenantId, accountId);

    CrmPolicyEntity p = new CrmPolicyEntity();
    p.setTenantId(tenantId);
    p.setAccountId(accountId);
    applyMutableFields(p, body, true);
    if (blankToNull(str(body.get("status"))) != null) {
      p.setStatus(normalizeStatus(str(body.get("status"))));
    } else {
      p.setStatus("DRAFT");
    }
    ensureUniquePolicyNumber(tenantId, p.getPolicyNumber(), null);
    p = policyRepository.save(p);

    timelineService.recordEvent(
        "POLICY",
        p.getId(),
        "POLICY_CREATED",
        "Insurance policy created"
            + (p.getPolicyNumber() == null ? "" : (" · " + p.getPolicyNumber())),
        Map.of("accountId", accountId, "status", p.getStatus()));
    timelineService.recordEvent(
        "ACCOUNT",
        accountId,
        "POLICY_LINKED",
        "Policy #" + p.getId() + " linked",
        Map.of("policyId", p.getId()));
    return toMap(p);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    CrmPolicyEntity p = require(id);
    if (body.containsKey("accountId")) {
      Long accountId = longReq(body, "accountId");
      requireAccount(p.getTenantId(), accountId);
      p.setAccountId(accountId);
    }
    applyMutableFields(p, body, false);
    if (body.containsKey("status")) {
      p.setStatus(normalizeStatus(req(body, "status")));
    }
    ensureUniquePolicyNumber(p.getTenantId(), p.getPolicyNumber(), p.getId());
    p.touch();
    p = policyRepository.save(p);
    timelineService.recordEvent(
        "POLICY",
        p.getId(),
        "POLICY_UPDATED",
        "Insurance policy updated",
        Map.of("status", p.getStatus()));
    return toMap(p);
  }

  @Transactional
  public Map<String, Object> activate(Long id) {
    CrmPolicyEntity p = require(id);
    if ("ACTIVE".equals(p.getStatus())) {
      return toMap(p);
    }
    if (!"DRAFT".equals(p.getStatus()) && !"EXPIRED".equals(p.getStatus()) && !"LAPSED".equals(p.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Only DRAFT, EXPIRED, or LAPSED policies can be activated");
    }
    p.setStatus("ACTIVE");
    if (p.getStartDate() == null) {
      p.setStartDate(LocalDate.now());
    }
    if (p.getNextRenewalDate() == null && p.getEndDate() != null) {
      p.setNextRenewalDate(p.getEndDate());
    }
    p.touch();
    p = policyRepository.save(p);
    timelineService.recordEvent(
        "POLICY",
        p.getId(),
        "POLICY_ACTIVATED",
        "Insurance policy activated",
        Map.of("status", "ACTIVE"));
    if (p.getNextRenewalDate() != null) {
      policyRenewalService.ensureOpenForPolicy(p.getId());
    }
    commissionService.calcOnActivate(p);
    return toMap(p);
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    CrmPolicyEntity p = require(id);
    p.softDelete();
    policyRepository.save(p);
    timelineService.recordEvent(
        "POLICY", p.getId(), "POLICY_DELETED", "Insurance policy soft-deleted", Map.of());
    Map<String, Object> m = toMap(p);
    m.put("deleted", true);
    return m;
  }

  private void applyMutableFields(CrmPolicyEntity p, Map<String, Object> body, boolean creating) {
    if (body.containsKey("contactId") || creating) {
      Long contactId = longOrNull(body.get("contactId"));
      if (contactId != null) {
        requireContactForAccount(p.getTenantId(), p.getAccountId(), contactId);
      }
      p.setContactId(contactId);
    }
    if (body.containsKey("leadId")) {
      p.setLeadId(longOrNull(body.get("leadId")));
    }
    if (body.containsKey("opportunityId")) {
      p.setOpportunityId(longOrNull(body.get("opportunityId")));
    }
    if (body.containsKey("policyNumber") || creating) {
      p.setPolicyNumber(blankToNull(str(body.get("policyNumber"))));
    }
    if (body.containsKey("insurerCode") || creating) {
      p.setInsurerCode(blankToNull(str(body.get("insurerCode"))));
    }
    if (body.containsKey("productType") || creating) {
      p.setProductType(blankToNull(str(body.get("productType"))));
    }
    if (body.containsKey("premiumAmount")) {
      p.setPremiumAmount(decimalOrNull(body.get("premiumAmount")));
    }
    if (body.containsKey("sumInsured")) {
      p.setSumInsured(decimalOrNull(body.get("sumInsured")));
    }
    if (body.containsKey("currency")) {
      String currency = blankToNull(str(body.get("currency")));
      p.setCurrency(currency == null ? "INR" : currency.toUpperCase(Locale.ROOT));
    }
    if (body.containsKey("premiumFrequency") || creating) {
      String freq = blankToNull(str(body.get("premiumFrequency")));
      p.setPremiumFrequency(freq == null ? "YEARLY" : normalizeFrequency(freq));
    }
    if (body.containsKey("startDate")) {
      p.setStartDate(dateOrNull(body.get("startDate")));
    }
    if (body.containsKey("endDate")) {
      p.setEndDate(dateOrNull(body.get("endDate")));
    }
    if (body.containsKey("nextRenewalDate")) {
      p.setNextRenewalDate(dateOrNull(body.get("nextRenewalDate")));
    } else if (creating && p.getNextRenewalDate() == null && p.getEndDate() != null) {
      p.setNextRenewalDate(p.getEndDate());
    }
    if (body.containsKey("ownerUserId") || creating) {
      String owner = blankToNull(str(body.get("ownerUserId")));
      p.setOwnerUserId(owner != null ? owner : TenantIds.currentUserOrNull());
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      p.setAttributes(copy);
    }
    if (body.get("externalRefs") instanceof Map<?, ?> refs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      refs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      p.setExternalRefs(copy);
    }
  }

  private void requireAccount(String tenantId, Long accountId) {
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Account not found"));
  }

  private void requireContactForAccount(String tenantId, Long accountId, Long contactId) {
    CrmContactEntity contact =
        contactRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, contactId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Contact not found"));
    if (contact.getAccountId() != null && !contact.getAccountId().equals(accountId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Contact does not belong to the policy account");
    }
  }

  private void ensureUniquePolicyNumber(String tenantId, String policyNumber, Long excludeId) {
    if (policyNumber == null || policyNumber.isBlank()) {
      return;
    }
    policyRepository
        .findByTenantIdAndPolicyNumberAndDeletedAtIsNull(tenantId, policyNumber)
        .ifPresent(
            existing -> {
              if (excludeId == null || !existing.getId().equals(excludeId)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "policyNumber already exists for this tenant");
              }
            });
  }

  private CrmPolicyEntity require(Long id) {
    String tenantId = TenantIds.require();
    return policyRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Policy not found"));
  }

  private static boolean matchesRenewalWindow(CrmPolicyEntity p, String window, LocalDate today) {
    if ("ALL".equals(window)) {
      return true;
    }
    LocalDate renewal = p.getNextRenewalDate();
    if (renewal == null) {
      return false;
    }
    return switch (window) {
      case "PAST_DUE" -> renewal.isBefore(today);
      case "DUE" -> {
        LocalDate end = today.plusDays(DUE_WITHIN_DAYS);
        yield !renewal.isBefore(today) && !renewal.isAfter(end);
      }
      case "UPCOMING" -> renewal.isAfter(today.plusDays(DUE_WITHIN_DAYS));
      default -> true;
    };
  }

  private static boolean matchesQuery(CrmPolicyEntity p, String q) {
    String needle = q.toLowerCase(Locale.ROOT);
    return contains(p.getPolicyNumber(), needle)
        || contains(p.getInsurerCode(), needle)
        || contains(p.getProductType(), needle)
        || contains(p.getOwnerUserId(), needle);
  }

  private static boolean contains(String value, String needle) {
    return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
  }

  static Map<String, Object> toMap(CrmPolicyEntity p) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.getId());
    m.put("accountId", p.getAccountId());
    m.put("contactId", p.getContactId());
    m.put("leadId", p.getLeadId());
    m.put("opportunityId", p.getOpportunityId());
    m.put("policyNumber", p.getPolicyNumber());
    m.put("insurerCode", p.getInsurerCode());
    m.put("productType", p.getProductType());
    m.put("status", p.getStatus());
    m.put("premiumAmount", p.getPremiumAmount());
    m.put("sumInsured", p.getSumInsured());
    m.put("currency", p.getCurrency());
    m.put("premiumFrequency", p.getPremiumFrequency());
    m.put("startDate", p.getStartDate() == null ? null : p.getStartDate().toString());
    m.put("endDate", p.getEndDate() == null ? null : p.getEndDate().toString());
    m.put(
        "nextRenewalDate",
        p.getNextRenewalDate() == null ? null : p.getNextRenewalDate().toString());
    m.put("ownerUserId", p.getOwnerUserId());
    m.put("attributes", p.getAttributes() == null ? Map.of() : p.getAttributes());
    m.put("externalRefs", p.getExternalRefs() == null ? Map.of() : p.getExternalRefs());
    m.put("createdAt", p.getCreatedAt() == null ? null : p.getCreatedAt().toString());
    m.put("updatedAt", p.getUpdatedAt() == null ? null : p.getUpdatedAt().toString());
    return m;
  }

  private static String normalizeStatus(String status) {
    String s = status.trim().toUpperCase(Locale.ROOT);
    if (!STATUSES.contains(s)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "status must be one of DRAFT, ACTIVE, LAPSED, CANCELLED, EXPIRED, RENEWED");
    }
    return s;
  }

  private static String normalizeFrequency(String frequency) {
    String f = frequency.trim().toUpperCase(Locale.ROOT);
    if (!FREQUENCIES.contains(f)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "premiumFrequency must be one of MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY");
    }
    return f;
  }

  private static String normalizeRenewalWindow(String window) {
    if (window == null || window.isBlank()) {
      return "ALL";
    }
    String w = window.trim().toUpperCase(Locale.ROOT);
    if (!RENEWAL_WINDOWS.contains(w)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "renewalWindow must be one of ALL, DUE, UPCOMING, PAST_DUE");
    }
    return w;
  }

  private static String req(Map<String, Object> body, String key) {
    String v = str(body.get(key));
    if (v == null || v.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " is required");
    }
    return v.trim();
  }

  private static Long longReq(Map<String, Object> body, String key) {
    Long v = longOrNull(body.get(key));
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " is required");
    }
    return v;
  }

  private static Long longOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid id value");
    }
  }

  private static BigDecimal decimalOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof BigDecimal bd) {
      return bd;
    }
    if (raw instanceof Number n) {
      return BigDecimal.valueOf(n.doubleValue());
    }
    try {
      return new BigDecimal(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid decimal value");
    }
  }

  private static LocalDate dateOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof LocalDate d) {
      return d;
    }
    try {
      return LocalDate.parse(String.valueOf(raw).trim());
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date (use YYYY-MM-DD)");
    }
  }

  private static String str(Object v) {
    return v == null ? null : String.valueOf(v);
  }

  private static String blankToNull(String v) {
    return v == null || v.isBlank() ? null : v.trim();
  }
}
