package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeIntegrationConfigEntity;

public interface PracticeIntegrationConfigRepository
    extends JpaRepository<PracticeIntegrationConfigEntity, Long> {

  List<PracticeIntegrationConfigEntity> findByTenantIdAndDeletedAtIsNullOrderByIntegrationCodeAsc(
      String tenantId);

  Optional<PracticeIntegrationConfigEntity> findByTenantIdAndIntegrationCodeAndDeletedAtIsNull(
      String tenantId, String integrationCode);

  Optional<PracticeIntegrationConfigEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);
}
