package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.CrmCommissionEntryEntity;

public interface CrmCommissionEntryRepository extends JpaRepository<CrmCommissionEntryEntity, Long> {

  Optional<CrmCommissionEntryEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmCommissionEntryEntity> findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(String tenantId);

  List<CrmCommissionEntryEntity> findByTenantIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
      String tenantId, String status);

  List<CrmCommissionEntryEntity>
      findByTenantIdAndAgentUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
          String tenantId, String agentUserId);

  List<CrmCommissionEntryEntity>
      findByTenantIdAndAgentUserIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
          String tenantId, String agentUserId, String status);

  List<CrmCommissionEntryEntity> findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByCreatedAtDesc(
      String tenantId, Long policyId);

  Optional<CrmCommissionEntryEntity>
      findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
          String tenantId, Long policyId, java.util.Collection<String> statuses);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);

  @Query(
      """
      SELECT COALESCE(SUM(e.agentAmount), 0) FROM CrmCommissionEntryEntity e
      WHERE e.tenantId = :tenantId AND e.status = :status AND e.deletedAt IS NULL
      """)
  java.math.BigDecimal sumAgentAmountByStatus(
      @Param("tenantId") String tenantId, @Param("status") String status);
}
