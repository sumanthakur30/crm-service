package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeFinanceAuditEntity;

public interface PracticeFinanceAuditRepository
    extends JpaRepository<PracticeFinanceAuditEntity, Long> {

  List<PracticeFinanceAuditEntity>
      findByTenantIdAndEntityTypeAndEntityIdOrderByCreatedAtDesc(
          String tenantId, String entityType, Long entityId);
}
