package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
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
@Table(name = "crm_commission_entry")
@Getter
@Setter
public class CrmCommissionEntryEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "policy_id", nullable = false)
  private Long policyId;

  @Column(name = "agent_user_id", length = 64)
  private String agentUserId;

  @Column(name = "rule_id")
  private Long ruleId;

  @Column(name = "base_premium", nullable = false, precision = 18, scale = 2)
  private BigDecimal basePremium = BigDecimal.ZERO;

  @Column(name = "agent_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal agentAmount = BigDecimal.ZERO;

  @Column(name = "admin_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal adminAmount = BigDecimal.ZERO;

  @Column(nullable = false, length = 8)
  private String currency = "INR";

  /** PENDING, PAID, CANCELLED */
  @Column(nullable = false, length = 16)
  private String status = "PENDING";

  @Column(name = "paid_at")
  private Instant paidAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
