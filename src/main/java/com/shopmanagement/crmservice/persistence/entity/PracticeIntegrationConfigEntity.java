package com.shopmanagement.crmservice.persistence.entity;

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
@Table(name = "practice_integration_config")
@Getter
@Setter
public class PracticeIntegrationConfigEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "integration_code", nullable = false, length = 64)
  private String integrationCode;

  @Column(name = "display_name", nullable = false, length = 256)
  private String displayName;

  @Column(nullable = false)
  private boolean enabled = false;

  @Column(nullable = false)
  private boolean configured = false;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "config_json", columnDefinition = "jsonb")
  private Map<String, Object> configJson = new LinkedHashMap<>();

  /** Opaque server-side secret reference — never returned to frontend. */
  @Column(name = "secret_ref", length = 256)
  private String secretRef;

  @Column(length = 1024)
  private String notes;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
