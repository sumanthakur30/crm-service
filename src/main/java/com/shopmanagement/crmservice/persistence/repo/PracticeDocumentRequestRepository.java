package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentRequestEntity;

public interface PracticeDocumentRequestRepository
    extends JpaRepository<PracticeDocumentRequestEntity, Long> {

  List<PracticeDocumentRequestEntity> findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
      String tenantId);

  List<PracticeDocumentRequestEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
          String tenantId, Long accountId);

  List<PracticeDocumentRequestEntity>
      findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(String tenantId, String status);

  List<PracticeDocumentRequestEntity>
      findByTenantIdAndAccountIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
          String tenantId, Long accountId, String status);

  Optional<PracticeDocumentRequestEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  long countByTenantIdAndAccountIdAndDeletedAtIsNull(String tenantId, Long accountId);
}
