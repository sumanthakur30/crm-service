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
@Table(name = "practice_compliance_item")
@Getter
@Setter
public class PracticeComplianceItemEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 64)
  private String code;

  @Column(nullable = false, length = 256)
  private String name;

  @Column(length = 64)
  private String category;

  @Column(length = 1024)
  private String description;

  /** ONE_TIME, MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY */
  @Column(nullable = false, length = 32)
  private String frequency = "MONTHLY";

  @Column(name = "due_day_of_month")
  private Integer dueDayOfMonth;

  @Column(name = "due_month_of_year")
  private Integer dueMonthOfYear;

  @Column(name = "lead_days", nullable = false)
  private int leadDays = 7;

  @Column(name = "effective_from", nullable = false)
  private LocalDate effectiveFrom = LocalDate.now();

  @Column(name = "effective_to")
  private LocalDate effectiveTo;

  @Column(name = "source_ref", length = 256)
  private String sourceRef;

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder = 0;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
