package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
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
import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmContactRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;

@ExtendWith(MockitoExtension.class)
class PolicyServiceTest {

  @Mock private CrmPolicyRepository policyRepository;
  @Mock private CrmAccountRepository accountRepository;
  @Mock private CrmContactRepository contactRepository;
  @Mock private TimelineService timelineService;
  @Mock private PolicyRenewalService policyRenewalService;
  @Mock private CommissionService commissionService;

  private PolicyService service;

  @BeforeEach
  void setUp() {
    service =
        new PolicyService(
            policyRepository,
            accountRepository,
            contactRepository,
            timelineService,
            policyRenewalService,
            commissionService);
    TenantContextFilter.bindTenantForTests("demo-crm");
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void createPersistsDraftPolicyForAccount() {
    CrmAccountEntity account = new CrmAccountEntity();
    account.setId(11L);
    account.setTenantId("demo-crm");
    account.setName("Acme Agency");
    when(accountRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 11L))
        .thenReturn(Optional.of(account));
    when(policyRepository.save(any(CrmPolicyEntity.class)))
        .thenAnswer(
            inv -> {
              CrmPolicyEntity e = inv.getArgument(0);
              e.setId(101L);
              return e;
            });

    Map<String, Object> result =
        service.create(
            Map.of(
                "accountId", 11,
                "policyNumber", "POL-1001",
                "productType", "MOTOR",
                "insurerCode", "HDFC",
                "premiumAmount", 12500.50,
                "endDate", "2027-03-31"));

    assertThat(result.get("id")).isEqualTo(101L);
    assertThat(result.get("status")).isEqualTo("DRAFT");
    assertThat(result.get("accountId")).isEqualTo(11L);
    assertThat(result.get("policyNumber")).isEqualTo("POL-1001");
    assertThat(result.get("productType")).isEqualTo("MOTOR");
    assertThat(result.get("premiumFrequency")).isEqualTo("YEARLY");
    assertThat(result.get("nextRenewalDate")).isEqualTo("2027-03-31");
    assertThat(result.get("premiumAmount")).isEqualTo(new BigDecimal("12500.5"));

    ArgumentCaptor<CrmPolicyEntity> cap = ArgumentCaptor.forClass(CrmPolicyEntity.class);
    verify(policyRepository).save(cap.capture());
    assertThat(cap.getValue().getTenantId()).isEqualTo("demo-crm");
    assertThat(cap.getValue().getEndDate()).isEqualTo(LocalDate.parse("2027-03-31"));
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(101L), eq("POLICY_CREATED"), any(), any());
    verify(timelineService)
        .recordEvent(eq("ACCOUNT"), eq(11L), eq("POLICY_LINKED"), any(), any());
  }

  @Test
  void createRejectsUnknownAccount() {
    when(accountRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 99L))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.create(Map.of("accountId", 99)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Account not found");
    verify(policyRepository, never()).save(any());
  }

  @Test
  void activateMovesDraftToActive() {
    CrmPolicyEntity existing = basePolicy(7L, "DRAFT");
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 7L))
        .thenReturn(Optional.of(existing));
    when(policyRepository.save(any(CrmPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result = service.activate(7L);

    assertThat(result.get("status")).isEqualTo("ACTIVE");
    assertThat(result.get("startDate")).isEqualTo(LocalDate.now().toString());
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(7L), eq("POLICY_ACTIVATED"), any(), any());
  }

  @Test
  void activateRejectsCancelled() {
    CrmPolicyEntity existing = basePolicy(7L, "CANCELLED");
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 7L))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(() -> service.activate(7L))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("DRAFT");
  }

  @Test
  void listFiltersByRenewalWindowPastDue() {
    CrmPolicyEntity past = basePolicy(1L, "ACTIVE");
    past.setNextRenewalDate(LocalDate.now().minusDays(3));
    CrmPolicyEntity upcoming = basePolicy(2L, "ACTIVE");
    upcoming.setNextRenewalDate(LocalDate.now().plusDays(40));
    when(policyRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc("demo-crm"))
        .thenReturn(List.of(past, upcoming));

    List<Map<String, Object>> due = service.list(null, null, "PAST_DUE", null);
    assertThat(due).hasSize(1);
    assertThat(due.get(0).get("id")).isEqualTo(1L);
  }

  @Test
  void softDeleteMarksDeletedAt() {
    CrmPolicyEntity existing = basePolicy(7L, "DRAFT");
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 7L))
        .thenReturn(Optional.of(existing));
    when(policyRepository.save(any(CrmPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result = service.softDelete(7L);

    assertThat(result.get("deleted")).isEqualTo(true);
    assertThat(existing.getDeletedAt()).isNotNull();
  }

  private static CrmPolicyEntity basePolicy(Long id, String status) {
    CrmPolicyEntity p = new CrmPolicyEntity();
    p.setId(id);
    p.setTenantId("demo-crm");
    p.setAccountId(11L);
    p.setStatus(status);
    p.setCurrency("INR");
    p.setPremiumFrequency("YEARLY");
    p.setPolicyNumber("POL-" + id);
    return p;
  }
}
