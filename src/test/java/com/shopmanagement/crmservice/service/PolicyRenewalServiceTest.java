package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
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

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyRenewalEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmTaskEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRenewalRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTaskRepository;

@ExtendWith(MockitoExtension.class)
class PolicyRenewalServiceTest {

  @Mock private CrmPolicyRenewalRepository renewalRepository;
  @Mock private CrmPolicyRepository policyRepository;
  @Mock private CrmTaskRepository taskRepository;
  @Mock private TimelineService timelineService;
  @Mock private SequenceService sequenceService;
  @Mock private PolicyVehicleService policyVehicleService;

  private PolicyRenewalService service;

  @BeforeEach
  void setUp() {
    service =
        new PolicyRenewalService(
            renewalRepository,
            policyRepository,
            taskRepository,
            timelineService,
            sequenceService,
            policyVehicleService);
    TenantContextFilter.bindTenantForTests("demo-crm");
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void createOpenRenewalAndDueTask() {
    CrmPolicyEntity policy = policy(11L, "ACTIVE", LocalDate.now().plusDays(3));
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 11L))
        .thenReturn(Optional.of(policy));
    when(renewalRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            eq("demo-crm"), eq(11L), eq(PolicyRenewalService.OPEN_STATUSES)))
        .thenReturn(Optional.empty());
    when(renewalRepository.save(any(CrmPolicyRenewalEntity.class)))
        .thenAnswer(
            inv -> {
              CrmPolicyRenewalEntity e = inv.getArgument(0);
              e.setId(55L);
              return e;
            });
    when(taskRepository
            .findByTenantIdAndRelatedTypeAndRelatedIdAndSourceCodeAndStatusAndDeletedAtIsNullOrderByIdAsc(
                "demo-crm", "POLICY", 11L, PolicyRenewalService.SOURCE_POLICY_RENEWAL, "OPEN"))
        .thenReturn(List.of());
    when(taskRepository.save(any(CrmTaskEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result =
        service.create(
            Map.of(
                "policyId", 11,
                "dueDate", LocalDate.now().plusDays(3).toString(),
                "assignedTo", "agent-1"));

    assertThat(result.get("id")).isEqualTo(55L);
    assertThat(result.get("policyId")).isEqualTo(11L);
    assertThat(result.get("status")).isEqualTo("DUE");
    assertThat(result.get("assignedTo")).isEqualTo("agent-1");

    ArgumentCaptor<CrmTaskEntity> taskCap = ArgumentCaptor.forClass(CrmTaskEntity.class);
    verify(taskRepository).save(taskCap.capture());
    assertThat(taskCap.getValue().getRelatedType()).isEqualTo("POLICY");
    assertThat(taskCap.getValue().getSourceCode())
        .isEqualTo(PolicyRenewalService.SOURCE_POLICY_RENEWAL);
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(11L), eq("POLICY_RENEWAL_CREATED"), any(), any());
  }

  @Test
  void createRejectsSecondOpenRenewal() {
    CrmPolicyEntity policy = policy(11L, "ACTIVE", LocalDate.now().plusDays(40));
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 11L))
        .thenReturn(Optional.of(policy));
    CrmPolicyRenewalEntity existing = new CrmPolicyRenewalEntity();
    existing.setId(1L);
    existing.setTenantId("demo-crm");
    existing.setPolicyId(11L);
    existing.setStatus("UPCOMING");
    when(renewalRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            eq("demo-crm"), eq(11L), eq(PolicyRenewalService.OPEN_STATUSES)))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(
            () ->
                service.create(
                    Map.of("policyId", 11, "dueDate", LocalDate.now().plusDays(40).toString())))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("open renewal already exists");
    verify(renewalRepository, never()).save(any());
  }

  @Test
  void completeLapsedUpdatesPolicy() {
    CrmPolicyRenewalEntity open = new CrmPolicyRenewalEntity();
    open.setId(9L);
    open.setTenantId("demo-crm");
    open.setPolicyId(11L);
    open.setDueDate(LocalDate.now().minusDays(2));
    open.setStatus("OVERDUE");
    when(renewalRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 9L))
        .thenReturn(Optional.of(open));
    CrmPolicyEntity policy = policy(11L, "ACTIVE", LocalDate.now().minusDays(2));
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 11L))
        .thenReturn(Optional.of(policy));
    when(renewalRepository.save(any(CrmPolicyRenewalEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));
    when(policyRepository.save(any(CrmPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));
    when(taskRepository
            .findByTenantIdAndRelatedTypeAndRelatedIdAndSourceCodeAndStatusAndDeletedAtIsNullOrderByIdAsc(
                "demo-crm", "POLICY", 11L, PolicyRenewalService.SOURCE_POLICY_RENEWAL, "OPEN"))
        .thenReturn(List.of());

    Map<String, Object> result = service.complete(9L, Map.of("outcome", "LAPSED"));

    assertThat(result.get("status")).isEqualTo("LAPSED");
    assertThat(result.get("completedAt")).isNotNull();
    assertThat(policy.getStatus()).isEqualTo("LAPSED");
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(11L), eq("POLICY_RENEWAL_LAPSED"), any(), any());
  }

  @Test
  void boardBucketsByDueDate() {
    CrmPolicyRenewalEntity overdue = openRenewal(1L, LocalDate.now().minusDays(5), "OVERDUE");
    CrmPolicyRenewalEntity due = openRenewal(2L, LocalDate.now().plusDays(2), "DUE");
    CrmPolicyRenewalEntity upcoming = openRenewal(3L, LocalDate.now().plusDays(45), "UPCOMING");
    when(renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
            eq("demo-crm"), eq(PolicyRenewalService.OPEN_STATUSES)))
        .thenReturn(List.of(overdue, due, upcoming));

    Map<String, Object> board = service.board();
    @SuppressWarnings("unchecked")
    Map<String, Object> counts = (Map<String, Object>) board.get("counts");
    assertThat(counts.get("overdue")).isEqualTo(1);
    assertThat(counts.get("due")).isEqualTo(1);
    assertThat(counts.get("upcoming")).isEqualTo(1);
  }

  @Test
  void deriveOpenStatusWindows() {
    LocalDate today = LocalDate.of(2026, 12, 6);
    assertThat(PolicyRenewalService.deriveOpenStatus(today.minusDays(1), today)).isEqualTo("OVERDUE");
    assertThat(PolicyRenewalService.deriveOpenStatus(today.plusDays(3), today)).isEqualTo("DUE");
    assertThat(PolicyRenewalService.deriveOpenStatus(today.plusDays(30), today))
        .isEqualTo("UPCOMING");
  }

  @Test
  void ensureOpenForPolicyIsIdempotent() {
    CrmPolicyEntity policy = policy(11L, "ACTIVE", LocalDate.now().plusDays(20));
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 11L))
        .thenReturn(Optional.of(policy));
    CrmPolicyRenewalEntity existing = openRenewal(4L, LocalDate.now().plusDays(20), "UPCOMING");
    existing.setPolicyId(11L);
    when(renewalRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            eq("demo-crm"), eq(11L), eq(PolicyRenewalService.OPEN_STATUSES)))
        .thenReturn(Optional.of(existing));

    Map<String, Object> result = service.ensureOpenForPolicy(11L);

    assertThat(result.get("id")).isEqualTo(4L);
    verify(renewalRepository, never()).save(any());
  }

  private static CrmPolicyEntity policy(Long id, String status, LocalDate nextRenewal) {
    CrmPolicyEntity p = new CrmPolicyEntity();
    p.setId(id);
    p.setTenantId("demo-crm");
    p.setAccountId(1L);
    p.setStatus(status);
    p.setPolicyNumber("POL-" + id);
    p.setOwnerUserId("owner-1");
    p.setNextRenewalDate(nextRenewal);
    p.setCurrency("INR");
    p.setPremiumFrequency("YEARLY");
    return p;
  }

  private static CrmPolicyRenewalEntity openRenewal(Long id, LocalDate due, String status) {
    CrmPolicyRenewalEntity r = new CrmPolicyRenewalEntity();
    r.setId(id);
    r.setTenantId("demo-crm");
    r.setPolicyId(id);
    r.setDueDate(due);
    r.setStatus(status);
    return r;
  }
}
