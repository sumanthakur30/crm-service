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
@Table(name = "practice_compliance_item_history")
@Getter
@Setter
public class PracticeComplianceItemHistoryEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tenant_id", nullable = false, length = 64)
  private String tenantId;

  @Column(name = "compliance_item_id", nullable = false)
  private Long complianceItemId;

  @Column(name = "changed_at", nullable = false)
  private Instant changedAt = Instant.now();

  @Column(name = "changed_by", length = 128)
  private String changedBy;

  @Column(name = "change_summary", nullable = false, length = 512)
  private String changeSummary;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "snapshot_json", nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> snapshotJson = new LinkedHashMap<>();

  @Column(name = "source_ref", length = 256)
  private String sourceRef;
}
