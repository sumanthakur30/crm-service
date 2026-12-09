package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeTaskEntity;

public interface PracticeTaskRepository extends JpaRepository<PracticeTaskEntity, Long> {

  List<PracticeTaskEntity>
      findByTenantIdAndAssignmentIdAndDeletedAtIsNullOrderBySortOrderAscIdAsc(
          String tenantId, Long assignmentId);

  List<PracticeTaskEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId);

  List<PracticeTaskEntity>
      findByTenantIdAndAssigneeUserIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
          String tenantId, String assigneeUserId);

  List<PracticeTaskEntity> findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long accountId);

  List<PracticeTaskEntity> findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, String status);

  Optional<PracticeTaskEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);

  long countByTenantIdAndDeletedAtIsNullAndStatusNotIn(String tenantId, List<String> statuses);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
