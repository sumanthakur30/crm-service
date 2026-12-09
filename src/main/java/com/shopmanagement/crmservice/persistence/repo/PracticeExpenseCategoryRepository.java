package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeExpenseCategoryEntity;

public interface PracticeExpenseCategoryRepository
    extends JpaRepository<PracticeExpenseCategoryEntity, Long> {

  List<PracticeExpenseCategoryEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
      String tenantId);

  Optional<PracticeExpenseCategoryEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeExpenseCategoryEntity> findByTenantIdAndCodeAndDeletedAtIsNull(
      String tenantId, String code);
}
