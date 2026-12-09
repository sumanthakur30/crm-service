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
@Table(name = "practice_client_subscription")
@Getter
@Setter
public class PracticeClientSubscriptionEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "service_item_id")
  private Long serviceItemId;

  @Column(name = "category_id")
  private Long categoryId;

  @Column(name = "service_name", nullable = false, length = 256)
  private String serviceName;

  @Column(name = "fee_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal feeAmount = BigDecimal.ZERO;

  /** ONE_TIME, MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY */
  @Column(name = "fee_frequency", nullable = false, length = 32)
  private String feeFrequency = "YEARLY";

  @Column(nullable = false)
  private boolean retainership = false;

  @Column(name = "billing_day")
  private Integer billingDay;

  @Column(name = "start_date")
  private LocalDate startDate;

  @Column(name = "end_date")
  private LocalDate endDate;

  /** ACTIVE, PAUSED, ENDED */
  @Column(nullable = false, length = 32)
  private String status = "ACTIVE";

  @Column(length = 1024)
  private String notes;

  @Column(name = "proposal_id")
  private Long proposalId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
