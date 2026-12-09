package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeComplianceItemEntity;

public interface PracticeComplianceItemRepository
    extends JpaRepository<PracticeComplianceItemEntity, Long> {

  List<PracticeComplianceItemEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
      String tenantId);

  List<PracticeComplianceItemEntity>
      findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(String tenantId);

  Optional<PracticeComplianceItemEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeComplianceItemEntity> findByTenantIdAndCodeAndDeletedAtIsNull(
      String tenantId, String code);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);

  long countByTenantIdAndActiveTrueAndDeletedAtIsNull(String tenantId);
}
