package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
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
@Table(name = "crm_policy_vehicle")
@Getter
@Setter
public class CrmPolicyVehicleEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "policy_id", nullable = false)
  private Long policyId;

  @Column(name = "vehicle_id", nullable = false)
  private Long vehicleId;

  /** Fleet schedule line number (1 for individual policies). */
  @Column(name = "schedule_no", nullable = false)
  private Integer scheduleNo = 1;

  /** COMPREHENSIVE, THIRD_PARTY, OWN_DAMAGE */
  @Column(name = "cover_type", length = 32)
  private String coverType;

  @Column(name = "idv_amount", precision = 18, scale = 2)
  private BigDecimal idvAmount;

  @Column(name = "premium_amount", precision = 18, scale = 2)
  private BigDecimal premiumAmount;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
