package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticeProposalEntity;

public interface PracticeProposalRepository extends JpaRepository<PracticeProposalEntity, Long> {

  List<PracticeProposalEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId);

  List<PracticeProposalEntity> findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long accountId);

  List<PracticeProposalEntity> findByTenantIdAndLeadIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long leadId);

  List<PracticeProposalEntity> findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, String status);

  Optional<PracticeProposalEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  @Query(
      """
      select coalesce(max(p.versionNo), 0) from PracticeProposalEntity p
      where p.tenantId = :tenantId and p.proposalNumber = :proposalNumber and p.deletedAt is null
      """)
  int maxVersionNo(@Param("tenantId") String tenantId, @Param("proposalNumber") String proposalNumber);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);
}
