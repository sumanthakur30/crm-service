package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Document request / notification / communication vocabularies for Phase 4. */
public final class PracticeDocStatuses {

  public static final Set<String> DOCUMENT_REQUEST =
      Set.of("REQUESTED", "PARTIALLY_RECEIVED", "RECEIVED", "VERIFIED", "REJECTED");

  public static final Set<String> DOCUMENT =
      Set.of("ACTIVE", "ARCHIVED");

  public static final Set<String> COMM_CHANNEL =
      Set.of("CALL", "MEETING", "NOTE", "FOLLOW_UP", "EMAIL_STUB", "WHATSAPP_STUB");

  public static final Set<String> COMM_DIRECTION =
      Set.of("INBOUND", "OUTBOUND", "INTERNAL");

  public static final Set<String> NOTIFICATION_EVENT =
      Set.of(
          "TASK_ASSIGNED",
          "COMPLIANCE_DUE",
          "DOC_REQUESTED",
          "DOC_RECEIVED",
          "DOC_VERIFIED",
          "COMM_FOLLOW_UP",
          "GENERIC");

  public static final Set<String> NOTIFICATION_STATUS =
      Set.of("UNREAD", "READ", "DISMISSED");

  public static final Set<String> NOTIFICATION_CHANNEL =
      Set.of("IN_APP", "EMAIL_STUB", "WHATSAPP_STUB");

  private PracticeDocStatuses() {}

  public static String normalizeDocumentRequest(String raw) {
    return normalize(raw, DOCUMENT_REQUEST, "document request status", "REQUESTED");
  }

  public static String normalizeDocument(String raw) {
    return normalize(raw, DOCUMENT, "document status", "ACTIVE");
  }

  public static String normalizeCommChannel(String raw) {
    return normalize(raw, COMM_CHANNEL, "communication channel", "NOTE");
  }

  public static String normalizeCommDirection(String raw) {
    return normalize(raw, COMM_DIRECTION, "communication direction", "INTERNAL");
  }

  public static String normalizeNotificationEvent(String raw) {
    return normalize(raw, NOTIFICATION_EVENT, "notification event type", "GENERIC");
  }

  public static String normalizeNotificationStatus(String raw) {
    return normalize(raw, NOTIFICATION_STATUS, "notification status", "UNREAD");
  }

  public static String normalizeNotificationChannel(String raw) {
    return normalize(raw, NOTIFICATION_CHANNEL, "notification channel", "IN_APP");
  }

  private static String normalize(String raw, Set<String> allowed, String label, String defaultValue) {
    if (raw == null || raw.isBlank()) {
      return defaultValue;
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    if ("PARTIALLYRECEIVED".equals(v) || "PARTIAL".equals(v)) {
      v = "PARTIALLY_RECEIVED";
    }
    if ("FOLLOWUP".equals(v)) {
      v = "FOLLOW_UP";
    }
    if ("EMAIL".equals(v)) {
      v = "EMAIL_STUB";
    }
    if ("WHATSAPP".equals(v) || "WA".equals(v)) {
      v = "WHATSAPP_STUB";
    }
    if ("TASKASSIGNED".equals(v)) {
      v = "TASK_ASSIGNED";
    }
    if ("COMPLIANCEDUE".equals(v)) {
      v = "COMPLIANCE_DUE";
    }
    if ("DOCREQUESTED".equals(v)) {
      v = "DOC_REQUESTED";
    }
    if ("DOCRECEIVED".equals(v)) {
      v = "DOC_RECEIVED";
    }
    if ("DOCVERIFIED".equals(v)) {
      v = "DOC_VERIFIED";
    }
    if ("COMMFOLLOWUP".equals(v)) {
      v = "COMM_FOLLOW_UP";
    }
    if ("INAPP".equals(v)) {
      v = "IN_APP";
    }
    if (!allowed.contains(v)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, label + " must be one of " + allowed);
    }
    return v;
  }
}
