package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeAuditEventEntity;

public interface PracticeAuditEventRepository
    extends JpaRepository<PracticeAuditEventEntity, Long> {

  List<PracticeAuditEventEntity> findByTenantIdOrderByCreatedAtDesc(String tenantId);

  List<PracticeAuditEventEntity>
      findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
          String tenantId, String entityType, Long entityId);

  List<PracticeAuditEventEntity> findByTenantIdAndEntityTypeOrderByCreatedAtDesc(
      String tenantId, String entityType);
}
