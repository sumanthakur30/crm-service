package com.shopmanagement.crmservice.persistence.repo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.shopmanagement.crmservice.persistence.entity.PracticeDebitNoteEntity;

public interface PracticeDebitNoteRepository extends JpaRepository<PracticeDebitNoteEntity, Long> {

  Optional<PracticeDebitNoteEntity> findByTenantIdAndIdAndDeletedAtIsNull(
      String tenantId, Long id);

  List<PracticeDebitNoteEntity> findByTenantIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(
      String tenantId);

  List<PracticeDebitNoteEntity>
      findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(
          String tenantId, Long accountId);
}
