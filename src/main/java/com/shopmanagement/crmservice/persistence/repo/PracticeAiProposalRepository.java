package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeAiProposalEntity;

public interface PracticeAiProposalRepository
    extends JpaRepository<PracticeAiProposalEntity, Long> {

  List<PracticeAiProposalEntity> findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(
      String tenantId);

  List<PracticeAiProposalEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(String tenantId, String status);

  List<PracticeAiProposalEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(
          String tenantId, Long accountId);

  Optional<PracticeAiProposalEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);
}
