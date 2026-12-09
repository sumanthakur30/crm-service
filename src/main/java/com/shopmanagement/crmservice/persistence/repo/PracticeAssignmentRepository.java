package com.shopmanagement.crmservice.persistence.repo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;

public interface PracticeAssignmentRepository
    extends JpaRepository<PracticeAssignmentEntity, Long> {

  List<PracticeAssignmentEntity> findByTenantIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
      String tenantId);

  List<PracticeAssignmentEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
          String tenantId, Long accountId);

  List<PracticeAssignmentEntity>
      findByTenantIdAndAssigneeUserIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
          String tenantId, String assigneeUserId);

  List<PracticeAssignmentEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
          String tenantId, String status);

  List<PracticeAssignmentEntity>
      findByTenantIdAndDueDateBetweenAndDeletedAtIsNullOrderByDueDateAsc(
          String tenantId, LocalDate from, LocalDate to);

  Optional<PracticeAssignmentEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeAssignmentEntity>
      findByTenantIdAndSubscriptionIdAndPeriodKeyAndDeletedAtIsNull(
          String tenantId, Long subscriptionId, String periodKey);

  Optional<PracticeAssignmentEntity>
      findByTenantIdAndComplianceItemIdAndAccountIdAndPeriodKeyAndDeletedAtIsNull(
          String tenantId, Long complianceItemId, Long accountId, String periodKey);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);

  long countByTenantIdAndDeletedAtIsNullAndStatusNotIn(String tenantId, List<String> statuses);

  long countByTenantIdAndDueDateBeforeAndDeletedAtIsNullAndStatusNotIn(
      String tenantId, LocalDate before, List<String> statuses);

  long countByTenantIdAndDueDateBetweenAndDeletedAtIsNullAndStatusNotIn(
      String tenantId, LocalDate from, LocalDate to, List<String> statuses);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);

  long countByTenantIdAndComplianceStatusAndDeletedAtIsNull(
      String tenantId, String complianceStatus);
}
