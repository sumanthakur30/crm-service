package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceLineEntity;

public interface PracticeInvoiceLineRepository
    extends JpaRepository<PracticeInvoiceLineEntity, Long> {

  List<PracticeInvoiceLineEntity> findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByLineNoAsc(
      String tenantId, Long invoiceId);
}
