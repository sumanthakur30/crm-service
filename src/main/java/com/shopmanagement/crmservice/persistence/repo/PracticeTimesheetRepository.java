package com.shopmanagement.crmservice.persistence.repo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticeTimesheetEntity;

public interface PracticeTimesheetRepository extends JpaRepository<PracticeTimesheetEntity, Long> {

  List<PracticeTimesheetEntity> findByTenantIdAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
      String tenantId);

  List<PracticeTimesheetEntity>
      findByTenantIdAndEmployeeIdAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
          String tenantId, Long employeeId);

  List<PracticeTimesheetEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
          String tenantId, Long accountId);

  List<PracticeTimesheetEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
          String tenantId, String status);

  List<PracticeTimesheetEntity>
      findByTenantIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
          String tenantId, LocalDate from, LocalDate to);

  Optional<PracticeTimesheetEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndStatusAndDeletedAtIsNull(String tenantId, String status);

  @Query(
      """
      select coalesce(sum(t.hours), 0) from PracticeTimesheetEntity t
      where t.tenantId = :tenantId and t.deletedAt is null
        and t.status in :statuses
        and t.workDate >= :from and t.workDate <= :to
      """)
  BigDecimal sumHoursInPeriod(
      @Param("tenantId") String tenantId,
      @Param("statuses") Collection<String> statuses,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to);

  @Query(
      """
      select coalesce(sum(t.hours), 0) from PracticeTimesheetEntity t
      where t.tenantId = :tenantId and t.deletedAt is null
        and t.employeeId = :employeeId
        and t.status in :statuses
        and t.workDate >= :from and t.workDate <= :to
      """)
  BigDecimal sumHoursForEmployee(
      @Param("tenantId") String tenantId,
      @Param("employeeId") Long employeeId,
      @Param("statuses") Collection<String> statuses,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to);
}
