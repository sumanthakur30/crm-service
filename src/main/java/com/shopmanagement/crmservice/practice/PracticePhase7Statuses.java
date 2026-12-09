package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

public final class PracticePhase7Statuses {

  public static final String MODE_HEURISTIC_STUB = "HEURISTIC_STUB";

  public static final Set<String> AI_TYPES =
      Set.of(
          "SEARCH_HITS",
          "CLIENT_SUMMARY",
          "DRAFT_NOTE",
          "DRAFT_TASK",
          "DRAFT_EMAIL",
          "FILING_SUGGESTION",
          "PAYMENT_SUGGESTION",
          "OTHER");

  /** Types that confirm may apply safely (never filing / payment mutation). */
  public static final Set<String> AI_CONFIRMABLE_APPLY =
      Set.of("DRAFT_NOTE", "DRAFT_TASK", "DRAFT_EMAIL", "CLIENT_SUMMARY", "SEARCH_HITS", "OTHER");

  /** Suggestions only — confirm marks approved but does not mutate returns/payments. */
  public static final Set<String> AI_CONFIRM_MARKER_ONLY =
      Set.of("FILING_SUGGESTION", "PAYMENT_SUGGESTION");

  public static final Set<String> AI_STATUSES =
      Set.of("PROPOSED", "CONFIRMED", "REJECTED", "EXPIRED");

  public static final Set<String> INTEGRATION_CODES =
      Set.of("WHATSAPP", "EMAIL", "PAYMENT_GATEWAY", "GST_MCA");

  private PracticePhase7Statuses() {}

  public static String requireAiType(String raw) {
    String v = upper(raw);
    if (v == null || !AI_TYPES.contains(v)) {
      throw new IllegalArgumentException("Invalid proposalType: " + raw);
    }
    return v;
  }

  public static String requireIntegrationCode(String raw) {
    String v = upper(raw);
    if (v == null || !INTEGRATION_CODES.contains(v)) {
      throw new IllegalArgumentException("Invalid integrationCode: " + raw);
    }
    return v;
  }

  public static boolean isMarkerOnly(String type) {
    return AI_CONFIRM_MARKER_ONLY.contains(upper(type));
  }

  private static String upper(String raw) {
    return raw == null || raw.isBlank() ? null : raw.trim().toUpperCase(Locale.ROOT);
  }
}
