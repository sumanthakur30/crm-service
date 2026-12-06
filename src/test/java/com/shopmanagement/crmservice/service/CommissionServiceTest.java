package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmCommissionEntryEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmCommissionRuleEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmCommissionEntryRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmCommissionRuleRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRenewalRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;

@ExtendWith(MockitoExtension.class)
class CommissionServiceTest {

  @Mock private CrmCommissionRuleRepository ruleRepository;
  @Mock private CrmCommissionEntryRepository entryRepository;
  @Mock private CrmPolicyRepository policyRepository;
  @Mock private CrmPolicyRenewalRepository renewalRepository;
  @Mock private TimelineService timelineService;

  private CommissionService service;

  @BeforeEach
  void setUp() {
    service =
        new CommissionService(
            ruleRepository, entryRepository, policyRepository, renewalRepository, timelineService);
    TenantContextFilter.bindTenantForTests("demo-crm");
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void percentOfRoundsHalfUp() {
    assertThat(CommissionService.percentOf(new BigDecimal("10000"), new BigDecimal("12.5")))
        .isEqualByComparingTo("1250.00");
  }

  @Test
  void resolveRulePrefersProductTypeThenInsurer() {
    CrmCommissionRuleEntity product = rule(1L, "MOTOR", null, "10", 50);
    CrmCommissionRuleEntity exact = rule(2L, "MOTOR", "HDFC", "15", 10);
    CrmCommissionRuleEntity def = rule(3L, null, null, "5", 200);
    when(ruleRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderByPriorityAscIdAsc(
            "demo-crm"))
        .thenReturn(List.of(exact, product, def));

    assertThat(service.resolveRule("demo-crm", "MOTOR", "HDFC"))
        .get()
        .extracting(CrmCommissionRuleEntity::getId)
        .isEqualTo(2L);
    assertThat(service.resolveRule("demo-crm", "MOTOR", "ICICI"))
        .get()
        .extracting(CrmCommissionRuleEntity::getId)
        .isEqualTo(1L);
    assertThat(service.resolveRule("demo-crm", "HEALTH", null))
        .get()
        .extracting(CrmCommissionRuleEntity::getId)
        .isEqualTo(3L);
  }

  @Test
  void calcOnActivateCreatesPendingEntry() {
    CrmPolicyEntity policy = policy(11L, "MOTOR", "HDFC", "10000");
    when(entryRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            eq("demo-crm"), eq(11L), eq(Set.of("PENDING", "PAID"))))
        .thenReturn(Optional.empty());
    CrmCommissionRuleEntity matched = rule(2L, "MOTOR", null, "10", 10);
    matched.setAdminPct(new BigDecimal("2"));
    when(ruleRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderByPriorityAscIdAsc(
            "demo-crm"))
        .thenReturn(List.of(matched));
    when(entryRepository.save(any(CrmCommissionEntryEntity.class)))
        .thenAnswer(
            inv -> {
              CrmCommissionEntryEntity e = inv.getArgument(0);
              e.setId(99L);
              return e;
            });

    Optional<Map<String, Object>> result = service.calcOnActivate(policy);

    assertThat(result).isPresent();
    assertThat(result.get().get("status")).isEqualTo("PENDING");
    assertThat((BigDecimal) result.get().get("agentAmount")).isEqualByComparingTo("1000.00");
    assertThat((BigDecimal) result.get().get("adminAmount")).isEqualByComparingTo("200.00");
    assertThat(result.get().get("ruleId")).isEqualTo(2L);

    ArgumentCaptor<CrmCommissionEntryEntity> cap =
        ArgumentCaptor.forClass(CrmCommissionEntryEntity.class);
    verify(entryRepository).save(cap.capture());
    assertThat(cap.getValue().getAgentUserId()).isEqualTo("agent-1");
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(11L), eq("COMMISSION_CREATED"), any(), any());
  }

  @Test
  void calcOnActivateSkipsWhenNoPremium() {
    CrmPolicyEntity policy = policy(11L, "MOTOR", null, null);
    when(entryRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            eq("demo-crm"), eq(11L), eq(Set.of("PENDING", "PAID"))))
        .thenReturn(Optional.empty());

    assertThat(service.calcOnActivate(policy)).isEmpty();
    verify(entryRepository, never()).save(any());
  }

  @Test
  void calcOnActivateIdempotentWhenPendingExists() {
    CrmPolicyEntity policy = policy(11L, "MOTOR", null, "10000");
    CrmCommissionEntryEntity existing = new CrmCommissionEntryEntity();
    existing.setId(5L);
    existing.setTenantId("demo-crm");
    existing.setPolicyId(11L);
    existing.setStatus("PENDING");
    existing.setBasePremium(new BigDecimal("10000"));
    existing.setAgentAmount(new BigDecimal("1000"));
    existing.setAdminAmount(BigDecimal.ZERO);
    existing.setCurrency("INR");
    when(entryRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            eq("demo-crm"), eq(11L), eq(Set.of("PENDING", "PAID"))))
        .thenReturn(Optional.of(existing));

    Optional<Map<String, Object>> result = service.calcOnActivate(policy);

    assertThat(result).isPresent();
    assertThat(result.get().get("id")).isEqualTo(5L);
    verify(entryRepository, never()).save(any());
  }

  @Test
  void markPaidUpdatesStatus() {
    CrmCommissionEntryEntity existing = new CrmCommissionEntryEntity();
    existing.setId(7L);
    existing.setTenantId("demo-crm");
    existing.setPolicyId(11L);
    existing.setStatus("PENDING");
    existing.setBasePremium(new BigDecimal("10000"));
    existing.setAgentAmount(new BigDecimal("1000"));
    existing.setAdminAmount(BigDecimal.ZERO);
    existing.setCurrency("INR");
    when(entryRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 7L))
        .thenReturn(Optional.of(existing));
    when(entryRepository.save(any(CrmCommissionEntryEntity.class)))
        .thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result = service.markPaid(7L, Map.of());

    assertThat(result.get("status")).isEqualTo("PAID");
    assertThat(result.get("paidAt")).isNotNull();
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(11L), eq("COMMISSION_PAID"), any(), any());
  }

  @Test
  void createRuleRequiresAgentPct() {
    assertThatThrownBy(() -> service.createRule(Map.of("productType", "MOTOR")))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("agentPct");
  }

  @Test
  void insuranceSummaryAggregates() {
    CrmPolicyEntity active = policy(1L, "MOTOR", null, "5000");
    active.setStatus("ACTIVE");
    when(policyRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc("demo-crm"))
        .thenReturn(List.of(active));
    when(renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
            eq("demo-crm"), eq(PolicyRenewalService.OPEN_STATUSES)))
        .thenReturn(List.of());
    when(entryRepository.countByTenantIdAndStatusAndDeletedAtIsNull("demo-crm", "PENDING"))
        .thenReturn(2L);
    when(entryRepository.countByTenantIdAndStatusAndDeletedAtIsNull("demo-crm", "PAID"))
        .thenReturn(1L);
    when(entryRepository.sumAgentAmountByStatus("demo-crm", "PENDING"))
        .thenReturn(new BigDecimal("300"));
    when(entryRepository.sumAgentAmountByStatus("demo-crm", "PAID"))
        .thenReturn(new BigDecimal("150"));

    Map<String, Object> summary = service.insuranceSummary();
    @SuppressWarnings("unchecked")
    Map<String, Object> policies = (Map<String, Object>) summary.get("policies");
    @SuppressWarnings("unchecked")
    Map<String, Object> commission = (Map<String, Object>) summary.get("commission");
    assertThat(policies.get("active")).isEqualTo(1L);
    assertThat(commission.get("pendingCount")).isEqualTo(2L);
    assertThat((BigDecimal) commission.get("pendingAgentAmount")).isEqualByComparingTo("300");
  }

  private static CrmCommissionRuleEntity rule(
      Long id, String product, String insurer, String agentPct, int priority) {
    CrmCommissionRuleEntity r = new CrmCommissionRuleEntity();
    r.setId(id);
    r.setTenantId("demo-crm");
    r.setProductType(product);
    r.setInsurerCode(insurer);
    r.setAgentPct(new BigDecimal(agentPct));
    r.setAdminPct(BigDecimal.ZERO);
    r.setPriority(priority);
    r.setActive(true);
    return r;
  }

  private static CrmPolicyEntity policy(
      Long id, String product, String insurer, String premium) {
    CrmPolicyEntity p = new CrmPolicyEntity();
    p.setId(id);
    p.setTenantId("demo-crm");
    p.setAccountId(1L);
    p.setStatus("ACTIVE");
    p.setProductType(product);
    p.setInsurerCode(insurer);
    p.setPremiumAmount(premium == null ? null : new BigDecimal(premium));
    p.setCurrency("INR");
    p.setOwnerUserId("agent-1");
    p.setPremiumFrequency("YEARLY");
    return p;
  }
}
