package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeNotificationEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeNotificationRepository;
import com.shopmanagement.crmservice.practice.PracticeDocStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

/** In-app notification stubs for practice events (email/WhatsApp config later). */
@Service
public class PracticeNotificationService {

  private final PracticeNotificationRepository notificationRepository;

  public PracticeNotificationService(PracticeNotificationRepository notificationRepository) {
    this.notificationRepository = notificationRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String status, String recipientUserId) {
    String tenantId = TenantIds.require();
    List<PracticeNotificationEntity> rows;
    if (recipientUserId != null && !recipientUserId.isBlank()) {
      rows =
          notificationRepository.findByTenantIdAndRecipientUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, recipientUserId.trim());
      if (status != null && !status.isBlank()) {
        String st = PracticeDocStatuses.normalizeNotificationStatus(status);
        rows = rows.stream().filter(n -> st.equals(n.getStatus())).toList();
      }
    } else if (status != null && !status.isBlank()) {
      rows =
          notificationRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, PracticeDocStatuses.normalizeNotificationStatus(status));
    } else {
      rows = notificationRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId);
    }
    return rows.stream().map(PracticeNotificationService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional(readOnly = true)
  public Map<String, Object> summary() {
    String tenantId = TenantIds.require();
    long unread = notificationRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "UNREAD");
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("unread", unread);
    out.put("emailWhatsApp", Map.of("configured", false, "phase", "later"));
    return out;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    return toMap(createInternal(body));
  }

  /** Used by other practice services for key events. */
  @Transactional
  public PracticeNotificationEntity createInternal(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    PracticeNotificationEntity n = new PracticeNotificationEntity();
    n.setTenantId(tenantId);
    n.setEventType(PracticeDocStatuses.normalizeNotificationEvent(str(body.get("eventType"))));
    String title = blankToNull(str(body.get("title")));
    if (title == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title required");
    }
    n.setTitle(title);
    n.setBody(blankToNull(str(body.get("body"))));
    n.setAccountId(longOrNull(body.get("accountId")));
    n.setTargetType(blankToNull(str(body.get("targetType"))));
    n.setTargetId(longOrNull(body.get("targetId")));
    n.setRecipientUserId(blankToNull(str(body.get("recipientUserId"))));
    n.setStatus(PracticeDocStatuses.normalizeNotificationStatus(str(body.get("status"))));
    n.setChannel(PracticeDocStatuses.normalizeNotificationChannel(str(body.get("channel"))));
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      n.setAttributes(copy);
    }
    return notificationRepository.save(n);
  }

  @Transactional
  public Map<String, Object> markRead(Long id) {
    PracticeNotificationEntity n = require(id);
    n.setStatus("READ");
    n.setReadAt(Instant.now());
    n.touch();
    return toMap(notificationRepository.save(n));
  }

  @Transactional
  public Map<String, Object> dismiss(Long id) {
    PracticeNotificationEntity n = require(id);
    n.setStatus("DISMISSED");
    n.touch();
    return toMap(notificationRepository.save(n));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeNotificationEntity n = require(id);
    n.softDelete();
    return toMap(notificationRepository.save(n));
  }

  private PracticeNotificationEntity require(Long id) {
    String tenantId = TenantIds.require();
    return notificationRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
  }

  static Map<String, Object> toMap(PracticeNotificationEntity n) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", n.getId());
    m.put("eventType", n.getEventType());
    m.put("title", n.getTitle());
    m.put("body", n.getBody());
    m.put("accountId", n.getAccountId());
    m.put("targetType", n.getTargetType());
    m.put("targetId", n.getTargetId());
    m.put("recipientUserId", n.getRecipientUserId());
    m.put("status", n.getStatus());
    m.put("channel", n.getChannel());
    m.put("readAt", n.getReadAt() == null ? null : n.getReadAt().toString());
    m.put("createdAt", n.getCreatedAt() == null ? null : n.getCreatedAt().toString());
    m.put("attributes", n.getAttributes());
    return m;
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
}
