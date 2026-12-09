package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
@Table(name = "practice_employee")
@Getter
@Setter
public class PracticeEmployeeEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** Optional link to auth/CRM user id for assignment matching. */
  @Column(name = "user_id", length = 128)
  private String userId;

  /** Optional firm branch (Phase 7 multi-branch). */
  @Column(name = "branch_id")
  private Long branchId;

  @Column(name = "display_name", nullable = false, length = 256)
  private String displayName;

  @Column(length = 256)
  private String email;

  /** PARTNER / MANAGER / EXECUTIVE / ARTICLE / INTERN / ACCOUNTANT / OTHER */
  @Column(name = "role_code", nullable = false, length = 32)
  private String roleCode = "EXECUTIVE";

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "skills_json", columnDefinition = "jsonb")
  private List<String> skillsJson = new ArrayList<>();

  @Column(name = "cost_rate_per_hour", nullable = false, precision = 18, scale = 2)
  private BigDecimal costRatePerHour = new BigDecimal("500.00");

  @Column(name = "bill_rate_per_hour", precision = 18, scale = 2)
  private BigDecimal billRatePerHour;

  @Column(name = "capacity_hours_week", nullable = false, precision = 8, scale = 2)
  private BigDecimal capacityHoursWeek = new BigDecimal("40.00");

  @Column(nullable = false)
  private boolean active = true;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder = 0;

  @Column(length = 1024)
  private String notes;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
