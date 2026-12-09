package com.shopmanagement.crmservice.practice;

import java.util.Locale;
import java.util.Set;

/** CA/CS Client Master enums (Phase 1). */
public final class PracticeEntityTypes {

  public static final Set<String> ENTITY_TYPES =
      Set.of(
          "INDIVIDUAL",
          "PROPRIETORSHIP",
          "PARTNERSHIP",
          "LLP",
          "PVT_LTD",
          "PUBLIC_LTD",
          "TRUST",
          "SOCIETY",
          "SECTION_8",
          "OTHER");

  public static final Set<String> CLIENT_STATUSES =
      Set.of("PROSPECT", "ACTIVE", "ON_HOLD", "INACTIVE", "CLOSED");

  private PracticeEntityTypes() {}

  public static String normalizeEntityType(String raw) {
    if (raw == null || raw.isBlank()) {
      return "OTHER";
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    if (!ENTITY_TYPES.contains(v)) {
      throw new IllegalArgumentException("Unsupported entityType: " + raw);
    }
    return v;
  }

  public static String normalizeClientStatus(String raw) {
    if (raw == null || raw.isBlank()) {
      return "PROSPECT";
    }
    String v = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    if (!CLIENT_STATUSES.contains(v)) {
      throw new IllegalArgumentException("Unsupported clientStatus: " + raw);
    }
    return v;
  }
}
