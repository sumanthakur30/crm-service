package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeServiceItemEntity;

public interface PracticeServiceItemRepository
    extends JpaRepository<PracticeServiceItemEntity, Long> {

  List<PracticeServiceItemEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
      String tenantId);

  List<PracticeServiceItemEntity>
      findByTenantIdAndCategoryIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
          String tenantId, Long categoryId);

  Optional<PracticeServiceItemEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeServiceItemEntity> findByTenantIdAndCodeAndDeletedAtIsNull(
      String tenantId, String code);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);
}
