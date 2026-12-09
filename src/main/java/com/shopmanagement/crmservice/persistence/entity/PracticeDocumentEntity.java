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
@Table(name = "practice_document")
@Getter
@Setter
public class PracticeDocumentEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "folder_id")
  private Long folderId;

  @Column(name = "category_id")
  private Long categoryId;

  @Column(nullable = false, length = 256)
  private String title;

  @Column(name = "file_name", nullable = false, length = 256)
  private String fileName;

  @Column(name = "content_type", length = 128)
  private String contentType;

  @Column(name = "size_bytes")
  private Long sizeBytes;

  @Column(name = "current_version", nullable = false)
  private int currentVersion = 1;

  @Column(nullable = false, length = 32)
  private String status = "ACTIVE";

  /** Internal vault key only — never a public URL. */
  @Column(name = "storage_key", nullable = false, length = 512)
  private String storageKey;

  @Column(name = "crm_attachment_id")
  private Long crmAttachmentId;

  @Column(name = "task_id")
  private Long taskId;

  @Column(name = "assignment_id")
  private Long assignmentId;

  @Column(name = "compliance_item_id")
  private Long complianceItemId;

  @Column(name = "document_request_id")
  private Long documentRequestId;

  @Column(length = 1024)
  private String notes;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
