package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeNotificationEntity;

public interface PracticeNotificationRepository
    extends JpaRepository<PracticeNotificationEntity, Long> {

  List<PracticeNotificationEntity> findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(
      String tenantId);

  List<PracticeNotificationEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(String tenantId, String status);

  List<PracticeNotificationEntity>
      findByTenantIdAndRecipientUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
          String tenantId, String recipientUserId);

  Optional<PracticeNotificationEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);
}
