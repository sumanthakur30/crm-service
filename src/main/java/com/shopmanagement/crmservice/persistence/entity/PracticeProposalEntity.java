package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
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
@Table(name = "practice_proposal")
@Getter
@Setter
public class PracticeProposalEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id")
  private Long accountId;

  @Column(name = "lead_id")
  private Long leadId;

  @Column(name = "opportunity_id")
  private Long opportunityId;

  @Column(name = "proposal_number", nullable = false, length = 64)
  private String proposalNumber;

  @Column(nullable = false, length = 256)
  private String title;

  /** DRAFT, SENT, ACCEPTED, REJECTED, SUPERSEDED */
  @Column(nullable = false, length = 32)
  private String status = "DRAFT";

  @Column(name = "version_no", nullable = false)
  private int versionNo = 1;

  @Column(name = "supersedes_id")
  private Long supersedesId;

  @Column(name = "fee_total", nullable = false, precision = 18, scale = 2)
  private BigDecimal feeTotal = BigDecimal.ZERO;

  @Column(nullable = false, length = 8)
  private String currency = "INR";

  @Column(name = "valid_until")
  private LocalDate validUntil;

  @Column(name = "engagement_letter", columnDefinition = "text")
  private String engagementLetter;

  @Column(columnDefinition = "text")
  private String terms;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "lines_json", columnDefinition = "jsonb")
  private List<Map<String, Object>> linesJson = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();

  @Column(name = "sent_at")
  private Instant sentAt;

  @Column(name = "accepted_at")
  private Instant acceptedAt;
}
