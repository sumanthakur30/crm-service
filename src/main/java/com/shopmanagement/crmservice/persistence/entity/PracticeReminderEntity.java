package com.shopmanagement.crmservice.persistence.entity;

import java.time.Instant;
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
@Table(name = "practice_reminder")
@Getter
@Setter
public class PracticeReminderEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** ASSIGNMENT, TASK, COMPLIANCE_ITEM */
  @Column(name = "target_type", nullable = false, length = 32)
  private String targetType;

  @Column(name = "target_id", nullable = false)
  private Long targetId;

  @Column(name = "account_id")
  private Long accountId;

  @Column(name = "remind_at", nullable = false)
  private Instant remindAt;

  @Column(name = "interval_days", nullable = false)
  private int intervalDays = 0;

  /** IN_APP, NOTIFICATION_STUB */
  @Column(nullable = false, length = 32)
  private String channel = "IN_APP";

  /** PENDING, SENT, DISMISSED, CANCELLED */
  @Column(nullable = false, length = 32)
  private String status = "PENDING";

  @Column(length = 512)
  private String message;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
