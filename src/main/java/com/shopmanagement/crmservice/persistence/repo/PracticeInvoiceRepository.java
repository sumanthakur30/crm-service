package com.shopmanagement.crmservice.persistence.repo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceEntity;

public interface PracticeInvoiceRepository extends JpaRepository<PracticeInvoiceEntity, Long> {

  Optional<PracticeInvoiceEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  List<PracticeInvoiceEntity> findByTenantIdAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(
      String tenantId);

  List<PracticeInvoiceEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(
          String tenantId, Long accountId);

  List<PracticeInvoiceEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(
          String tenantId, String status);

  List<PracticeInvoiceEntity>
      findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAscIdAsc(
          String tenantId, Collection<String> statuses);

  long countByTenantIdAndStatusInAndDeletedAtIsNull(
      String tenantId, Collection<String> statuses);

  @Query(
      """
      select coalesce(sum(i.outstandingAmount), 0) from PracticeInvoiceEntity i
      where i.tenantId = :tenantId and i.deletedAt is null and i.status in :statuses
      """)
  BigDecimal sumOutstanding(
      @Param("tenantId") String tenantId, @Param("statuses") Collection<String> statuses);

  @Query(
      """
      select coalesce(sum(i.paidAmount), 0) from PracticeInvoiceEntity i
      where i.tenantId = :tenantId and i.deletedAt is null
        and i.invoiceDate >= :from and i.invoiceDate <= :to
      """)
  BigDecimal sumPaidInPeriod(
      @Param("tenantId") String tenantId,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
