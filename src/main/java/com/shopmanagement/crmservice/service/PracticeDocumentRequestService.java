package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentRequestEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentRequestRepository;
import com.shopmanagement.crmservice.practice.PracticeDocStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Document request workflow: Requested → Partially Received → Received → Verified → Rejected.
 */
@Service
public class PracticeDocumentRequestService {

  private final PracticeDocumentRequestRepository requestRepository;
  private final PracticeDocumentCategoryRepository categoryRepository;
  private final CrmAccountRepository accountRepository;
  private final PracticeNotificationService notificationService;

  public PracticeDocumentRequestService(
      PracticeDocumentRequestRepository requestRepository,
      PracticeDocumentCategoryRepository categoryRepository,
      CrmAccountRepository accountRepository,
      PracticeNotificationService notificationService) {
    this.requestRepository = requestRepository;
    this.categoryRepository = categoryRepository;
    this.accountRepository = accountRepository;
    this.notificationService = notificationService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId, String status) {
    String tenantId = TenantIds.require();
    List<PracticeDocumentRequestEntity> rows;
    if (accountId != null && status != null && !status.isBlank()) {
      rows =
          requestRepository.findByTenantIdAndAccountIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId, PracticeDocStatuses.normalizeDocumentRequest(status));
    } else if (accountId != null) {
      rows =
          requestRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId);
    } else if (status != null && !status.isBlank()) {
      rows =
          requestRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, PracticeDocStatuses.normalizeDocumentRequest(status));
    } else {
      rows = requestRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    }
    return rows.stream().map(PracticeDocumentRequestService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = requireLong(body.get("accountId"), "accountId");
    ensureAccount(accountId);
    String title = blankToNull(str(body.get("title")));
    if (title == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title required");
    }
    PracticeDocumentRequestEntity r = new PracticeDocumentRequestEntity();
    r.setTenantId(tenantId);
    r.setAccountId(accountId);
    r.setTitle(title);
    r.setDescription(blankToNull(str(body.get("description"))));
    Long categoryId = longOrNull(body.get("categoryId"));
    if (categoryId != null) {
      ensureCategory(categoryId);
      r.setCategoryId(categoryId);
    }
    r.setFiscalYear(blankToNull(str(body.get("fiscalYear"))));
    r.setStatus(PracticeDocStatuses.normalizeDocumentRequest(str(body.get("status"))));
    r.setDueDate(dateOrNull(body.get("dueDate")));
    r.setRequestedBy(blankToNull(str(body.get("requestedBy"))));
    r.setTaskId(longOrNull(body.get("taskId")));
    r.setAssignmentId(longOrNull(body.get("assignmentId")));
    r.setComplianceItemId(longOrNull(body.get("complianceItemId")));
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      r.setAttributes(copy);
    }
    PracticeDocumentRequestEntity saved = requestRepository.save(r);
    notificationService.createInternal(
        Map.of(
            "eventType",
            "DOC_REQUESTED",
            "title",
            "Document requested: " + saved.getTitle(),
            "body",
            saved.getDescription() == null ? "" : saved.getDescription(),
            "accountId",
            accountId,
            "targetType",
            "DOCUMENT_REQUEST",
            "targetId",
            saved.getId(),
            "channel",
            "IN_APP"));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeDocumentRequestEntity r = require(id);
    if (body.containsKey("title")) {
      String title = blankToNull(str(body.get("title")));
      if (title != null) {
        r.setTitle(title);
      }
    }
    if (body.containsKey("description")) {
      r.setDescription(blankToNull(str(body.get("description"))));
    }
    if (body.containsKey("categoryId")) {
      Long categoryId = longOrNull(body.get("categoryId"));
      if (categoryId != null) {
        ensureCategory(categoryId);
      }
      r.setCategoryId(categoryId);
    }
    if (body.containsKey("fiscalYear")) {
      r.setFiscalYear(blankToNull(str(body.get("fiscalYear"))));
    }
    if (body.containsKey("dueDate")) {
      r.setDueDate(dateOrNull(body.get("dueDate")));
    }
    if (body.containsKey("taskId")) {
      r.setTaskId(longOrNull(body.get("taskId")));
    }
    if (body.containsKey("assignmentId")) {
      r.setAssignmentId(longOrNull(body.get("assignmentId")));
    }
    if (body.containsKey("complianceItemId")) {
      r.setComplianceItemId(longOrNull(body.get("complianceItemId")));
    }
    if (body.containsKey("status")) {
      applyStatus(r, PracticeDocStatuses.normalizeDocumentRequest(str(body.get("status"))), body);
    }
    r.touch();
    return toMap(requestRepository.save(r));
  }

  @Transactional
  public Map<String, Object> transition(Long id, String status, Map<String, Object> body) {
    PracticeDocumentRequestEntity r = require(id);
    applyStatus(r, PracticeDocStatuses.normalizeDocumentRequest(status), body == null ? Map.of() : body);
    r.touch();
    return toMap(requestRepository.save(r));
  }

  /** Called when a document is uploaded against this request. */
  @Transactional
  public void recordReceived(Long requestId) {
    if (requestId == null) {
      return;
    }
    PracticeDocumentRequestEntity r = require(requestId);
    r.setReceivedCount(r.getReceivedCount() + 1);
    if ("REQUESTED".equals(r.getStatus())) {
      r.setStatus("PARTIALLY_RECEIVED");
    } else if ("PARTIALLY_RECEIVED".equals(r.getStatus()) || "REJECTED".equals(r.getStatus())) {
      // stay or reopen toward received
      if (r.getReceivedCount() >= 1) {
        r.setStatus("PARTIALLY_RECEIVED");
      }
    }
    r.touch();
    requestRepository.save(r);
    notificationService.createInternal(
        Map.of(
            "eventType",
            "DOC_RECEIVED",
            "title",
            "Document received for: " + r.getTitle(),
            "body",
            "Received count " + r.getReceivedCount(),
            "accountId",
            r.getAccountId(),
            "targetType",
            "DOCUMENT_REQUEST",
            "targetId",
            r.getId(),
            "channel",
            "IN_APP"));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeDocumentRequestEntity r = require(id);
    r.softDelete();
    return toMap(requestRepository.save(r));
  }

  private void applyStatus(
      PracticeDocumentRequestEntity r, String status, Map<String, Object> body) {
    String prev = r.getStatus();
    r.setStatus(status);
    if ("VERIFIED".equals(status)) {
      r.setVerifiedBy(blankToNull(str(body.get("verifiedBy"))));
      if (r.getVerifiedBy() == null) {
        r.setVerifiedBy(blankToNull(str(body.get("by"))));
      }
      r.setVerifiedAt(Instant.now());
      if (r.getReceivedCount() <= 0) {
        r.setReceivedCount(1);
      }
      notificationService.createInternal(
          Map.of(
              "eventType",
              "DOC_VERIFIED",
              "title",
              "Document request verified: " + r.getTitle(),
              "accountId",
              r.getAccountId(),
              "targetType",
              "DOCUMENT_REQUEST",
              "targetId",
              r.getId(),
              "channel",
              "IN_APP"));
    } else if ("REJECTED".equals(status)) {
      r.setRejectionReason(blankToNull(str(body.get("rejectionReason"))));
      if (r.getRejectionReason() == null) {
        r.setRejectionReason(blankToNull(str(body.get("reason"))));
      }
    } else if ("RECEIVED".equals(status) && r.getReceivedCount() <= 0) {
      r.setReceivedCount(1);
    } else if ("REQUESTED".equals(status) && !"REQUESTED".equals(prev)) {
      r.setVerifiedAt(null);
      r.setVerifiedBy(null);
      r.setRejectionReason(null);
    }
  }

  private PracticeDocumentRequestEntity require(Long id) {
    String tenantId = TenantIds.require();
    return requestRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document request not found"));
  }

  private void ensureAccount(Long accountId) {
    String tenantId = TenantIds.require();
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown accountId"));
  }

  private void ensureCategory(Long categoryId) {
    String tenantId = TenantIds.require();
    categoryRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, categoryId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown categoryId"));
  }

  static Map<String, Object> toMap(PracticeDocumentRequestEntity r) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", r.getId());
    m.put("accountId", r.getAccountId());
    m.put("title", r.getTitle());
    m.put("description", r.getDescription());
    m.put("categoryId", r.getCategoryId());
    m.put("fiscalYear", r.getFiscalYear());
    m.put("status", r.getStatus());
    m.put("dueDate", r.getDueDate() == null ? null : r.getDueDate().toString());
    m.put("requestedBy", r.getRequestedBy());
    m.put("verifiedBy", r.getVerifiedBy());
    m.put("verifiedAt", r.getVerifiedAt() == null ? null : r.getVerifiedAt().toString());
    m.put("rejectionReason", r.getRejectionReason());
    m.put("taskId", r.getTaskId());
    m.put("assignmentId", r.getAssignmentId());
    m.put("complianceItemId", r.getComplianceItemId());
    m.put("receivedCount", r.getReceivedCount());
    m.put("attributes", r.getAttributes());
    return m;
  }

  private static Long requireLong(Object o, String field) {
    Long v = longOrNull(o);
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
    }
    return v;
  }

  private static Long longOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(o).trim());
    } catch (Exception e) {
      return null;
    }
  }

  private static LocalDate dateOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return LocalDate.parse(String.valueOf(o).trim());
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
