package com.shopmanagement.crmservice.practice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Objects;

/**
 * Server-validated GST money math for practice invoices.
 *
 * <p>Choice (Phase 5): CRM effective-dated {@code practice_tax_rate} + this splitter — not a live
 * call to gst-service. Gateway still routes {@code /api/v1/gst/**} for retail/compliance; practice
 * billing needs deterministic, auditable totals without requiring GST registration masters.
 */
public final class PracticeTaxMath {

  public static final RoundingMode MONEY = RoundingMode.HALF_UP;
  public static final int SCALE = 2;
  public static final int RATE_SCALE = 3;

  private PracticeTaxMath() {}

  public static BigDecimal money(BigDecimal v) {
    return (v == null ? BigDecimal.ZERO : v).setScale(SCALE, MONEY);
  }

  public static BigDecimal money(double v) {
    return BigDecimal.valueOf(v).setScale(SCALE, MONEY);
  }

  public static BigDecimal rate(BigDecimal v) {
    return (v == null ? BigDecimal.ZERO : v).setScale(RATE_SCALE, MONEY);
  }

  /** Intra-state when firm and client state codes match (non-blank); else inter-state. */
  public static boolean isInterState(String firmState, String clientState) {
    String a = normalizeState(firmState);
    String b = normalizeState(clientState);
    if (a.isEmpty() || b.isEmpty()) {
      return false; // default intra when incomplete — firm config should set both
    }
    return !a.equals(b);
  }

  public static String normalizeState(String state) {
    if (state == null) {
      return "";
    }
    String s = state.trim().toUpperCase(Locale.ROOT);
    if (s.length() == 1 && Character.isDigit(s.charAt(0))) {
      return "0" + s;
    }
    return s;
  }

  public record LineTax(
      BigDecimal taxable,
      BigDecimal gstRatePercent,
      BigDecimal cgst,
      BigDecimal sgst,
      BigDecimal igst,
      BigDecimal lineTotal,
      String supplyType) {}

  public static LineTax calcLine(
      BigDecimal quantity, BigDecimal unitRate, BigDecimal gstRatePercent, boolean interState) {
    BigDecimal qty = quantity == null ? BigDecimal.ONE : quantity;
    BigDecimal rateAmt = money(unitRate);
    BigDecimal taxable = money(qty.multiply(rateAmt));
    BigDecimal gstRate = rate(gstRatePercent);
    BigDecimal tax =
        money(taxable.multiply(gstRate).divide(BigDecimal.valueOf(100), SCALE + 2, MONEY));
    if (interState) {
      return new LineTax(
          taxable, gstRate, money(BigDecimal.ZERO), money(BigDecimal.ZERO), tax, money(taxable.add(tax)), "INTER");
    }
    BigDecimal half = money(tax.divide(BigDecimal.valueOf(2), SCALE + 2, MONEY));
    BigDecimal other = money(tax.subtract(half));
    return new LineTax(taxable, gstRate, half, other, money(BigDecimal.ZERO), money(taxable.add(tax)), "INTRA");
  }

  public static BigDecimal outstanding(
      BigDecimal total, BigDecimal paid, BigDecimal creditNotes) {
    BigDecimal o =
        money(Objects.requireNonNullElse(total, BigDecimal.ZERO))
            .subtract(money(paid))
            .subtract(money(creditNotes));
    return o.compareTo(BigDecimal.ZERO) < 0 ? money(BigDecimal.ZERO) : o;
  }
}
