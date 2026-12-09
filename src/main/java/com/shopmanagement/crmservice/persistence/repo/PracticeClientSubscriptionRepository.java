package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeClientSubscriptionEntity;

public interface PracticeClientSubscriptionRepository
    extends JpaRepository<PracticeClientSubscriptionEntity, Long> {

  List<PracticeClientSubscriptionEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
          String tenantId, Long accountId);

  List<PracticeClientSubscriptionEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId);

  List<PracticeClientSubscriptionEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId, String status);

  Optional<PracticeClientSubscriptionEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
