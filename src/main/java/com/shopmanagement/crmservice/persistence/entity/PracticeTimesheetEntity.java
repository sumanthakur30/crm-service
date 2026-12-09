package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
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
@Table(name = "practice_timesheet")
@Getter
@Setter
public class PracticeTimesheetEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "employee_id", nullable = false)
  private Long employeeId;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "assignment_id")
  private Long assignmentId;

  @Column(name = "task_id")
  private Long taskId;

  @Column(name = "work_date", nullable = false)
  private LocalDate workDate;

  @Column(nullable = false, precision = 8, scale = 2)
  private BigDecimal hours;

  @Column(nullable = false)
  private boolean billable = true;

  @Column(length = 1024)
  private String description;

  /** DRAFT → SUBMITTED → APPROVED (+ REJECTED) */
  @Column(nullable = false, length = 32)
  private String status = "DRAFT";

  @Column(name = "approved_by", length = 128)
  private String approvedBy;

  @Column(name = "approved_at")
  private Instant approvedAt;

  @Column(name = "reject_reason", length = 512)
  private String rejectReason;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
