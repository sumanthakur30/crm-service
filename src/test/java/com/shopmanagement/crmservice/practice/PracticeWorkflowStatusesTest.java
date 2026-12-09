package com.shopmanagement.crmservice.practice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PracticeWorkflowStatusesTest {

  @Test
  void normalizesTaskStatuses() {
    assertEquals("NEW", PracticeWorkflowStatuses.normalizeTask(null));
    assertEquals("IN_PROGRESS", PracticeWorkflowStatuses.normalizeTask("in-progress"));
    assertEquals("ON_HOLD", PracticeWorkflowStatuses.normalizeTask("onhold"));
    assertEquals("REWORK", PracticeWorkflowStatuses.normalizeTask("Rework"));
  }

  @Test
  void rejectsUnknownComplianceStatus() {
    assertThrows(
        ResponseStatusException.class, () -> PracticeWorkflowStatuses.normalizeCompliance("DONE"));
  }

  @Test
  void periodKeysMonthlyQuarterlyFy() {
    assertEquals("2026-12", PracticePeriodKeys.forFrequency("MONTHLY", java.time.LocalDate.of(2026, 12, 9)));
    assertEquals("2026-Q4", PracticePeriodKeys.forFrequency("QUARTERLY", java.time.LocalDate.of(2026, 12, 9)));
    assertEquals("FY2026-27", PracticePeriodKeys.forFrequency("YEARLY", java.time.LocalDate.of(2026, 12, 9)));
  }
}
