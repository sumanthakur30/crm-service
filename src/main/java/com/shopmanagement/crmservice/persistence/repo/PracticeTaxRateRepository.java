package com.shopmanagement.crmservice.persistence.repo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.shopmanagement.crmservice.persistence.entity.PracticeTaxRateEntity;

public interface PracticeTaxRateRepository extends JpaRepository<PracticeTaxRateEntity, Long> {

  List<PracticeTaxRateEntity> findByTenantIdAndDeletedAtIsNullOrderBySacCodeAscEffectiveFromDesc(
      String tenantId);

  Optional<PracticeTaxRateEntity> findByTenantIdAndIdAndDeletedAtIsNull(String tenantId, Long id);

  @Query(
      """
      select r from PracticeTaxRateEntity r
      where r.tenantId = :tenantId and r.deletedAt is null and r.active = true
        and r.sacCode = :sac
        and r.effectiveFrom <= :onDate
        and (r.effectiveTo is null or r.effectiveTo >= :onDate)
      order by r.effectiveFrom desc
      """)
  List<PracticeTaxRateEntity> findEffectiveRates(
      @Param("tenantId") String tenantId,
      @Param("sac") String sac,
      @Param("onDate") LocalDate onDate);
}
