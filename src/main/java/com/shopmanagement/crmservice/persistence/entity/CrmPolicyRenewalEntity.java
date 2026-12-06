package com.shopmanagement.crmservice.persistence.entity;

import java.time.Instant;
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
@Table(name = "crm_policy_renewal")
@Getter
@Setter
public class CrmPolicyRenewalEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "policy_id", nullable = false)
  private Long policyId;

  @Column(name = "due_date", nullable = false)
  private LocalDate dueDate;

  /** UPCOMING, DUE, OVERDUE, RENEWED, LAPSED, CANCELLED */
  @Column(nullable = false, length = 32)
  private String status = "UPCOMING";

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "reminder_offsets_json", nullable = false, columnDefinition = "jsonb")
  private List<Integer> reminderOffsetsJson = new ArrayList<>(List.of(30, 15, 7, 2, 0));

  @Column(name = "assigned_to", length = 128)
  private String assignedTo;

  @Column(name = "renewed_policy_id")
  private Long renewedPolicyId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();

  @Column(name = "completed_at")
  private Instant completedAt;
}
