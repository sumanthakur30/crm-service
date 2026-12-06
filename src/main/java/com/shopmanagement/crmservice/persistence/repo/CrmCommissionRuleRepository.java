package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmCommissionRuleEntity;

public interface CrmCommissionRuleRepository extends JpaRepository<CrmCommissionRuleEntity, Long> {

  Optional<CrmCommissionRuleEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmCommissionRuleEntity> findByTenantIdAndDeletedAtIsNullOrderByPriorityAscProductTypeAsc(
      String tenantId);

  List<CrmCommissionRuleEntity>
      findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderByPriorityAscIdAsc(String tenantId);
}
