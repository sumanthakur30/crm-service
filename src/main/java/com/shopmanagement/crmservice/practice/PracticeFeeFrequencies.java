package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class PracticeFeeFrequencies {

  public static final Set<String> ALL =
      Set.of("ONE_TIME", "MONTHLY", "QUARTERLY", "HALF_YEARLY", "YEARLY");

  private PracticeFeeFrequencies() {}

  public static String normalize(String raw) {
    if (raw == null || raw.isBlank()) {
      return "YEARLY";
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    if ("ONETIME".equals(v) || "ONE".equals(v)) {
      v = "ONE_TIME";
    }
    if ("HALFYEARLY".equals(v) || "SEMI_ANNUAL".equals(v) || "SEMIANNUAL".equals(v)) {
      v = "HALF_YEARLY";
    }
    if (!ALL.contains(v)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "feeFrequency must be one of " + ALL);
    }
    return v;
  }
}
