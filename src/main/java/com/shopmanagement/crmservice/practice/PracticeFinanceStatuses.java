package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

/** Invoice / payment / note status helpers for Phase 5 practice finance. */
public final class PracticeFinanceStatuses {

  public static final Set<String> INVOICE =
      Set.of("DRAFT", "ISSUED", "PARTIAL", "PAID", "CANCELLED");
  public static final Set<String> OPEN_RECEIVABLE = Set.of("ISSUED", "PARTIAL");
  public static final Set<String> LINE_TYPES =
      Set.of("RETAINERSHIP", "ASSIGNMENT", "HOURLY", "OTHER");
  public static final Set<String> PAYMENT_METHODS =
      Set.of("CASH", "NEFT", "UPI", "CHEQUE", "CARD", "OTHER");

  private PracticeFinanceStatuses() {}

  public static String normalizeInvoice(String raw) {
    String s = raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT);
    if (!INVOICE.contains(s)) {
      throw new IllegalArgumentException("Invalid invoice status: " + raw);
    }
    return s;
  }

  public static String normalizeLineType(String raw) {
    String s = raw == null || raw.isBlank() ? "OTHER" : raw.trim().toUpperCase(Locale.ROOT);
    if (!LINE_TYPES.contains(s)) {
      throw new IllegalArgumentException("Invalid line type: " + raw);
    }
    return s;
  }

  public static String normalizePaymentMethod(String raw) {
    String s = raw == null || raw.isBlank() ? "NEFT" : raw.trim().toUpperCase(Locale.ROOT);
    if (!PAYMENT_METHODS.contains(s)) {
      throw new IllegalArgumentException("Invalid payment method: " + raw);
    }
    return s;
  }

  public static boolean isOpenReceivable(String status) {
    return status != null && OPEN_RECEIVABLE.contains(status);
  }
}
