package com.shopmanagement.crmservice.persistence.repo;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceSequenceEntity;

import jakarta.persistence.LockModeType;

public interface PracticeInvoiceSequenceRepository
    extends JpaRepository<PracticeInvoiceSequenceEntity, Long> {

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query(
      "select s from PracticeInvoiceSequenceEntity s where s.tenantId = :tenantId and s.fiscalYear = :fy")
  Optional<PracticeInvoiceSequenceEntity> findForUpdate(
      @Param("tenantId") String tenantId, @Param("fy") String fiscalYear);
}
