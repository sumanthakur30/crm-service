package com.shopmanagement.crmservice.persistence.entity;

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
@Table(name = "practice_assignment")
@Getter
@Setter
public class PracticeAssignmentEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "subscription_id")
  private Long subscriptionId;

  @Column(name = "service_item_id")
  private Long serviceItemId;

  @Column(name = "compliance_item_id")
  private Long complianceItemId;

  @Column(name = "period_key", nullable = false, length = 32)
  private String periodKey;

  @Column(nullable = false, length = 256)
  private String title;

  /** OPEN, IN_PROGRESS, PENDING_REVIEW, COMPLETED, ON_HOLD, CANCELLED */
  @Column(nullable = false, length = 32)
  private String status = "OPEN";

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "statutory_due_date")
  private LocalDate statutoryDueDate;

  @Column(name = "assignee_user_id", length = 128)
  private String assigneeUserId;

  @Column(name = "reviewer_user_id", length = 128)
  private String reviewerUserId;

  /** PENDING … FILED … — filing requires confirmation fields */
  @Column(name = "compliance_status", length = 32)
  private String complianceStatus;

  @Column(name = "filed_confirmed", nullable = false)
  private boolean filedConfirmed = false;

  @Column(name = "filed_at")
  private Instant filedAt;

  @Column(name = "filed_by", length = 128)
  private String filedBy;

  @Column(name = "acknowledgment_ref", length = 128)
  private String acknowledgmentRef;

  @Column(name = "filing_notes", length = 1024)
  private String filingNotes;

  @Column(length = 1024)
  private String notes;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
