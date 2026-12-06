package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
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
@Table(name = "crm_policy")
@Getter
@Setter
public class CrmPolicyEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "contact_id")
  private Long contactId;

  @Column(name = "lead_id")
  private Long leadId;

  @Column(name = "opportunity_id")
  private Long opportunityId;

  @Column(name = "policy_number", length = 64)
  private String policyNumber;

  @Column(name = "insurer_code", length = 64)
  private String insurerCode;

  @Column(name = "product_type", length = 64)
  private String productType;

  /** DRAFT, ACTIVE, LAPSED, CANCELLED, EXPIRED, RENEWED */
  @Column(nullable = false, length = 32)
  private String status = "DRAFT";

  @Column(name = "premium_amount", precision = 18, scale = 2)
  private BigDecimal premiumAmount;

  @Column(name = "sum_insured", precision = 18, scale = 2)
  private BigDecimal sumInsured;

  @Column(nullable = false, length = 8)
  private String currency = "INR";

  /** MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY */
  @Column(name = "premium_frequency", nullable = false, length = 32)
  private String premiumFrequency = "YEARLY";

  @Column(name = "start_date")
  private LocalDate startDate;

  @Column(name = "end_date")
  private LocalDate endDate;

  @Column(name = "next_renewal_date")
  private LocalDate nextRenewalDate;

  @Column(name = "owner_user_id", length = 64)
  private String ownerUserId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "external_refs", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> externalRefs = new LinkedHashMap<>();
}
