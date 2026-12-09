package com.shopmanagement.crmservice.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PracticeEntityTypesTest {

  @Test
  void normalizesEntityTypes() {
    assertThat(PracticeEntityTypes.normalizeEntityType("pvt ltd")).isEqualTo("PVT_LTD");
    assertThat(PracticeEntityTypes.normalizeEntityType("SECTION_8")).isEqualTo("SECTION_8");
    assertThat(PracticeEntityTypes.normalizeEntityType(null)).isEqualTo("OTHER");
  }

  @Test
  void rejectsUnknownEntityType() {
    assertThatThrownBy(() -> PracticeEntityTypes.normalizeEntityType("LLC"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void normalizesClientStatus() {
    assertThat(PracticeEntityTypes.normalizeClientStatus("on hold")).isEqualTo("ON_HOLD");
    assertThat(PracticeEntityTypes.normalizeClientStatus("")).isEqualTo("PROSPECT");
  }
}
