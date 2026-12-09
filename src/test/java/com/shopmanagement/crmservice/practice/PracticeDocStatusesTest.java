package com.shopmanagement.crmservice.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PracticeDocStatusesTest {

  @Test
  void normalizesDocumentRequestAliases() {
    assertEquals("PARTIALLY_RECEIVED", PracticeDocStatuses.normalizeDocumentRequest("partial"));
    assertEquals("REQUESTED", PracticeDocStatuses.normalizeDocumentRequest(null));
    assertEquals("VERIFIED", PracticeDocStatuses.normalizeDocumentRequest("verified"));
  }

  @Test
  void rejectsUnknownRequestStatus() {
    assertThrows(
        ResponseStatusException.class, () -> PracticeDocStatuses.normalizeDocumentRequest("DONE"));
  }

  @Test
  void normalizesChannelsAndEvents() {
    assertEquals("WHATSAPP_STUB", PracticeDocStatuses.normalizeCommChannel("whatsapp"));
    assertEquals("FOLLOW_UP", PracticeDocStatuses.normalizeCommChannel("follow-up"));
    assertEquals("DOC_REQUESTED", PracticeDocStatuses.normalizeNotificationEvent("docRequested"));
    assertEquals("IN_APP", PracticeDocStatuses.normalizeNotificationChannel("inapp"));
  }
}
