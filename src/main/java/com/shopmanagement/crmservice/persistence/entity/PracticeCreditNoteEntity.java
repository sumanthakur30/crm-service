package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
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
@Table(name = "practice_credit_note")
@Getter
@Setter
public class PracticeCreditNoteEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "invoice_id", nullable = false)
  private Long invoiceId;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "credit_note_number", nullable = false, length = 64)
  private String creditNoteNumber;

  @Column(nullable = false, length = 32)
  private String status = "ISSUED";

  @Column(name = "note_date", nullable = false)
  private LocalDate noteDate;

  @Column(nullable = false, precision = 18, scale = 2)
  private BigDecimal amount;

  @Column(length = 512)
  private String reason;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
