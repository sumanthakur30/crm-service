package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeCommunicationLogEntity;

public interface PracticeCommunicationLogRepository
    extends JpaRepository<PracticeCommunicationLogEntity, Long> {

  List<PracticeCommunicationLogEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByOccurredAtDesc(
          String tenantId, Long accountId);

  Optional<PracticeCommunicationLogEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
