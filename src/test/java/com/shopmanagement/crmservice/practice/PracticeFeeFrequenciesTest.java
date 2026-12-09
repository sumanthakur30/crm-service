package com.shopmanagement.crmservice.practice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class PracticeFeeFrequenciesTest {

  @Test
  void normalizesAliases() {
    assertThat(PracticeFeeFrequencies.normalize(null)).isEqualTo("YEARLY");
    assertThat(PracticeFeeFrequencies.normalize("monthly")).isEqualTo("MONTHLY");
    assertThat(PracticeFeeFrequencies.normalize("one-time")).isEqualTo("ONE_TIME");
    assertThat(PracticeFeeFrequencies.normalize("half yearly")).isEqualTo("HALF_YEARLY");
  }

  @Test
  void rejectsUnknown() {
    assertThatThrownBy(() -> PracticeFeeFrequencies.normalize("WEEKLY"))
        .isInstanceOf(ResponseStatusException.class);
  }
}
