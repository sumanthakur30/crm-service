package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeBranchEntity;

public interface PracticeBranchRepository extends JpaRepository<PracticeBranchEntity, Long> {

  List<PracticeBranchEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
      String tenantId);

  List<PracticeBranchEntity>
      findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(String tenantId);

  Optional<PracticeBranchEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  Optional<PracticeBranchEntity> findByTenantIdAndCodeAndDeletedAtIsNull(
      String tenantId, String code);
}
