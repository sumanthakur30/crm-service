package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;

public interface CrmPolicyRepository extends JpaRepository<CrmPolicyEntity, Long> {

  Optional<CrmPolicyEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmPolicyEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId);

  List<CrmPolicyEntity> findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, String status);

  List<CrmPolicyEntity> findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long accountId);

  List<CrmPolicyEntity> findByTenantIdAndAccountIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long accountId, String status);

  Optional<CrmPolicyEntity> findByTenantIdAndPolicyNumberAndDeletedAtIsNull(
      String tenantId, String policyNumber);
}
