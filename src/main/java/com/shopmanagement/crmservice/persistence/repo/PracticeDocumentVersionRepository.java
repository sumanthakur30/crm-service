package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentVersionEntity;

public interface PracticeDocumentVersionRepository
    extends JpaRepository<PracticeDocumentVersionEntity, Long> {

  List<PracticeDocumentVersionEntity>
      findByTenantIdAndDocumentIdOrderByVersionNoDesc(String tenantId, Long documentId);

  Optional<PracticeDocumentVersionEntity> findByTenantIdAndDocumentIdAndVersionNo(
      String tenantId, Long documentId, int versionNo);

  Optional<PracticeDocumentVersionEntity> findByTenantIdAndId(String tenantId, Long id);
}
