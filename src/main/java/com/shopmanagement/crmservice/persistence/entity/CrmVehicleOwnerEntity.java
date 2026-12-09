package com.shopmanagement.crmservice.persistence.entity;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "crm_vehicle_owner")
@Getter
@Setter
public class CrmVehicleOwnerEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "vehicle_id", nullable = false)
  private Long vehicleId;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  /** REGISTERED_OWNER, FINANCER, USER */
  @Column(name = "ownership_role", nullable = false, length = 32)
  private String ownershipRole = "REGISTERED_OWNER";

  @Column(name = "is_primary", nullable = false)
  private boolean primary = true;

  @Column(name = "effective_from", nullable = false)
  private LocalDate effectiveFrom = LocalDate.now();

  /** Null = current / open ownership. */
  @Column(name = "effective_to")
  private LocalDate effectiveTo;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
