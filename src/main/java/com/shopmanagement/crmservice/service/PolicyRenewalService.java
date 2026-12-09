package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.api.CrmSequenceApi.EnrollRequest;
import com.shopmanagement.crmservice.api.CrmSequenceApi.EnrollmentResponse;
import com.shopmanagement.crmservice.api.CrmSequenceApi.SequenceResponse;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyRenewalEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmTaskEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRenewalRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTaskRepository;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Insurance policy renewals (IV-2). One open renewal row per policy (D8). Does not touch ERP convert.
 */
@Service
public class PolicyRenewalService {

  public static final String SOURCE_POLICY_RENEWAL = "POLICY_RENEWAL";
  public static final Set<String> OPEN_STATUSES = Set.of("UPCOMING", "DUE", "OVERDUE");
  private static final Set<String> ALL_STATUSES =
      Set.of("UPCOMING", "DUE", "OVERDUE", "RENEWED", "LAPSED", "CANCELLED");
  private static final Set<String> COMPLETE_OUTCOMES = Set.of("RENEWED", "LAPSED");
  private static final int DUE_WITHIN_DAYS = 7;
  private static final List<Integer> DEFAULT_OFFSETS = List.of(30, 15, 7, 2, 0);

  private final CrmPolicyRenewalRepository renewalRepository;
  private final CrmPolicyRepository policyRepository;
  private final CrmTaskRepository taskRepository;
  private final TimelineService timelineService;
  private final SequenceService sequenceService;
  private final PolicyVehicleService policyVehicleService;

  public PolicyRenewalService(
      CrmPolicyRenewalRepository renewalRepository,
      CrmPolicyRepository policyRepository,
      CrmTaskRepository taskRepository,
      TimelineService timelineService,
      SequenceService sequenceService,
      PolicyVehicleService policyVehicleService) {
    this.renewalRepository = renewalRepository;
    this.policyRepository = policyRepository;
    this.taskRepository = taskRepository;
    this.timelineService = timelineService;
    this.sequenceService = sequenceService;
    this.policyVehicleService = policyVehicleService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String status, Long policyId, Boolean openOnly) {
    String tenantId = TenantIds.require();
    String normalizedStatus = blankToNull(status) == null ? null : normalizeStatus(status);
    List<CrmPolicyRenewalEntity> rows;
    if (policyId != null) {
      rows =
          renewalRepository.findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByDueDateDesc(
              tenantId, policyId);
    } else if (Boolean.TRUE.equals(openOnly)) {
      rows =
          renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
              tenantId, OPEN_STATUSES);
    } else if (normalizedStatus != null && OPEN_STATUSES.contains(normalizedStatus)) {
      rows =
          renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
              tenantId, OPEN_STATUSES);
    } else if (normalizedStatus != null) {
      rows =
          renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
              tenantId, List.of(normalizedStatus));
    } else {
      rows = renewalRepository.findByTenantIdAndDeletedAtIsNullOrderByDueDateAsc(tenantId);
    }

    LocalDate today = LocalDate.now();
    List<Map<String, Object>> out = new ArrayList<>();
    for (CrmPolicyRenewalEntity r : rows) {
      refreshOpenStatus(r, today);
      if (normalizedStatus != null && !normalizedStatus.equals(r.getStatus())) {
        continue;
      }
      if (Boolean.TRUE.equals(openOnly) && !OPEN_STATUSES.contains(r.getStatus())) {
        continue;
      }
      out.add(toMap(r));
    }
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    CrmPolicyRenewalEntity r = require(id);
    refreshOpenStatus(r, LocalDate.now());
    return toMap(r);
  }

  /** Aggregated renewal board buckets for open renewals. */
  @Transactional(readOnly = true)
  public Map<String, Object> board() {
    String tenantId = TenantIds.require();
    LocalDate today = LocalDate.now();
    List<CrmPolicyRenewalEntity> open =
        renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
            tenantId, OPEN_STATUSES);

    List<Map<String, Object>> overdue = new ArrayList<>();
    List<Map<String, Object>> due = new ArrayList<>();
    List<Map<String, Object>> upcoming = new ArrayList<>();
    for (CrmPolicyRenewalEntity r : open) {
      refreshOpenStatus(r, today);
      Map<String, Object> row = toMap(r);
      switch (r.getStatus()) {
        case "OVERDUE" -> overdue.add(row);
        case "DUE" -> due.add(row);
        default -> upcoming.add(row);
      }
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("asOf", today.toString());
    out.put(
        "counts",
        Map.of(
            "overdue", overdue.size(),
            "due", due.size(),
            "upcoming", upcoming.size(),
            "open", overdue.size() + due.size() + upcoming.size()));
    out.put("overdue", overdue);
    out.put("due", due);
    out.put("upcoming", upcoming);
    return out;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long policyId = longReq(body, "policyId");
    CrmPolicyEntity policy = requirePolicy(tenantId, policyId);

    if (findOpen(tenantId, policyId).isPresent()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "An open renewal already exists for this policy");
    }

    LocalDate dueDate = dateReq(body, "dueDate");
    if (dueDate == null && policy.getNextRenewalDate() != null) {
      dueDate = policy.getNextRenewalDate();
    }
    if (dueDate == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dueDate is required");
    }

    CrmPolicyRenewalEntity r = new CrmPolicyRenewalEntity();
    r.setTenantId(tenantId);
    r.setPolicyId(policyId);
    r.setDueDate(dueDate);
    r.setAssignedTo(blankToNull(str(body.get("assignedTo"))));
    if (r.getAssignedTo() == null) {
      r.setAssignedTo(blankToNull(policy.getOwnerUserId()));
    }
    r.setReminderOffsetsJson(parseOffsets(body.get("reminderOffsets")));
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      r.setAttributes(copy);
    }
    refreshOpenStatus(r, LocalDate.now());

    try {
      r = renewalRepository.save(r);
    } catch (DataIntegrityViolationException ex) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "An open renewal already exists for this policy");
    }

    boolean createTask =
        body.get("createTask") == null || Boolean.TRUE.equals(body.get("createTask"));
    if (createTask) {
      ensureDueTask(r, policy);
    }

    if (policy.getNextRenewalDate() == null
        || policy.getNextRenewalDate().isAfter(dueDate)
        || policy.getNextRenewalDate().isBefore(dueDate)) {
      policy.setNextRenewalDate(dueDate);
      policy.touch();
      policyRepository.save(policy);
    }

    timelineService.recordEvent(
        "POLICY",
        policyId,
        "POLICY_RENEWAL_CREATED",
        "Renewal milestone created · due " + dueDate,
        Map.of("renewalId", r.getId(), "status", r.getStatus()));

    Map<String, Object> out = toMap(r);
    // IV-6 optional: enroll RENEWAL_REMINDER (or sequenceId) when recipient provided — opt-in only.
    EnrollmentResponse enrollment = maybeEnrollRenewalSequence(body, policyId);
    if (enrollment != null) {
      out.put("sequenceEnrollmentId", enrollment.id());
      out.put("sequenceId", enrollment.sequenceId());
    }
    return out;
  }

  private EnrollmentResponse maybeEnrollRenewalSequence(Map<String, Object> body, Long policyId) {
    boolean enroll =
        Boolean.TRUE.equals(body.get("enrollSequence"))
            || body.get("sequenceId") != null
            || body.get("enrollSequenceId") != null;
    if (!enroll) {
      return null;
    }
    String recipient = blankToNull(str(body.get("recipient")));
    if (recipient == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "recipient is required when enrollSequence is true");
    }
    Long sequenceId = longOrNull(body.get("sequenceId"));
    if (sequenceId == null) {
      sequenceId = longOrNull(body.get("enrollSequenceId"));
    }
    if (sequenceId == null) {
      SequenceResponse seeded = sequenceService.ensureRenewalReminderSequence();
      sequenceId = seeded.id();
    }
    String channel = blankToNull(str(body.get("channel")));
    return sequenceService.enroll(
        new EnrollRequest(sequenceId, null, null, policyId, recipient, channel));
  }

  /**
   * Ensure an open renewal exists for an ACTIVE policy (used after activate). Idempotent.
   */
  @Transactional
  public Map<String, Object> ensureOpenForPolicy(Long policyId) {
    String tenantId = TenantIds.require();
    CrmPolicyEntity policy = requirePolicy(tenantId, policyId);
    return findOpen(tenantId, policyId)
        .map(
            existing -> {
              refreshOpenStatus(existing, LocalDate.now());
              return toMap(existing);
            })
        .orElseGet(
            () -> {
              if (policy.getNextRenewalDate() == null) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Policy has no nextRenewalDate — set it before ensuring a renewal");
              }
              Map<String, Object> body = new LinkedHashMap<>();
              body.put("policyId", policyId);
              body.put("dueDate", policy.getNextRenewalDate().toString());
              body.put("assignedTo", policy.getOwnerUserId());
              body.put("createTask", true);
              return create(body);
            });
  }

  @Transactional
  public Map<String, Object> complete(Long id, Map<String, Object> body) {
    CrmPolicyRenewalEntity r = require(id);
    if (!OPEN_STATUSES.contains(r.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Renewal is already completed");
    }
    String outcome = normalizeOutcome(req(body, "outcome"));
    Long renewedPolicyId = longOrNull(body.get("renewedPolicyId"));

    CrmPolicyEntity policy = requirePolicy(r.getTenantId(), r.getPolicyId());
    if (renewedPolicyId != null) {
      CrmPolicyEntity successor = requirePolicy(r.getTenantId(), renewedPolicyId);
      if (successor.getId().equals(policy.getId())) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "renewedPolicyId must be a different policy");
      }
      r.setRenewedPolicyId(renewedPolicyId);
    }

    r.setStatus(outcome);
    r.setCompletedAt(Instant.now());
    r.touch();
    renewalRepository.save(r);

    if ("LAPSED".equals(outcome)) {
      policy.setStatus("LAPSED");
    } else if ("RENEWED".equals(outcome)) {
      policy.setStatus("RENEWED");
    }
    policy.touch();
    policyRepository.save(policy);

    completeOpenTasks(r.getTenantId(), r.getPolicyId());

    // Motor: copy vehicle schedule onto successor; prior policy rows keep history.
    boolean copyVehicles =
        body.get("copyVehicles") == null || Boolean.TRUE.equals(body.get("copyVehicles"));
    List<Map<String, Object>> copiedVehicles = List.of();
    if ("RENEWED".equals(outcome) && renewedPolicyId != null && copyVehicles) {
      copiedVehicles = policyVehicleService.copySchedule(r.getPolicyId(), renewedPolicyId);
    }

    timelineService.recordEvent(
        "POLICY",
        r.getPolicyId(),
        "POLICY_RENEWAL_" + outcome,
        "Renewal marked " + outcome,
        Map.of(
            "renewalId",
            r.getId(),
            "renewedPolicyId",
            renewedPolicyId == null ? "" : renewedPolicyId));
    Map<String, Object> out = toMap(r);
    if (!copiedVehicles.isEmpty()) {
      out.put("copiedVehicleCount", copiedVehicles.size());
    }
    return out;
  }

  private void ensureDueTask(CrmPolicyRenewalEntity r, CrmPolicyEntity policy) {
    String tenantId = r.getTenantId();
    List<CrmTaskEntity> open =
        taskRepository
            .findByTenantIdAndRelatedTypeAndRelatedIdAndSourceCodeAndStatusAndDeletedAtIsNullOrderByIdAsc(
                tenantId, "POLICY", r.getPolicyId(), SOURCE_POLICY_RENEWAL, "OPEN");
    if (!open.isEmpty()) {
      return;
    }
    CrmTaskEntity task = new CrmTaskEntity();
    task.setTenantId(tenantId);
    task.setRelatedType("POLICY");
    task.setRelatedId(r.getPolicyId());
    task.setTitle(
        "Policy renewal due"
            + (policy.getPolicyNumber() == null ? "" : (": " + policy.getPolicyNumber())));
    task.setStatus("OPEN");
    task.setPriority(r.getStatus().equals("OVERDUE") ? "HIGH" : "MEDIUM");
    task.setDueAt(r.getDueDate().atStartOfDay().toInstant(ZoneOffset.UTC));
    task.setOwnerUserId(r.getAssignedTo() != null ? r.getAssignedTo() : policy.getOwnerUserId());
    task.setSourceCode(SOURCE_POLICY_RENEWAL);
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("renewalId", r.getId());
    attrs.put("dueDate", r.getDueDate().toString());
    task.setAttributes(attrs);
    taskRepository.save(task);
  }

  private void completeOpenTasks(String tenantId, Long policyId) {
    List<CrmTaskEntity> open =
        taskRepository
            .findByTenantIdAndRelatedTypeAndRelatedIdAndSourceCodeAndStatusAndDeletedAtIsNullOrderByIdAsc(
                tenantId, "POLICY", policyId, SOURCE_POLICY_RENEWAL, "OPEN");
    Instant now = Instant.now();
    for (CrmTaskEntity task : open) {
      task.setStatus("DONE");
      task.setCompletedAt(now);
      task.touch();
      taskRepository.save(task);
    }
  }

  private java.util.Optional<CrmPolicyRenewalEntity> findOpen(String tenantId, Long policyId) {
    return renewalRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
        tenantId, policyId, OPEN_STATUSES);
  }

  private void refreshOpenStatus(CrmPolicyRenewalEntity r, LocalDate today) {
    if (!OPEN_STATUSES.contains(r.getStatus())) {
      return;
    }
    String next = deriveOpenStatus(r.getDueDate(), today);
    if (!next.equals(r.getStatus())) {
      r.setStatus(next);
      r.touch();
      renewalRepository.save(r);
    }
  }

  static String deriveOpenStatus(LocalDate dueDate, LocalDate today) {
    if (dueDate.isBefore(today)) {
      return "OVERDUE";
    }
    if (!dueDate.isAfter(today.plusDays(DUE_WITHIN_DAYS))) {
      return "DUE";
    }
    return "UPCOMING";
  }

  private CrmPolicyRenewalEntity require(Long id) {
    String tenantId = TenantIds.require();
    return renewalRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Renewal not found"));
  }

  private CrmPolicyEntity requirePolicy(String tenantId, Long policyId) {
    return policyRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, policyId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Policy not found"));
  }

  static Map<String, Object> toMap(CrmPolicyRenewalEntity r) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", r.getId());
    m.put("policyId", r.getPolicyId());
    m.put("dueDate", r.getDueDate() == null ? null : r.getDueDate().toString());
    m.put("status", r.getStatus());
    m.put(
        "reminderOffsets",
        r.getReminderOffsetsJson() == null ? DEFAULT_OFFSETS : r.getReminderOffsetsJson());
    m.put("assignedTo", r.getAssignedTo());
    m.put("renewedPolicyId", r.getRenewedPolicyId());
    m.put("attributes", r.getAttributes() == null ? Map.of() : r.getAttributes());
    m.put("completedAt", r.getCompletedAt() == null ? null : r.getCompletedAt().toString());
    m.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().toString());
    m.put("updatedAt", r.getUpdatedAt() == null ? null : r.getUpdatedAt().toString());
    return m;
  }

  private static List<Integer> parseOffsets(Object raw) {
    if (raw == null) {
      return new ArrayList<>(DEFAULT_OFFSETS);
    }
    if (raw instanceof List<?> list) {
      List<Integer> out = new ArrayList<>();
      for (Object o : list) {
        if (o instanceof Number n) {
          out.add(n.intValue());
        } else if (o != null && !String.valueOf(o).isBlank()) {
          out.add(Integer.parseInt(String.valueOf(o).trim()));
        }
      }
      return out.isEmpty() ? new ArrayList<>(DEFAULT_OFFSETS) : out;
    }
    return new ArrayList<>(DEFAULT_OFFSETS);
  }

  private static String normalizeStatus(String status) {
    String s = status.trim().toUpperCase(Locale.ROOT);
    if (!ALL_STATUSES.contains(s)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "status must be one of UPCOMING, DUE, OVERDUE, RENEWED, LAPSED, CANCELLED");
    }
    return s;
  }

  private static String normalizeOutcome(String outcome) {
    String o = outcome.trim().toUpperCase(Locale.ROOT);
    if (!COMPLETE_OUTCOMES.contains(o)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "outcome must be RENEWED or LAPSED");
    }
    return o;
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

  private static LocalDate dateReq(Map<String, Object> body, String key) {
    if (!body.containsKey(key) || body.get(key) == null || String.valueOf(body.get(key)).isBlank()) {
      return null;
    }
    return dateOrNull(body.get(key));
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
