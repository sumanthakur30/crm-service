package com.shopmanagement.crmservice.persistence.entity;

import java.time.LocalDate;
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
@Table(name = "practice_task")
@Getter
@Setter
public class PracticeTaskEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "assignment_id", nullable = false)
  private Long assignmentId;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(nullable = false, length = 256)
  private String title;

  /** NEW → IN_PROGRESS → PENDING_REVIEW → COMPLETED (+ ON_HOLD / REWORK / CANCELLED) */
  @Column(nullable = false, length = 32)
  private String status = "NEW";

  @Column(name = "assignee_user_id", length = 128)
  private String assigneeUserId;

  @Column(name = "reviewer_user_id", length = 128)
  private String reviewerUserId;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "checklist_json", columnDefinition = "jsonb")
  private List<Map<String, Object>> checklistJson = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "comments_json", columnDefinition = "jsonb")
  private List<Map<String, Object>> commentsJson = new ArrayList<>();

  @Column(name = "time_minutes", nullable = false)
  private int timeMinutes = 0;

  @Column(name = "sort_order", nullable = false)
  private int sortOrder = 0;

  @Column(length = 1024)
  private String notes;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
