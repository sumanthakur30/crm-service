package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeReminderEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeReminderRepository;
import com.shopmanagement.crmservice.practice.PracticeWorkflowStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

/** In-app / notification-table stubs for practice reminders (Phase 3 scaffolding). */
@Service
public class PracticeReminderService {

  private static final Set<String> TARGET_TYPES = Set.of("ASSIGNMENT", "TASK", "COMPLIANCE_ITEM");
  private static final Set<String> CHANNELS = Set.of("IN_APP", "NOTIFICATION_STUB");

  private final PracticeReminderRepository reminderRepository;

  public PracticeReminderService(PracticeReminderRepository reminderRepository) {
    this.reminderRepository = reminderRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String status) {
    String tenantId = TenantIds.require();
    List<PracticeReminderEntity> rows;
    if (status != null && !status.isBlank()) {
      rows =
          reminderRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByRemindAtAsc(
              tenantId, PracticeWorkflowStatuses.normalizeReminder(status));
    } else {
      rows = reminderRepository.findByTenantIdAndDeletedAtIsNullOrderByRemindAtAsc(tenantId);
    }
    return rows.stream().map(PracticeReminderService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    PracticeReminderEntity r = new PracticeReminderEntity();
    r.setTenantId(tenantId);
    r.setTargetType(normalizeTargetType(str(body.get("targetType"))));
    Long targetId = longOrNull(body.get("targetId"));
    if (targetId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetId required");
    }
    r.setTargetId(targetId);
    r.setAccountId(longOrNull(body.get("accountId")));
    Instant remindAt = instantOrNull(body.get("remindAt"));
    int intervalDays = Math.max(0, intOr(body.get("intervalDays"), 0));
    r.setIntervalDays(intervalDays);
    if (remindAt == null) {
      remindAt = Instant.now().plus(intervalDays <= 0 ? 1 : intervalDays, ChronoUnit.DAYS);
    }
    r.setRemindAt(remindAt);
    r.setChannel(normalizeChannel(str(body.get("channel"))));
    r.setStatus(PracticeWorkflowStatuses.normalizeReminder(str(body.get("status"))));
    r.setMessage(blankToNull(str(body.get("message"))));
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      r.setAttributes(copy);
    }
    return toMap(reminderRepository.save(r));
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeReminderEntity r = require(id);
    if (body.containsKey("remindAt")) {
      Instant remindAt = instantOrNull(body.get("remindAt"));
      if (remindAt != null) {
        r.setRemindAt(remindAt);
      }
    }
    if (body.containsKey("intervalDays") && body.get("intervalDays") != null) {
      r.setIntervalDays(Math.max(0, intOr(body.get("intervalDays"), 0)));
    }
    if (body.containsKey("channel")) {
      r.setChannel(normalizeChannel(str(body.get("channel"))));
    }
    if (body.containsKey("status")) {
      r.setStatus(PracticeWorkflowStatuses.normalizeReminder(str(body.get("status"))));
    }
    if (body.containsKey("message")) {
      r.setMessage(blankToNull(str(body.get("message"))));
    }
    if (body.containsKey("accountId")) {
      r.setAccountId(longOrNull(body.get("accountId")));
    }
    r.touch();
    return toMap(reminderRepository.save(r));
  }

  @Transactional
  public Map<String, Object> dismiss(Long id) {
    PracticeReminderEntity r = require(id);
    r.setStatus("DISMISSED");
    r.touch();
    return toMap(reminderRepository.save(r));
  }

  /** Marks due PENDING reminders as SENT (in-app stub — no external push). */
  @Transactional
  public Map<String, Object> processDue() {
    String tenantId = TenantIds.require();
    List<PracticeReminderEntity> due =
        reminderRepository
            .findByTenantIdAndRemindAtLessThanEqualAndStatusAndDeletedAtIsNullOrderByRemindAtAsc(
                tenantId, Instant.now(), "PENDING");
    List<Map<String, Object>> sent = new java.util.ArrayList<>();
    for (PracticeReminderEntity r : due) {
      r.setStatus("SENT");
      r.touch();
      reminderRepository.save(r);
      // Optional follow-up when intervalDays > 0
      if (r.getIntervalDays() > 0) {
        PracticeReminderEntity next = new PracticeReminderEntity();
        next.setTenantId(tenantId);
        next.setTargetType(r.getTargetType());
        next.setTargetId(r.getTargetId());
        next.setAccountId(r.getAccountId());
        next.setIntervalDays(r.getIntervalDays());
        next.setRemindAt(Instant.now().plus(r.getIntervalDays(), ChronoUnit.DAYS));
        next.setChannel(r.getChannel());
        next.setStatus("PENDING");
        next.setMessage(r.getMessage());
        next.setAttributes(r.getAttributes() == null ? null : new LinkedHashMap<>(r.getAttributes()));
        reminderRepository.save(next);
      }
      sent.add(toMap(r));
    }
    return Map.of("processed", sent.size(), "reminders", sent);
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeReminderEntity r = require(id);
    r.softDelete();
    reminderRepository.save(r);
    return Map.of("id", id, "deleted", true);
  }

  private PracticeReminderEntity require(Long id) {
    String tenantId = TenantIds.require();
    return reminderRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reminder not found"));
  }

  static Map<String, Object> toMap(PracticeReminderEntity r) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", r.getId());
    m.put("targetType", r.getTargetType());
    m.put("targetId", r.getTargetId());
    m.put("accountId", r.getAccountId());
    m.put("remindAt", r.getRemindAt() == null ? null : r.getRemindAt().toString());
    m.put("intervalDays", r.getIntervalDays());
    m.put("channel", r.getChannel());
    m.put("status", r.getStatus());
    m.put("message", r.getMessage());
    m.put("attributes", r.getAttributes());
    return m;
  }

  private static String normalizeTargetType(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "targetType required");
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    if (!TARGET_TYPES.contains(v)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "targetType must be one of " + TARGET_TYPES);
    }
    return v;
  }

  private static String normalizeChannel(String raw) {
    if (raw == null || raw.isBlank()) {
      return "IN_APP";
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    if ("NOTIFICATION".equals(v) || "STUB".equals(v)) {
      v = "NOTIFICATION_STUB";
    }
    if (!CHANNELS.contains(v)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "channel must be one of " + CHANNELS);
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

  private static int intOr(Object o, int def) {
    if (o instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (Exception e) {
      return def;
    }
  }

  private static Instant instantOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return Instant.parse(String.valueOf(o).trim());
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
