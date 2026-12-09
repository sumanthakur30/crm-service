package com.shopmanagement.crmservice.persistence.entity;

import java.time.Instant;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "practice_document_version")
@Getter
@Setter
public class PracticeDocumentVersionEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tenant_id", nullable = false, length = 64)
  private String tenantId;

  @Column(name = "document_id", nullable = false)
  private Long documentId;

  @Column(name = "version_no", nullable = false)
  private int versionNo;

  @Column(name = "file_name", nullable = false, length = 256)
  private String fileName;

  @Column(name = "content_type", length = 128)
  private String contentType;

  @Column(name = "size_bytes")
  private Long sizeBytes;

  @Column(name = "storage_key", nullable = false, length = 512)
  private String storageKey;

  /** BYTEA in Flyway V48 — avoid @Lob (maps to OID on PostgreSQL). */
  @Basic(fetch = FetchType.LAZY)
  @JdbcTypeCode(SqlTypes.BINARY)
  @Column(name = "content", columnDefinition = "BYTEA")
  private byte[] content;

  @Column(name = "uploaded_by", length = 128)
  private String uploadedBy;

  @Column(name = "change_note", length = 512)
  private String changeNote;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.now();
}
