package com.shopmanagement.crmservice.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.PracticeAuditEventEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeAuditEventRepository;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeAuditService {

  private final PracticeAuditEventRepository auditRepository;

  public PracticeAuditService(PracticeAuditEventRepository auditRepository) {
    this.auditRepository = auditRepository;
  }

  @Transactional
  public void record(
      String entityType, Long entityId, String action, String summary, Map<String, Object> payload) {
    PracticeAuditEventEntity row = new PracticeAuditEventEntity();
    row.setTenantId(TenantIds.require());
    row.setEntityType(entityType);
    row.setEntityId(entityId);
    row.setAction(action);
    row.setActorUserId(TenantIds.currentUserOrNull());
    row.setActorRole(TenantContextFilter.getCurrentAuthRole());
    row.setSummary(summary);
    row.setPayload(payload == null ? new LinkedHashMap<>() : new LinkedHashMap<>(payload));
    auditRepository.save(row);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String entityType, Long entityId, Integer limit) {
    String tenantId = TenantIds.require();
    List<PracticeAuditEventEntity> rows;
    if (entityType != null && !entityType.isBlank() && entityId != null) {
      rows =
          auditRepository.findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
              tenantId, entityType.trim().toUpperCase(), entityId);
    } else if (entityType != null && !entityType.isBlank()) {
      rows =
          auditRepository.findByTenantIdAndEntityTypeOrderByCreatedAtDesc(
              tenantId, entityType.trim().toUpperCase());
    } else {
      rows = auditRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
    }
    int cap = limit == null || limit < 1 ? 100 : Math.min(limit, 500);
    return rows.stream().limit(cap).map(this::toMap).toList();
  }

  private Map<String, Object> toMap(PracticeAuditEventEntity a) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", a.getId());
    m.put("entityType", a.getEntityType());
    m.put("entityId", a.getEntityId());
    m.put("action", a.getAction());
    m.put("actorUserId", a.getActorUserId());
    m.put("actorRole", a.getActorRole());
    m.put("summary", a.getSummary());
    m.put("payload", a.getPayload());
    m.put("createdAt", a.getCreatedAt() == null ? null : a.getCreatedAt().toString());
    return m;
  }
}
