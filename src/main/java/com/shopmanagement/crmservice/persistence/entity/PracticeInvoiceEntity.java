package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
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
@Table(name = "practice_invoice")
@Getter
@Setter
public class PracticeInvoiceEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "account_id", nullable = false)
  private Long accountId;

  @Column(name = "invoice_number", nullable = false, length = 64)
  private String invoiceNumber;

  @Column(name = "fiscal_year", nullable = false, length = 16)
  private String fiscalYear;

  /** DRAFT, ISSUED, PARTIAL, PAID, CANCELLED */
  @Column(nullable = false, length = 32)
  private String status = "DRAFT";

  @Column(name = "invoice_date", nullable = false)
  private LocalDate invoiceDate;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "place_of_supply", length = 8)
  private String placeOfSupply;

  @Column(name = "firm_state_code", length = 8)
  private String firmStateCode;

  @Column(name = "client_state_code", length = 8)
  private String clientStateCode;

  @Column(name = "client_gstin", length = 20)
  private String clientGstin;

  @Column(name = "firm_gstin", length = 20)
  private String firmGstin;

  @Column(name = "supply_type", nullable = false, length = 16)
  private String supplyType = "INTRA";

  @Column(nullable = false, length = 8)
  private String currency = "INR";

  @Column(name = "taxable_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal taxableAmount = BigDecimal.ZERO;

  @Column(name = "cgst_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal cgstAmount = BigDecimal.ZERO;

  @Column(name = "sgst_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal sgstAmount = BigDecimal.ZERO;

  @Column(name = "igst_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal igstAmount = BigDecimal.ZERO;

  @Column(name = "total_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal totalAmount = BigDecimal.ZERO;

  @Column(name = "paid_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal paidAmount = BigDecimal.ZERO;

  @Column(name = "credit_note_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal creditNoteAmount = BigDecimal.ZERO;

  @Column(name = "outstanding_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal outstandingAmount = BigDecimal.ZERO;

  @Column(length = 1024)
  private String notes;

  @Column(name = "cancelled_at")
  private Instant cancelledAt;

  @Column(name = "cancel_reason", length = 512)
  private String cancelReason;

  @Column(name = "cancelled_by", length = 128)
  private String cancelledBy;

  @Column(name = "issued_at")
  private Instant issuedAt;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
