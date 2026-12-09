package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeComplianceItemHistoryEntity;

public interface PracticeComplianceItemHistoryRepository
    extends JpaRepository<PracticeComplianceItemHistoryEntity, Long> {

  List<PracticeComplianceItemHistoryEntity>
      findByTenantIdAndComplianceItemIdOrderByChangedAtDesc(String tenantId, Long complianceItemId);
}
