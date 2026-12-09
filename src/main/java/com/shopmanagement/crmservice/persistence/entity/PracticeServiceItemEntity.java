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
@Table(name = "practice_service_item")
@Getter
@Setter
public class PracticeServiceItemEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "category_id", nullable = false)
  private Long categoryId;

  @Column(nullable = false, length = 64)
  private String code;

  @Column(nullable = false, length = 256)
  private String name;

  @Column(length = 1024)
  private String description;

  @Column(name = "default_fee", precision = 18, scale = 2)
  private BigDecimal defaultFee;

  /** ONE_TIME, MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY */
  @Column(name = "fee_frequency", nullable = false, length = 32)
  private String feeFrequency = "YEARLY";

  @Column(name = "sac_code", length = 16)
  private String sacCode;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder = 0;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
