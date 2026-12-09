package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentCategoryEntity;

public interface PracticeDocumentCategoryRepository
    extends JpaRepository<PracticeDocumentCategoryEntity, Long> {

  List<PracticeDocumentCategoryEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
      String tenantId);

  List<PracticeDocumentCategoryEntity>
      findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(String tenantId);

  Optional<PracticeDocumentCategoryEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeDocumentCategoryEntity> findByTenantIdAndCodeAndDeletedAtIsNull(
      String tenantId, String code);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);
}
