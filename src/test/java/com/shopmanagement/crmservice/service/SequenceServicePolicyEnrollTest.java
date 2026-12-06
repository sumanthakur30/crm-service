package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.api.CrmSequenceApi.EnrollRequest;
import com.shopmanagement.crmservice.api.CrmSequenceApi.EnrollmentResponse;
import com.shopmanagement.crmservice.api.CrmSequenceApi.SequenceResponse;
import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.integration.NotificationClient;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmSequenceEnrollmentEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmSequenceEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmSequenceStepEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmOpportunityRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmSequenceEnrollmentRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmSequenceRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmSequenceStepRepository;

@ExtendWith(MockitoExtension.class)
class SequenceServicePolicyEnrollTest {

  @Mock private CrmSequenceRepository sequenceRepository;
  @Mock private CrmSequenceStepRepository stepRepository;
  @Mock private CrmSequenceEnrollmentRepository enrollmentRepository;
  @Mock private CrmLeadRepository leadRepository;
  @Mock private CrmOpportunityRepository opportunityRepository;
  @Mock private CrmPolicyRepository policyRepository;
  @Mock private NotificationClient notificationClient;
  @Mock private TimelineService timelineService;

  private SequenceService service;

  @BeforeEach
  void setUp() {
    service =
        new SequenceService(
            sequenceRepository,
            stepRepository,
            enrollmentRepository,
            leadRepository,
            opportunityRepository,
            policyRepository,
            notificationClient,
            timelineService);
    TenantContextFilter.bindTenantForTests("demo-crm");
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void enrollAcceptsPolicyId() {
    CrmSequenceEntity seq = new CrmSequenceEntity();
    seq.setId(9L);
    seq.setTenantId("demo-crm");
    seq.setCode("RENEWAL_REMINDER");
    seq.setChannelDefault("WHATSAPP");
    when(sequenceRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 9L))
        .thenReturn(Optional.of(seq));
    CrmPolicyEntity policy = new CrmPolicyEntity();
    policy.setId(44L);
    policy.setTenantId("demo-crm");
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 44L))
        .thenReturn(Optional.of(policy));
    when(enrollmentRepository.save(any(CrmSequenceEnrollmentEntity.class)))
        .thenAnswer(
            inv -> {
              CrmSequenceEnrollmentEntity e = inv.getArgument(0);
              e.setId(77L);
              return e;
            });

    EnrollmentResponse res =
        service.enroll(new EnrollRequest(9L, null, null, 44L, "919999000111", null));

    assertThat(res.policyId()).isEqualTo(44L);
    assertThat(res.leadId()).isNull();
    assertThat(res.opportunityId()).isNull();
    ArgumentCaptor<CrmSequenceEnrollmentEntity> cap =
        ArgumentCaptor.forClass(CrmSequenceEnrollmentEntity.class);
    verify(enrollmentRepository).save(cap.capture());
    assertThat(cap.getValue().getPolicyId()).isEqualTo(44L);
    verify(timelineService)
        .recordEvent(
            eq("POLICY"),
            eq(44L),
            eq("SEQUENCE_ENROLLED"),
            any(),
            any());
  }

  @Test
  void enrollRequiresAtLeastOneTarget() {
    CrmSequenceEntity seq = new CrmSequenceEntity();
    seq.setId(9L);
    seq.setTenantId("demo-crm");
    seq.setChannelDefault("WHATSAPP");
    when(sequenceRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 9L))
        .thenReturn(Optional.of(seq));

    assertThatThrownBy(() -> service.enroll(new EnrollRequest(9L, null, null, null, "x", null)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("leadId, opportunityId, or policyId");
  }

  @Test
  void ensureRenewalReminderReturnsExisting() {
    CrmSequenceEntity seq = new CrmSequenceEntity();
    seq.setId(12L);
    seq.setTenantId("demo-crm");
    seq.setCode(SequenceService.RENEWAL_REMINDER_CODE);
    seq.setName("Policy renewal reminder");
    seq.setChannelDefault("WHATSAPP");
    seq.setActive(true);
    when(sequenceRepository.findByTenantIdAndCodeAndDeletedAtIsNull(
            "demo-crm", SequenceService.RENEWAL_REMINDER_CODE))
        .thenReturn(Optional.of(seq));
    when(stepRepository.findByTenantIdAndSequenceIdAndDeletedAtIsNullOrderBySortOrderAsc(
            "demo-crm", 12L))
        .thenReturn(List.of());

    SequenceResponse res = service.ensureRenewalReminderSequence();
    assertThat(res.code()).isEqualTo(SequenceService.RENEWAL_REMINDER_CODE);
    assertThat(res.id()).isEqualTo(12L);
  }
}
