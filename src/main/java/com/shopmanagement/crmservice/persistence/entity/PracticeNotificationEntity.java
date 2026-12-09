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
@Table(name = "practice_notification")
@Getter
@Setter
public class PracticeNotificationEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "event_type", nullable = false, length = 64)
  private String eventType;

  @Column(nullable = false, length = 256)
  private String title;

  @Column(length = 1024)
  private String body;

  @Column(name = "account_id")
  private Long accountId;

  @Column(name = "target_type", length = 32)
  private String targetType;

  @Column(name = "target_id")
  private Long targetId;

  @Column(name = "recipient_user_id", length = 128)
  private String recipientUserId;

  @Column(nullable = false, length = 16)
  private String status = "UNREAD";

  @Column(nullable = false, length = 32)
  private String channel = "IN_APP";

  @Column(name = "read_at")
  private Instant readAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
