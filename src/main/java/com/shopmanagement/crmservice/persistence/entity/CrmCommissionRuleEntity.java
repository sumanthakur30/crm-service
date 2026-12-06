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
@Table(name = "crm_commission_rule")
@Getter
@Setter
public class CrmCommissionRuleEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "product_type", length = 64)
  private String productType;

  @Column(name = "insurer_code", length = 64)
  private String insurerCode;

  @Column(name = "agent_pct", nullable = false, precision = 8, scale = 4)
  private BigDecimal agentPct = BigDecimal.ZERO;

  @Column(name = "admin_pct", nullable = false, precision = 8, scale = 4)
  private BigDecimal adminPct = BigDecimal.ZERO;

  /** Lower number wins when multiple rules match. */
  @Column(nullable = false)
  private int priority = 100;

  @Column(nullable = false)
  private boolean active = true;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
