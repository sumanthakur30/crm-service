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
@Table(name = "practice_document_request")
@Getter
@Setter
public class PracticeDocumentRequestEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(nullable = false, length = 256)
  private String title;

  @Column(length = 1024)
  private String description;

  @Column(name = "category_id")
  private Long categoryId;

  @Column(name = "fiscal_year", length = 16)
  private String fiscalYear;

  @Column(nullable = false, length = 32)
  private String status = "REQUESTED";

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "requested_by", length = 128)
  private String requestedBy;

  @Column(name = "verified_by", length = 128)
  private String verifiedBy;

  @Column(name = "verified_at")
  private Instant verifiedAt;

  @Column(name = "rejection_reason", length = 1024)
  private String rejectionReason;

  @Column(name = "task_id")
  private Long taskId;

  @Column(name = "assignment_id")
  private Long assignmentId;

  @Column(name = "compliance_item_id")
  private Long complianceItemId;

  @Column(name = "received_count", nullable = false)
  private int receivedCount = 0;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
