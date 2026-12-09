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
@Table(name = "practice_communication_log")
@Getter
@Setter
public class PracticeCommunicationLogEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(nullable = false, length = 32)
  private String channel;

  @Column(nullable = false, length = 16)
  private String direction = "INTERNAL";

  @Column(length = 256)
  private String subject;

  @Column(length = 4000)
  private String body;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt = Instant.now();

  @Column(name = "created_by", length = 128)
  private String createdBy;

  @Column(name = "follow_up_at")
  private Instant followUpAt;

  @Column(name = "follow_up_done", nullable = false)
  private boolean followUpDone = false;

  @Column(name = "related_task_id")
  private Long relatedTaskId;

  @Column(name = "related_document_request_id")
  private Long relatedDocumentRequestId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
