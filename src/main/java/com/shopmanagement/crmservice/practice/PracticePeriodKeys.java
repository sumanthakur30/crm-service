package com.shopmanagement.crmservice.practice;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Locale;

/** Idempotent period keys for recurring assignments (YYYY-MM, YYYY-Qn, FY…). */
public final class PracticePeriodKeys {

  private PracticePeriodKeys() {}

  public static String forFrequency(String frequency, LocalDate anchor) {
    LocalDate d = anchor == null ? LocalDate.now() : anchor;
    String freq =
        frequency == null || frequency.isBlank()
            ? "MONTHLY"
            : frequency.trim().toUpperCase(Locale.ROOT);
    return switch (freq) {
      case "ONE_TIME" -> "ONCE-" + d;
      case "QUARTERLY" -> {
        int q = ((d.getMonthValue() - 1) / 3) + 1;
        yield d.getYear() + "-Q" + q;
      }
      case "HALF_YEARLY" -> {
        int h = d.getMonthValue() <= 6 ? 1 : 2;
        yield d.getYear() + "-H" + h;
      }
      case "YEARLY" -> {
        // India FY Apr–Mar
        int fyStart = d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1;
        yield "FY" + fyStart + "-" + String.format("%02d", (fyStart + 1) % 100);
      }
      default -> YearMonth.from(d).toString();
    };
  }

  public static LocalDate dueDateFor(
      String frequency, Integer dueDayOfMonth, Integer dueMonthOfYear, LocalDate anchor) {
    LocalDate d = anchor == null ? LocalDate.now() : anchor;
    String freq =
        frequency == null || frequency.isBlank()
            ? "MONTHLY"
            : frequency.trim().toUpperCase(Locale.ROOT);
    int day = dueDayOfMonth == null || dueDayOfMonth < 1 ? 11 : Math.min(dueDayOfMonth, 28);
    return switch (freq) {
      case "YEARLY" -> {
        int month = dueMonthOfYear == null ? 9 : Math.min(Math.max(dueMonthOfYear, 1), 12);
        int year = d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1;
        // statutory often in next calendar year within FY
        if (month < 4) {
          year = year + 1;
        }
        yield LocalDate.of(year, month, Math.min(day, LocalDate.of(year, month, 1).lengthOfMonth()));
      }
      case "QUARTERLY" -> {
        int qEndMonth = (((d.getMonthValue() - 1) / 3) + 1) * 3;
        int year = d.getYear();
        // due typically in month after quarter end — keep same quarter month end+offset simple
        yield LocalDate.of(year, qEndMonth, Math.min(day, LocalDate.of(year, qEndMonth, 1).lengthOfMonth()));
      }
      case "HALF_YEARLY" -> {
        int month = d.getMonthValue() <= 6 ? 6 : 12;
        yield LocalDate.of(d.getYear(), month, Math.min(day, LocalDate.of(d.getYear(), month, 1).lengthOfMonth()));
      }
      case "ONE_TIME" -> d.withDayOfMonth(Math.min(day, d.lengthOfMonth()));
      default -> {
        YearMonth ym = YearMonth.from(d);
        yield ym.atDay(Math.min(day, ym.lengthOfMonth()));
      }
    };
  }
}
