package com.shopmanagement.crmservice.persistence.repo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticeExpenseEntity;

public interface PracticeExpenseRepository extends JpaRepository<PracticeExpenseEntity, Long> {

  Optional<PracticeExpenseEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<PracticeExpenseEntity> findByTenantIdAndDeletedAtIsNullOrderByExpenseDateDescIdDesc(
      String tenantId);

  @Query(
      """
      select coalesce(sum(e.amount), 0) from PracticeExpenseEntity e
      where e.tenantId = :tenantId and e.deletedAt is null
        and e.expenseDate >= :from and e.expenseDate <= :to
      """)
  BigDecimal sumInPeriod(
      @Param("tenantId") String tenantId,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to);
}
