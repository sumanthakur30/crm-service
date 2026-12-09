package com.shopmanagement.crmservice.persistence.repo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticePaymentEntity;

public interface PracticePaymentRepository extends JpaRepository<PracticePaymentEntity, Long> {

  Optional<PracticePaymentEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<PracticePaymentEntity> findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByPaymentDateDescIdDesc(
      String tenantId, Long invoiceId);

  List<PracticePaymentEntity> findByTenantIdAndDeletedAtIsNullOrderByPaymentDateDescIdDesc(
      String tenantId);

  List<PracticePaymentEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByPaymentDateDescIdDesc(
          String tenantId, Long accountId);

  long countByTenantIdAndDeletedAtIsNull(String tenantId);

  @Query(
      """
      select coalesce(sum(p.amount), 0) from PracticePaymentEntity p
      where p.tenantId = :tenantId and p.deletedAt is null
        and p.paymentDate >= :from and p.paymentDate <= :to
      """)
  BigDecimal sumCollected(
      @Param("tenantId") String tenantId,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to);
}
