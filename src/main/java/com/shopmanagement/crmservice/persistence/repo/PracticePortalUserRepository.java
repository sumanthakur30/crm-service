package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticePortalUserEntity;

public interface PracticePortalUserRepository
    extends JpaRepository<PracticePortalUserEntity, Long> {

  List<PracticePortalUserEntity> findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(
      String tenantId);

  List<PracticePortalUserEntity> findByTenantIdAndAccountIdAndDeletedAtIsNull(
      String tenantId, Long accountId);

  Optional<PracticePortalUserEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticePortalUserEntity> findByTenantIdAndUserIdAndDeletedAtIsNull(
      String tenantId, String userId);

  Optional<PracticePortalUserEntity>
      findByTenantIdAndUserIdAndActiveTrueAndDeletedAtIsNull(String tenantId, String userId);
}
