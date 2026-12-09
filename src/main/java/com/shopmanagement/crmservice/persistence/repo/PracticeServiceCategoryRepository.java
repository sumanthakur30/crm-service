package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeServiceCategoryEntity;

public interface PracticeServiceCategoryRepository
    extends JpaRepository<PracticeServiceCategoryEntity, Long> {

  List<PracticeServiceCategoryEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
      String tenantId);

  Optional<PracticeServiceCategoryEntity> findByTenantIdAndCodeAndDeletedAtIsNull(
      String tenantId, String code);

  Optional<PracticeServiceCategoryEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);
}
