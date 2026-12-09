package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;

public interface CrmAccountRepository extends JpaRepository<CrmAccountEntity, Long> {

  List<CrmAccountEntity> findByTenantIdAndDeletedAtIsNullOrderByNameAsc(String tenantId);

  List<CrmAccountEntity> findByTenantIdAndBranchIdAndDeletedAtIsNullOrderByNameAsc(
      String tenantId, Long branchId);

  List<CrmAccountEntity> findByTenantIdAndPartnerOwnerUserIdAndDeletedAtIsNullOrderByNameAsc(
      String tenantId, String partnerOwnerUserId);

  List<CrmAccountEntity>
      findByTenantIdAndBranchIdAndPartnerOwnerUserIdAndDeletedAtIsNullOrderByNameAsc(
          String tenantId, Long branchId, String partnerOwnerUserId);

  Optional<CrmAccountEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);

  long countByTenantIdAndClientStatusAndDeletedAtIsNull(String tenantId, String clientStatus);
}
