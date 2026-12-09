package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeCommunicationLogEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeCommunicationLogRepository;
import com.shopmanagement.crmservice.practice.PracticeDocStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

/** Client 360 communication log (calls / meetings / notes / follow-ups). */
@Service
public class PracticeCommunicationService {

  private final PracticeCommunicationLogRepository communicationRepository;
  private final CrmAccountRepository accountRepository;
  private final PracticeNotificationService notificationService;

  public PracticeCommunicationService(
      PracticeCommunicationLogRepository communicationRepository,
      CrmAccountRepository accountRepository,
      PracticeNotificationService notificationService) {
    this.communicationRepository = communicationRepository;
    this.accountRepository = accountRepository;
    this.notificationService = notificationService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId) {
    String tenantId = TenantIds.require();
    if (accountId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountId required");
    }
    ensureAccount(accountId);
    return communicationRepository
        .findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByOccurredAtDesc(tenantId, accountId)
        .stream()
        .map(PracticeCommunicationService::toMap)
        .toList();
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
    PracticeCommunicationLogEntity c = new PracticeCommunicationLogEntity();
    c.setTenantId(tenantId);
    c.setAccountId(accountId);
    c.setChannel(PracticeDocStatuses.normalizeCommChannel(str(body.get("channel"))));
    c.setDirection(PracticeDocStatuses.normalizeCommDirection(str(body.get("direction"))));
    c.setSubject(blankToNull(str(body.get("subject"))));
    c.setBody(blankToNull(str(body.get("body"))));
    Instant occurred = instantOrNull(body.get("occurredAt"));
    c.setOccurredAt(occurred == null ? Instant.now() : occurred);
    c.setCreatedBy(blankToNull(str(body.get("createdBy"))));
    Instant followUp = instantOrNull(body.get("followUpAt"));
    c.setFollowUpAt(followUp);
    c.setFollowUpDone(boolOr(body.get("followUpDone"), false));
    c.setRelatedTaskId(longOrNull(body.get("relatedTaskId")));
    c.setRelatedDocumentRequestId(longOrNull(body.get("relatedDocumentRequestId")));
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      c.setAttributes(copy);
    }
    PracticeCommunicationLogEntity saved = communicationRepository.save(c);
    if (followUp != null && !c.isFollowUpDone()) {
      notificationService.createInternal(
          Map.of(
              "eventType",
              "COMM_FOLLOW_UP",
              "title",
              "Follow-up: " + (c.getSubject() == null ? c.getChannel() : c.getSubject()),
              "body",
              c.getBody() == null ? "" : c.getBody(),
              "accountId",
              accountId,
              "targetType",
              "COMMUNICATION",
              "targetId",
              saved.getId(),
              "channel",
              "IN_APP"));
    }
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeCommunicationLogEntity c = require(id);
    if (body.containsKey("channel")) {
      c.setChannel(PracticeDocStatuses.normalizeCommChannel(str(body.get("channel"))));
    }
    if (body.containsKey("direction")) {
      c.setDirection(PracticeDocStatuses.normalizeCommDirection(str(body.get("direction"))));
    }
    if (body.containsKey("subject")) {
      c.setSubject(blankToNull(str(body.get("subject"))));
    }
    if (body.containsKey("body")) {
      c.setBody(blankToNull(str(body.get("body"))));
    }
    if (body.containsKey("occurredAt")) {
      Instant occurred = instantOrNull(body.get("occurredAt"));
      if (occurred != null) {
        c.setOccurredAt(occurred);
      }
    }
    if (body.containsKey("followUpAt")) {
      c.setFollowUpAt(instantOrNull(body.get("followUpAt")));
    }
    if (body.containsKey("followUpDone")) {
      c.setFollowUpDone(boolOr(body.get("followUpDone"), c.isFollowUpDone()));
    }
    if (body.containsKey("relatedTaskId")) {
      c.setRelatedTaskId(longOrNull(body.get("relatedTaskId")));
    }
    if (body.containsKey("relatedDocumentRequestId")) {
      c.setRelatedDocumentRequestId(longOrNull(body.get("relatedDocumentRequestId")));
    }
    c.touch();
    return toMap(communicationRepository.save(c));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeCommunicationLogEntity c = require(id);
    c.softDelete();
    return toMap(communicationRepository.save(c));
  }

  private PracticeCommunicationLogEntity require(Long id) {
    String tenantId = TenantIds.require();
    return communicationRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Communication not found"));
  }

  private void ensureAccount(Long accountId) {
    String tenantId = TenantIds.require();
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown accountId"));
  }

  static Map<String, Object> toMap(PracticeCommunicationLogEntity c) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", c.getId());
    m.put("accountId", c.getAccountId());
    m.put("channel", c.getChannel());
    m.put("direction", c.getDirection());
    m.put("subject", c.getSubject());
    m.put("body", c.getBody());
    m.put("occurredAt", c.getOccurredAt() == null ? null : c.getOccurredAt().toString());
    m.put("createdBy", c.getCreatedBy());
    m.put("followUpAt", c.getFollowUpAt() == null ? null : c.getFollowUpAt().toString());
    m.put("followUpDone", c.isFollowUpDone());
    m.put("relatedTaskId", c.getRelatedTaskId());
    m.put("relatedDocumentRequestId", c.getRelatedDocumentRequestId());
    m.put("attributes", c.getAttributes());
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

  private static Instant instantOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return Instant.parse(String.valueOf(o).trim());
  }

  private static boolean boolOr(Object o, boolean def) {
    if (o == null) {
      return def;
    }
    if (o instanceof Boolean b) {
      return b;
    }
    return Boolean.parseBoolean(String.valueOf(o));
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
