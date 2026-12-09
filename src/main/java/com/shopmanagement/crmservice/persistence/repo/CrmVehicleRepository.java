package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmVehicleEntity;

public interface CrmVehicleRepository extends JpaRepository<CrmVehicleEntity, Long> {

  Optional<CrmVehicleEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  Optional<CrmVehicleEntity> findByTenantIdAndRegistrationNumberAndDeletedAtIsNull(
      String tenantId, String registrationNumber);

  List<CrmVehicleEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId);
}
