package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Assignment / task / compliance status vocabularies for Phase 3 operations. */
public final class PracticeWorkflowStatuses {

  public static final Set<String> ASSIGNMENT =
      Set.of("OPEN", "IN_PROGRESS", "PENDING_REVIEW", "COMPLETED", "ON_HOLD", "CANCELLED");

  public static final Set<String> TASK =
      Set.of("NEW", "IN_PROGRESS", "PENDING_REVIEW", "COMPLETED", "ON_HOLD", "REWORK", "CANCELLED");

  public static final Set<String> COMPLIANCE =
      Set.of(
          "PENDING",
          "IN_PROGRESS",
          "READY_TO_FILE",
          "FILED",
          "OVERDUE",
          "WAIVED",
          "NOT_APPLICABLE");

  public static final Set<String> REMINDER =
      Set.of("PENDING", "SENT", "DISMISSED", "CANCELLED");

  private PracticeWorkflowStatuses() {}

  public static String normalizeAssignment(String raw) {
    return normalize(raw, ASSIGNMENT, "assignment status", "OPEN");
  }

  public static String normalizeTask(String raw) {
    return normalize(raw, TASK, "task status", "NEW");
  }

  public static String normalizeCompliance(String raw) {
    return normalize(raw, COMPLIANCE, "compliance status", "PENDING");
  }

  public static String normalizeReminder(String raw) {
    return normalize(raw, REMINDER, "reminder status", "PENDING");
  }

  private static String normalize(String raw, Set<String> allowed, String label, String defaultValue) {
    if (raw == null || raw.isBlank()) {
      return defaultValue;
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    if ("ONHOLD".equals(v)) {
      v = "ON_HOLD";
    }
    if ("PENDINGREVIEW".equals(v) || "REVIEW".equals(v)) {
      v = "PENDING_REVIEW";
    }
    if ("INPROGRESS".equals(v)) {
      v = "IN_PROGRESS";
    }
    if ("READYTOFILE".equals(v)) {
      v = "READY_TO_FILE";
    }
    if ("NOTAPPLICABLE".equals(v) || "NA".equals(v)) {
      v = "NOT_APPLICABLE";
    }
    if (!allowed.contains(v)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, label + " must be one of " + allowed);
    }
    return v;
  }
}
