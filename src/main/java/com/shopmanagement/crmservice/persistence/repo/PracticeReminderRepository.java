package com.shopmanagement.crmservice.persistence.repo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeReminderEntity;

public interface PracticeReminderRepository extends JpaRepository<PracticeReminderEntity, Long> {

  List<PracticeReminderEntity> findByTenantIdAndDeletedAtIsNullOrderByRemindAtAsc(String tenantId);

  List<PracticeReminderEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByRemindAtAsc(String tenantId, String status);

  List<PracticeReminderEntity>
      findByTenantIdAndRemindAtLessThanEqualAndStatusAndDeletedAtIsNullOrderByRemindAtAsc(
          String tenantId, Instant until, String status);

  Optional<PracticeReminderEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);
}
