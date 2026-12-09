package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeEmployeeEntity;

public interface PracticeEmployeeRepository extends JpaRepository<PracticeEmployeeEntity, Long> {

  List<PracticeEmployeeEntity> findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
      String tenantId);

  List<PracticeEmployeeEntity>
      findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
          String tenantId);

  Optional<PracticeEmployeeEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeEmployeeEntity> findByTenantIdAndUserIdAndDeletedAtIsNull(
      String tenantId, String userId);

  long countByTenantIdAndActiveTrueAndDeletedAtIsNull(String tenantId);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);
}
