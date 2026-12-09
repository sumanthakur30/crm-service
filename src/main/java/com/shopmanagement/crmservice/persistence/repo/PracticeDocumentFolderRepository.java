package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentFolderEntity;

public interface PracticeDocumentFolderRepository
    extends JpaRepository<PracticeDocumentFolderEntity, Long> {

  List<PracticeDocumentFolderEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByFiscalYearDescNameAsc(
          String tenantId, Long accountId);

  List<PracticeDocumentFolderEntity>
      findByTenantIdAndAccountIdAndFiscalYearAndDeletedAtIsNullOrderByNameAsc(
          String tenantId, Long accountId, String fiscalYear);

  Optional<PracticeDocumentFolderEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  Optional<PracticeDocumentFolderEntity>
      findByTenantIdAndAccountIdAndFiscalYearAndNameAndDeletedAtIsNull(
          String tenantId, Long accountId, String fiscalYear, String name);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
