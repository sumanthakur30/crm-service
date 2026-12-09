package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmPolicyVehicleEntity;

public interface CrmPolicyVehicleRepository extends JpaRepository<CrmPolicyVehicleEntity, Long> {

  Optional<CrmPolicyVehicleEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmPolicyVehicleEntity> findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoAsc(
      String tenantId, Long policyId);

  List<CrmPolicyVehicleEntity> findByTenantIdAndVehicleIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long vehicleId);

  Optional<CrmPolicyVehicleEntity> findByTenantIdAndPolicyIdAndVehicleIdAndDeletedAtIsNull(
      String tenantId, Long policyId, Long vehicleId);

  Optional<CrmPolicyVehicleEntity> findFirstByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoDesc(
      String tenantId, Long policyId);
}
