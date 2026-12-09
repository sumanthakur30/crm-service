package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

/** Phase 6 employee / timesheet status helpers. */
public final class PracticeMisStatuses {

  public static final Set<String> EMPLOYEE_ROLES =
      Set.of("PARTNER", "MANAGER", "EXECUTIVE", "ARTICLE", "INTERN", "ACCOUNTANT", "OTHER");

  public static final Set<String> TIMESHEET_STATUSES =
      Set.of("DRAFT", "SUBMITTED", "APPROVED", "REJECTED");

  /** Hours that count toward cost / profitability. */
  public static final Set<String> COST_COUNTED = Set.of("APPROVED");

  /** Hours that count toward open workload capacity (submitted waiting approval too). */
  public static final Set<String> CAPACITY_COUNTED = Set.of("SUBMITTED", "APPROVED");

  private PracticeMisStatuses() {}

  public static String requireRole(String raw) {
    if (raw == null || raw.isBlank()) {
      return "EXECUTIVE";
    }
    String code = raw.trim().toUpperCase(Locale.ROOT);
    if (!EMPLOYEE_ROLES.contains(code)) {
      throw new IllegalArgumentException("Invalid roleCode: " + raw);
    }
    return code;
  }

  public static String requireTimesheetStatus(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("status required");
    }
    String code = raw.trim().toUpperCase(Locale.ROOT);
    if (!TIMESHEET_STATUSES.contains(code)) {
      throw new IllegalArgumentException("Invalid timesheet status: " + raw);
    }
    return code;
  }
}
