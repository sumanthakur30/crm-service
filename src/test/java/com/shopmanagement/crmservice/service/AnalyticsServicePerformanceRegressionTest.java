package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmStageEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmCampaignRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmOpportunityRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmStageRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTaskRepository;
import com.shopmanagement.crmservice.security.CrmAccessScope;
import com.shopmanagement.crmservice.security.CrmRecordScopeService;
import com.shopmanagement.crmservice.security.CrmRecordScopeService.ScopeListFilter;

/**
 * Regression guard for PF-5: dashboard/export must use scoped SQL aggregates, not full lead loads.
 * Large-tenant (10k+) timing belongs in PostgreSQL CI or local docker-compose; Flyway migrations are
 * PostgreSQL-only so this module does not spin an in-memory 10k fixture.
 */
@ExtendWith(MockitoExtension.class)
class AnalyticsServicePerformanceRegressionTest {

  @Mock private CrmLeadRepository leadRepository;
  @Mock private CrmOpportunityRepository opportunityRepository;
  @Mock private CrmStageRepository stageRepository;
  @Mock private CrmTaskRepository taskRepository;
  @Mock private CrmCampaignRepository campaignRepository;
  @Mock private CrmRecordScopeService recordScopeService;
  @Mock private ScoreBandService scoreBandService;

  @InjectMocks private AnalyticsService analyticsService;

  @BeforeEach
  void bindTenant() {
    TenantContextFilter.bindTenantForTests("tenant-10k-guard");
  }

  @AfterEach
  void clearTenant() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void dashboard_forOrgScope_callsAggregateRepositoriesOnly() {
    when(recordScopeService.listFilter(isNull()))
        .thenReturn(new ScopeListFilter(CrmAccessScope.ORG, null, null, List.of()));
    CrmStageEntity stage = new CrmStageEntity();
    stage.setId(42L);
    stage.setName("Qualified");
    when(stageRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAsc("tenant-10k-guard"))
        .thenReturn(List.of(stage));
    when(leadRepository.countByStageScoped(anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(row(42L, 10_000L));
    when(leadRepository.countBySourceScoped(anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(row("web", 10_000L));
    when(leadRepository.countByCampaignScoped(anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(List.of());
    when(leadRepository.countByUtmSourceScoped(anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(row("(none)", 10_000L));
    when(opportunityRepository.openFunnelByStageScoped(anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(row(42L, 0L, BigDecimal.ZERO));
    when(opportunityRepository.countByStatusScoped(anyString(), anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(0L);
    when(taskRepository.countOverdueScoped(anyString(), eq("OPEN"), any(Instant.class), eq("ORG"), isNull()))
        .thenReturn(0L);
    when(scoreBandService.hotMin()).thenReturn(70);
    when(leadRepository.countHotLeadsScoped(anyString(), eq("OPEN"), eq(70), eq("ORG"), isNull(), anyList()))
        .thenReturn(2_000L);
    when(leadRepository.countByStatusScoped(anyString(), eq("OPEN"), eq("ORG"), isNull(), anyList()))
        .thenReturn(10_000L);
    when(campaignRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc("tenant-10k-guard"))
        .thenReturn(List.of());
    when(opportunityRepository.findByStatusScoped(anyString(), eq("OPEN"), eq("ORG"), isNull(), anyList()))
        .thenReturn(List.of());
    when(opportunityRepository.countClosedByReasonScoped(anyString(), anyString(), eq("ORG"), isNull(), anyList()))
        .thenReturn(List.of());

    Map<String, Object> dash = analyticsService.dashboard();

    @SuppressWarnings("unchecked")
    Map<String, Object> summary = (Map<String, Object>) dash.get("summary");
    assertThat(summary.get("openLeads")).isEqualTo(10_000L);
    verify(leadRepository).countByStageScoped(eq("tenant-10k-guard"), eq("ORG"), isNull(), anyList());
    verify(leadRepository).countByStatusScoped(eq("tenant-10k-guard"), eq("OPEN"), eq("ORG"), isNull(), anyList());
    verify(leadRepository, org.mockito.Mockito.never()).findByTenantIdAndDeletedAtIsNull(anyString());
  }

  @SafeVarargs
  private static List<Object[]> row(Object... cells) {
    return Arrays.asList(new Object[][] {cells});
  }
}