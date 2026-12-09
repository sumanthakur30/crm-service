package com.shopmanagement.crmservice.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class IndustryTemplateLoaderTest {

  private final IndustryTemplateLoader loader = new IndustryTemplateLoader();

  @Test
  void listsInsuranceTemplateWithoutReplacingRetail() {
    List<String> codes = loader.listCodes();
    assertThat(codes)
        .contains(
            "GENERIC",
            "RETAIL",
            "EDUCATION",
            "MEDICAL_DISTRIBUTOR",
            "INSURANCE",
            "CA_CS_PRACTICE");
  }

  @Test
  void caCsPracticeLeadStagesLoad() {
    IndustryTemplate template = loader.get("CA_CS_PRACTICE");
    assertThat(template.code()).isEqualTo("CA_CS_PRACTICE");
    assertThat(template.name()).containsIgnoringCase("CA");
    assertThat(template.leadPipeline().stages())
        .extracting(IndustryTemplate.StageSpec::code)
        .containsExactly("NEW", "QUALIFIED", "PROPOSAL", "WON", "LOST");
    assertThat(template.opportunityPipeline().code()).isEqualTo("PRACTICE_ENGAGEMENT");
  }

  @Test
  void insuranceLeadStagesMatchAuditDefault() {
    IndustryTemplate template = loader.get("INSURANCE");
    assertThat(template.code()).isEqualTo("INSURANCE");
    assertThat(template.name()).containsIgnoringCase("Insurance");
    assertThat(template.leadPipeline().stages())
        .extracting(IndustryTemplate.StageSpec::code)
        .containsExactly("NEW", "CONTACTED", "QUOTED", "WON", "LOST");
    assertThat(template.opportunityPipeline().stages())
        .extracting(IndustryTemplate.StageSpec::code)
        .contains("NEEDS", "QUOTE", "UNDERWRITING", "ISSUED", "LOST");
  }

  @Test
  void retailTemplateStillLoadsUnchanged() {
    IndustryTemplate retail = loader.get("RETAIL");
    assertThat(retail.code()).isEqualTo("RETAIL");
    assertThat(retail.leadPipeline().code()).isEqualTo("RETAIL_SALES");
  }
}
