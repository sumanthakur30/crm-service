package com.shopmanagement.crmservice.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopmanagement.crmservice.persistence.entity.PracticeFinanceAuditEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeFinanceAuditRepository;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeFinanceAuditService {

  private final PracticeFinanceAuditRepository auditRepository;

  public PracticeFinanceAuditService(PracticeFinanceAuditRepository auditRepository) {
    this.auditRepository = auditRepository;
  }

  @Transactional
  public void record(
      String entityType, Long entityId, String action, String summary, Map<String, Object> payload) {
    PracticeFinanceAuditEntity row = new PracticeFinanceAuditEntity();
    row.setTenantId(TenantIds.require());
    row.setEntityType(entityType);
    row.setEntityId(entityId);
    row.setAction(action);
    row.setActorUserId(TenantIds.currentUserOrNull());
    row.setSummary(summary);
    row.setPayload(payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload));
    auditRepository.save(row);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String entityType, Long entityId) {
    return auditRepository
        .findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
            TenantIds.require(), entityType, entityId)
        .stream()
        .map(
            a -> {
              Map<String, Object> m = new LinkedHashMap<>();
              m.put("id", a.getId());
              m.put("entityType", a.getEntityType());
              m.put("entityId", a.getEntityId());
              m.put("action", a.getAction());
              m.put("actorUserId", a.getActorUserId());
              m.put("summary", a.getSummary());
              m.put("payload", a.getPayload());
              m.put("createdAt", a.getCreatedAt() == null ? null : a.getCreatedAt().toString());
              return m;
            })
        .toList();
  }
}
