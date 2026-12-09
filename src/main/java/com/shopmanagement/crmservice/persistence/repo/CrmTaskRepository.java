package com.shopmanagement.crmservice.persistence.repo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.CrmTaskEntity;

public interface CrmTaskRepository extends JpaRepository<CrmTaskEntity, Long> {

  Optional<CrmTaskEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<CrmTaskEntity> findByTenantIdAndStatusAndDeletedAtIsNullOrderByDueAtAsc(String tenantId, String status);

  List<CrmTaskEntity> findByTenantIdAndStatusAndDueAtBeforeAndDeletedAtIsNullOrderByDueAtAsc(
      String tenantId, String status, Instant before);

  List<CrmTaskEntity> findByTenantIdAndStatusAndDueAtGreaterThanEqualAndDueAtLessThanAndDeletedAtIsNullOrderByDueAtAsc(
      String tenantId, String status, Instant fromInclusive, Instant toExclusive);

  List<CrmTaskEntity>
      findByTenantIdAndRelatedTypeAndRelatedIdAndSourceCodeAndStatusAndDeletedAtIsNullOrderByIdAsc(
          String tenantId, String relatedType, Long relatedId, String sourceCode, String status);

  boolean existsByTenantIdAndRelatedTypeAndRelatedIdAndSlaPolicyIdAndStatusAndDeletedAtIsNull(
      String tenantId, String relatedType, Long relatedId, Long slaPolicyId, String status);

  long countByTenantIdAndStatusAndDueAtBeforeAndDeletedAtIsNull(
      String tenantId, String status, Instant before);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);

  @Query(
      """
      SELECT COUNT(t) FROM CrmTaskEntity t
      WHERE t.tenantId = :tenantId AND t.status = :status AND t.dueAt < :before AND t.deletedAt IS NULL
        AND (
          :scopeMode IS NULL OR :scopeMode = 'ORG' OR :scopeMode = 'TEAM'
          OR (:scopeMode = 'OWN' AND t.ownerUserId = :scopeUserId)
        )
      """)
  long countOverdueScoped(
      @Param("tenantId") String tenantId,
      @Param("status") String status,
      @Param("before") Instant before,
      @Param("scopeMode") String scopeMode,
      @Param("scopeUserId") String scopeUserId);
}
