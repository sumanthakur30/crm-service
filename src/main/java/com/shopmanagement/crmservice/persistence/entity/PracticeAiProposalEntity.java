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
@Table(name = "practice_ai_proposal")
@Getter
@Setter
public class PracticeAiProposalEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id")
  private Long accountId;

  @Column(name = "proposal_type", nullable = false, length = 64)
  private String proposalType;

  @Column(nullable = false, length = 512)
  private String title;

  @Column(columnDefinition = "text")
  private String summary;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "draft_payload", columnDefinition = "jsonb")
  private Map<String, Object> draftPayload = new LinkedHashMap<>();

  @Column(nullable = false, length = 32)
  private String status = "PROPOSED";

  @Column(nullable = false, length = 64)
  private String mode = "HEURISTIC_STUB";

  @Column(name = "created_by", length = 128)
  private String createdBy;

  @Column(name = "confirmed_by", length = 128)
  private String confirmedBy;

  @Column(name = "confirmed_at")
  private Instant confirmedAt;

  @Column(name = "rejected_by", length = 128)
  private String rejectedBy;

  @Column(name = "rejected_at")
  private Instant rejectedAt;

  @Column(name = "reject_reason", length = 512)
  private String rejectReason;

  @Column(name = "result_ref", length = 256)
  private String resultRef;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
