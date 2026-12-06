package com.shopmanagement.crmservice.persistence.repo;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmPolicyRenewalEntity;

public interface CrmPolicyRenewalRepository extends JpaRepository<CrmPolicyRenewalEntity, Long> {

  Optional<CrmPolicyRenewalEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmPolicyRenewalEntity> findByTenantIdAndDeletedAtIsNullOrderByDueDateAsc(String tenantId);

  List<CrmPolicyRenewalEntity> findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
      String tenantId, Collection<String> statuses);

  List<CrmPolicyRenewalEntity> findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByDueDateDesc(
      String tenantId, Long policyId);

  Optional<CrmPolicyRenewalEntity> findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
      String tenantId, Long policyId, Collection<String> statuses);
}
