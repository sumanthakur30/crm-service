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

import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeClientSubscriptionEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeComplianceItemEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeClientSubscriptionRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeComplianceItemRepository;
import com.shopmanagement.crmservice.practice.PracticePeriodKeys;
import com.shopmanagement.crmservice.practice.PracticeWorkflowStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeAssignmentService {

  private final PracticeAssignmentRepository assignmentRepository;
  private final PracticeClientSubscriptionRepository subscriptionRepository;
  private final PracticeComplianceItemRepository complianceItemRepository;
  private final CrmAccountRepository accountRepository;
  private final PracticeTaskService taskService;
  private final PracticeNotificationService notificationService;

  public PracticeAssignmentService(
      PracticeAssignmentRepository assignmentRepository,
      PracticeClientSubscriptionRepository subscriptionRepository,
      PracticeComplianceItemRepository complianceItemRepository,
      CrmAccountRepository accountRepository,
      PracticeTaskService taskService,
      PracticeNotificationService notificationService) {
    this.assignmentRepository = assignmentRepository;
    this.subscriptionRepository = subscriptionRepository;
    this.complianceItemRepository = complianceItemRepository;
    this.accountRepository = accountRepository;
    this.taskService = taskService;
    this.notificationService = notificationService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId, String status, String assigneeUserId) {
    String tenantId = TenantIds.require();
    List<PracticeAssignmentEntity> rows;
    if (accountId != null) {
      rows =
          assignmentRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
              tenantId, accountId);
    } else if (assigneeUserId != null && !assigneeUserId.isBlank()) {
      rows =
          assignmentRepository
              .findByTenantIdAndAssigneeUserIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
                  tenantId, assigneeUserId.trim());
    } else if (status != null && !status.isBlank()) {
      rows =
          assignmentRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
              tenantId, PracticeWorkflowStatuses.normalizeAssignment(status));
    } else {
      rows =
          assignmentRepository.findByTenantIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
              tenantId);
    }
    if (status != null && !status.isBlank() && accountId != null) {
      String s = PracticeWorkflowStatuses.normalizeAssignment(status);
      rows = rows.stream().filter(r -> s.equals(r.getStatus())).toList();
    }
    if (assigneeUserId != null && !assigneeUserId.isBlank() && accountId != null) {
      String a = assigneeUserId.trim();
      rows =
          rows.stream()
              .filter(r -> a.equalsIgnoreCase(r.getAssigneeUserId() == null ? "" : r.getAssigneeUserId()))
              .toList();
    }
    return rows.stream().map(PracticeAssignmentService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    PracticeAssignmentEntity a = require(id);
    Map<String, Object> out = toMap(a);
    out.put("tasks", taskService.listForAssignment(id));
    return out;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = requireLong(body.get("accountId"), "accountId");
    ensureAccount(accountId);

    PracticeAssignmentEntity a = new PracticeAssignmentEntity();
    a.setTenantId(tenantId);
    a.setAccountId(accountId);

    Long subscriptionId = longOrNull(body.get("subscriptionId"));
    if (subscriptionId != null) {
      PracticeClientSubscriptionEntity sub =
          subscriptionRepository
              .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, subscriptionId)
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown subscriptionId"));
      if (!accountId.equals(sub.getAccountId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "subscription does not belong to account");
      }
      a.setSubscriptionId(sub.getId());
      a.setServiceItemId(sub.getServiceItemId());
      if (body.get("title") == null || String.valueOf(body.get("title")).isBlank()) {
        a.setTitle(sub.getServiceName());
      }
    }

    Long complianceItemId = longOrNull(body.get("complianceItemId"));
    if (complianceItemId != null) {
      PracticeComplianceItemEntity item =
          complianceItemRepository
              .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, complianceItemId)
              .orElseThrow(
                  () ->
                      new ResponseStatusException(
                          HttpStatus.BAD_REQUEST, "Unknown complianceItemId"));
      a.setComplianceItemId(item.getId());
      a.setComplianceStatus(PracticeWorkflowStatuses.normalizeCompliance("PENDING"));
      if (a.getTitle() == null || a.getTitle().isBlank()) {
        a.setTitle(item.getName());
      }
      if (body.get("periodKey") == null || String.valueOf(body.get("periodKey")).isBlank()) {
        a.setPeriodKey(PracticePeriodKeys.forFrequency(item.getFrequency(), LocalDate.now()));
      }
      if (body.get("dueDate") == null) {
        LocalDate due =
            PracticePeriodKeys.dueDateFor(
                item.getFrequency(), item.getDueDayOfMonth(), item.getDueMonthOfYear(), LocalDate.now());
        a.setDueDate(due);
        a.setStatutoryDueDate(due);
      }
    }

    applyMutable(a, body, true);
    if (a.getPeriodKey() == null || a.getPeriodKey().isBlank()) {
      a.setPeriodKey(PracticePeriodKeys.forFrequency("MONTHLY", LocalDate.now()));
    }
    if (a.getTitle() == null || a.getTitle().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title required");
    }

    // Duplicate prevention for linked subscription/compliance periods
    if (a.getSubscriptionId() != null) {
      assignmentRepository
          .findByTenantIdAndSubscriptionIdAndPeriodKeyAndDeletedAtIsNull(
              tenantId, a.getSubscriptionId(), a.getPeriodKey())
          .ifPresent(
              existing -> {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Assignment already exists for subscription period " + a.getPeriodKey());
              });
    } else if (a.getComplianceItemId() != null) {
      assignmentRepository
          .findByTenantIdAndComplianceItemIdAndAccountIdAndPeriodKeyAndDeletedAtIsNull(
              tenantId, a.getComplianceItemId(), a.getAccountId(), a.getPeriodKey())
          .ifPresent(
              existing -> {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Assignment already exists for compliance period " + a.getPeriodKey());
              });
    }

    PracticeAssignmentEntity saved = assignmentRepository.save(a);
    if (Boolean.TRUE.equals(boolObj(body.get("createDefaultTask")))) {
      taskService.createDefaultForAssignment(saved);
    }
    if (saved.getAssigneeUserId() != null && !saved.getAssigneeUserId().isBlank()) {
      Map<String, Object> n = new LinkedHashMap<>();
      n.put("eventType", "TASK_ASSIGNED");
      n.put("title", "Assignment: " + saved.getTitle());
      n.put("body", "Period " + saved.getPeriodKey());
      n.put("accountId", saved.getAccountId());
      n.put("targetType", "ASSIGNMENT");
      n.put("targetId", saved.getId());
      n.put("recipientUserId", saved.getAssigneeUserId());
      n.put("channel", "IN_APP");
      notificationService.createInternal(n);
    }
    if (saved.getComplianceItemId() != null && saved.getDueDate() != null) {
      Map<String, Object> n = new LinkedHashMap<>();
      n.put("eventType", "COMPLIANCE_DUE");
      n.put("title", "Compliance due: " + saved.getTitle());
      n.put("body", "Due " + saved.getDueDate());
      n.put("accountId", saved.getAccountId());
      n.put("targetType", "ASSIGNMENT");
      n.put("targetId", saved.getId());
      n.put("channel", "IN_APP");
      notificationService.createInternal(n);
    }
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeAssignmentEntity a = require(id);
    applyMutable(a, body, false);
    a.touch();
    return toMap(assignmentRepository.save(a));
  }

  @Transactional
  public Map<String, Object> markFiled(Long id, Map<String, Object> body) {
    PracticeAssignmentEntity a = require(id);
    String filedBy = str(body.get("filedBy"));
    String ack = str(body.get("acknowledgmentRef"));
    if (filedBy == null || filedBy.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "filedBy required to confirm filing");
    }
    if (ack == null || ack.isBlank()) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "acknowledgmentRef required to confirm filing");
    }
    a.setFiledConfirmed(true);
    a.setFiledBy(filedBy.trim());
    a.setAcknowledgmentRef(ack.trim());
    a.setFiledAt(Instant.now());
    a.setFilingNotes(blankToNull(str(body.get("filingNotes"))));
    a.setComplianceStatus(PracticeWorkflowStatuses.normalizeCompliance("FILED"));
    if (!"COMPLETED".equals(a.getStatus()) && !"CANCELLED".equals(a.getStatus())) {
      a.setStatus("COMPLETED");
    }
    a.touch();
    return toMap(assignmentRepository.save(a));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeAssignmentEntity a = require(id);
    a.softDelete();
    assignmentRepository.save(a);
    return Map.of("id", id, "deleted", true);
  }

  /** Used by recurring engine — returns existing or creates without throwing on duplicate. */
  @Transactional
  public RecurringResult findOrCreateRecurring(PracticeAssignmentEntity draft) {
    String tenantId = draft.getTenantId();
    if (draft.getSubscriptionId() != null) {
      var existing =
          assignmentRepository.findByTenantIdAndSubscriptionIdAndPeriodKeyAndDeletedAtIsNull(
              tenantId, draft.getSubscriptionId(), draft.getPeriodKey());
      if (existing.isPresent()) {
        return new RecurringResult(existing.get(), false);
      }
    } else if (draft.getComplianceItemId() != null) {
      var existing =
          assignmentRepository
              .findByTenantIdAndComplianceItemIdAndAccountIdAndPeriodKeyAndDeletedAtIsNull(
                  tenantId, draft.getComplianceItemId(), draft.getAccountId(), draft.getPeriodKey());
      if (existing.isPresent()) {
        return new RecurringResult(existing.get(), false);
      }
    }
    return new RecurringResult(assignmentRepository.save(draft), true);
  }

  public record RecurringResult(PracticeAssignmentEntity assignment, boolean created) {}

  private void applyMutable(PracticeAssignmentEntity a, Map<String, Object> body, boolean creating) {
    if (creating || body.containsKey("title")) {
      String title = str(body.get("title"));
      if (title != null && !title.isBlank()) {
        a.setTitle(title.trim());
      }
    }
    if (creating || body.containsKey("periodKey")) {
      String pk = str(body.get("periodKey"));
      if (pk != null && !pk.isBlank()) {
        a.setPeriodKey(pk.trim());
      }
    }
    if (body.containsKey("status")) {
      a.setStatus(PracticeWorkflowStatuses.normalizeAssignment(str(body.get("status"))));
    } else if (creating) {
      a.setStatus("OPEN");
    }
    if (body.containsKey("dueDate")) {
      a.setDueDate(dateOrNull(body.get("dueDate")));
    }
    if (body.containsKey("statutoryDueDate")) {
      a.setStatutoryDueDate(dateOrNull(body.get("statutoryDueDate")));
    }
    if (body.containsKey("assigneeUserId")) {
      a.setAssigneeUserId(blankToNull(str(body.get("assigneeUserId"))));
    }
    if (body.containsKey("reviewerUserId")) {
      a.setReviewerUserId(blankToNull(str(body.get("reviewerUserId"))));
    }
    if (body.containsKey("complianceStatus")) {
      String cs = str(body.get("complianceStatus"));
      if (cs == null || cs.isBlank()) {
        a.setComplianceStatus(null);
      } else {
        String normalized = PracticeWorkflowStatuses.normalizeCompliance(cs);
        if ("FILED".equals(normalized) && !a.isFiledConfirmed()) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              "Cannot set complianceStatus=FILED without confirmation; use POST .../mark-filed");
        }
        a.setComplianceStatus(normalized);
      }
    }
    if (body.containsKey("notes")) {
      a.setNotes(blankToNull(str(body.get("notes"))));
    }
    if (body.containsKey("serviceItemId")) {
      a.setServiceItemId(longOrNull(body.get("serviceItemId")));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      a.setAttributes(copy);
    }
  }

  private PracticeAssignmentEntity require(Long id) {
    String tenantId = TenantIds.require();
    return assignmentRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
  }

  private void ensureAccount(Long accountId) {
    String tenantId = TenantIds.require();
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown accountId"));
  }

  static Map<String, Object> toMap(PracticeAssignmentEntity a) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", a.getId());
    m.put("accountId", a.getAccountId());
    m.put("subscriptionId", a.getSubscriptionId());
    m.put("serviceItemId", a.getServiceItemId());
    m.put("complianceItemId", a.getComplianceItemId());
    m.put("periodKey", a.getPeriodKey());
    m.put("title", a.getTitle());
    m.put("status", a.getStatus());
    m.put("dueDate", a.getDueDate() == null ? null : a.getDueDate().toString());
    m.put(
        "statutoryDueDate",
        a.getStatutoryDueDate() == null ? null : a.getStatutoryDueDate().toString());
    m.put("assigneeUserId", a.getAssigneeUserId());
    m.put("reviewerUserId", a.getReviewerUserId());
    m.put("complianceStatus", a.getComplianceStatus());
    m.put("filedConfirmed", a.isFiledConfirmed());
    m.put("filedAt", a.getFiledAt() == null ? null : a.getFiledAt().toString());
    m.put("filedBy", a.getFiledBy());
    m.put("acknowledgmentRef", a.getAcknowledgmentRef());
    m.put("filingNotes", a.getFilingNotes());
    m.put("notes", a.getNotes());
    m.put("attributes", a.getAttributes());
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

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static Boolean boolObj(Object o) {
    if (o == null) {
      return null;
    }
    if (o instanceof Boolean b) {
      return b;
    }
    return Boolean.parseBoolean(String.valueOf(o));
  }

  private static LocalDate dateOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return LocalDate.parse(String.valueOf(o).trim());
  }
}
