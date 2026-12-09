package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmVehicleOwnerEntity;

public interface CrmVehicleOwnerRepository extends JpaRepository<CrmVehicleOwnerEntity, Long> {

  Optional<CrmVehicleOwnerEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmVehicleOwnerEntity> findByTenantIdAndVehicleIdAndDeletedAtIsNullOrderByEffectiveFromDesc(
      String tenantId, Long vehicleId);

  List<CrmVehicleOwnerEntity>
      findByTenantIdAndAccountIdAndEffectiveToIsNullAndDeletedAtIsNullOrderByUpdatedAtDesc(
          String tenantId, Long accountId);

  Optional<CrmVehicleOwnerEntity>
      findFirstByTenantIdAndVehicleIdAndPrimaryTrueAndEffectiveToIsNullAndDeletedAtIsNull(
          String tenantId, Long vehicleId);

  List<CrmVehicleOwnerEntity>
      findByTenantIdAndVehicleIdAndEffectiveToIsNullAndDeletedAtIsNullOrderByIdAsc(
          String tenantId, Long vehicleId);
}
