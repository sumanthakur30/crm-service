package com.shopmanagement.crmservice.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PracticeTaxMathTest {

  @Test
  void intraStateSplitsCgstSgst() {
    PracticeTaxMath.LineTax line =
        PracticeTaxMath.calcLine(
            BigDecimal.ONE, new BigDecimal("1000.00"), new BigDecimal("18.000"), false);
    assertEquals(new BigDecimal("1000.00"), line.taxable());
    assertEquals(new BigDecimal("90.00"), line.cgst());
    assertEquals(new BigDecimal("90.00"), line.sgst());
    assertEquals(new BigDecimal("0.00"), line.igst());
    assertEquals(new BigDecimal("1180.00"), line.lineTotal());
    assertEquals("INTRA", line.supplyType());
  }

  @Test
  void interStateUsesIgst() {
    PracticeTaxMath.LineTax line =
        PracticeTaxMath.calcLine(
            new BigDecimal("2"), new BigDecimal("500.00"), new BigDecimal("18.000"), true);
    assertEquals(new BigDecimal("1000.00"), line.taxable());
    assertEquals(new BigDecimal("0.00"), line.cgst());
    assertEquals(new BigDecimal("0.00"), line.sgst());
    assertEquals(new BigDecimal("180.00"), line.igst());
    assertEquals(new BigDecimal("1180.00"), line.lineTotal());
    assertEquals("INTER", line.supplyType());
  }

  @Test
  void ignoresClientSuppliedTotalsViaServerCalc() {
    // Client could send wrong totals; calcLine never accepts them — only qty/rate/rate%.
    PracticeTaxMath.LineTax line =
        PracticeTaxMath.calcLine(
            BigDecimal.TEN, new BigDecimal("100.00"), new BigDecimal("18.000"), false);
    assertEquals(new BigDecimal("1000.00"), line.taxable());
    assertEquals(new BigDecimal("1180.00"), line.lineTotal());
  }

  @Test
  void outstandingNeverNegative() {
    assertEquals(
        new BigDecimal("0.00"),
        PracticeTaxMath.outstanding(
            new BigDecimal("100"), new BigDecimal("80"), new BigDecimal("30")));
  }

  @Test
  void stateCompare() {
    assertFalse(PracticeTaxMath.isInterState("27", "27"));
    assertTrue(PracticeTaxMath.isInterState("27", "29"));
    assertFalse(PracticeTaxMath.isInterState("", "29")); // incomplete defaults intra
  }

  @Test
  void fiscalYearLabelApril() {
    assertEquals(
        "2026-27",
        PracticeInvoiceServiceFiscal.fy(
            java.time.LocalDate.of(2026, 12, 9), 4));
    assertEquals(
        "2025-26",
        PracticeInvoiceServiceFiscal.fy(
            java.time.LocalDate.of(2026, 3, 31), 4));
  }

  /** Tiny harness so fiscalYear stays package-testable without Spring. */
  static final class PracticeInvoiceServiceFiscal {
    static String fy(java.time.LocalDate d, int start) {
      return com.shopmanagement.crmservice.service.PracticeInvoiceService.fiscalYear(d, start);
    }
  }
}
