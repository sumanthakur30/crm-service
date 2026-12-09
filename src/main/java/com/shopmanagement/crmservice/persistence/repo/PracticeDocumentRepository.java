package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentEntity;

public interface PracticeDocumentRepository extends JpaRepository<PracticeDocumentEntity, Long> {

  List<PracticeDocumentEntity> findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId, Long accountId);

  List<PracticeDocumentEntity>
      findByTenantIdAndAccountIdAndFolderIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
          String tenantId, Long accountId, Long folderId);

  List<PracticeDocumentEntity>
      findByTenantIdAndDocumentRequestIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
          String tenantId, Long documentRequestId);

  Optional<PracticeDocumentEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
