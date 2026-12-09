package com.shopmanagement.crmservice.persistence.entity;

import java.math.BigDecimal;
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
@Table(name = "practice_invoice_line")
@Getter
@Setter
public class PracticeInvoiceLineEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "invoice_id", nullable = false)
  private Long invoiceId;

  @Column(name = "line_no", nullable = false)
  private int lineNo;

  @Column(name = "line_type", nullable = false, length = 32)
  private String lineType = "OTHER";

  @Column(nullable = false, length = 512)
  private String description;

  @Column(name = "sac_code", length = 16)
  private String sacCode;

  @Column(nullable = false, precision = 18, scale = 4)
  private BigDecimal quantity = BigDecimal.ONE;

  @Column(name = "unit_rate", nullable = false, precision = 18, scale = 2)
  private BigDecimal unitRate = BigDecimal.ZERO;

  @Column(name = "taxable_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal taxableAmount = BigDecimal.ZERO;

  @Column(name = "gst_rate_percent", nullable = false, precision = 8, scale = 3)
  private BigDecimal gstRatePercent = BigDecimal.ZERO;

  @Column(name = "cgst_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal cgstAmount = BigDecimal.ZERO;

  @Column(name = "sgst_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal sgstAmount = BigDecimal.ZERO;

  @Column(name = "igst_amount", nullable = false, precision = 18, scale = 2)
  private BigDecimal igstAmount = BigDecimal.ZERO;

  @Column(name = "line_total", nullable = false, precision = 18, scale = 2)
  private BigDecimal lineTotal = BigDecimal.ZERO;

  @Column(name = "subscription_id")
  private Long subscriptionId;

  @Column(name = "assignment_id")
  private Long assignmentId;

  @Column(precision = 18, scale = 4)
  private BigDecimal hours;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
