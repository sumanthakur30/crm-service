package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeCreditNoteEntity;

public interface PracticeCreditNoteRepository
    extends JpaRepository<PracticeCreditNoteEntity, Long> {

  Optional<PracticeCreditNoteEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  List<PracticeCreditNoteEntity>
      findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(
          String tenantId, Long invoiceId);

  List<PracticeCreditNoteEntity> findByTenantIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(
      String tenantId);
}
