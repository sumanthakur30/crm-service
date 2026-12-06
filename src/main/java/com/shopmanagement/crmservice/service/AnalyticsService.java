package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmCampaignEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmOpportunityEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmStageEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmCampaignRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmOpportunityRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmStageRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTaskRepository;
import com.shopmanagement.crmservice.security.CrmAccessScope;
import com.shopmanagement.crmservice.security.CrmRecordScopeService;
import com.shopmanagement.crmservice.security.CrmRecordScopeService.ScopeListFilter;
import com.shopmanagement.crmservice.support.AnalyticsScopeParams;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class AnalyticsService {

  private final CrmLeadRepository leadRepository;
  private final CrmOpportunityRepository opportunityRepository;
  private final CrmStageRepository stageRepository;
  private final CrmTaskRepository taskRepository;
  private final CrmCampaignRepository campaignRepository;
  private final CrmRecordScopeService recordScopeService;
  private final ScoreBandService scoreBandService;

  public AnalyticsService(
      CrmLeadRepository leadRepository,
      CrmOpportunityRepository opportunityRepository,
      CrmStageRepository stageRepository,
      CrmTaskRepository taskRepository,
      CrmCampaignRepository campaignRepository,
      CrmRecordScopeService recordScopeService,
      ScoreBandService scoreBandService) {
    this.leadRepository = leadRepository;
    this.opportunityRepository = opportunityRepository;
    this.stageRepository = stageRepository;
    this.taskRepository = taskRepository;
    this.campaignRepository = campaignRepository;
    this.recordScopeService = recordScopeService;
    this.scoreBandService = scoreBandService;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> summary() {
    return buildSummary(
        CrmAccessScope.ORG, new ScopeListFilter(CrmAccessScope.ORG, null, null, List.of()));
  }

  /** Sprint 9 — role/scope dashboard pack (summary + optional pipeline + KPIs). */
  @Transactional(readOnly = true)
  public Map<String, Object> dashboard() {
    ScopeListFilter filter = recordScopeService.listFilter(null);
    CrmAccessScope scope = filter.scope();
    Map<String, Object> summaryData = buildSummary(scope, filter);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("scope", scope.name());
    out.put("authRole", TenantContextFilter.getCurrentAuthRole());
    out.put("rolePack", rolePack(scope));
    out.put("summary", summaryData);
    if (scope != CrmAccessScope.OWN) {
      out.put("pipeline", buildPipeline(scope, filter));
    }
    out.put("kpis", kpisFromSummary(summaryData));
    return out;
  }

  /** Sprint 9 — CSV export of current-scope dashboard KPIs + funnels. */
  @Transactional(readOnly = true)
  public String exportCsv() {
    Map<String, Object> dash = dashboard();
    @SuppressWarnings("unchecked")
    Map<String, Object> summaryData =
        dash.get("summary") instanceof Map<?, ?> m
            ? (Map<String, Object>) m
            : Map.of();
    StringBuilder sb = new StringBuilder();
    sb.append("section,key,value\n");
    sb.append("meta,scope,").append(csv(dash.get("scope"))).append('\n');
    sb.append("meta,authRole,").append(csv(dash.get("authRole"))).append('\n');
    @SuppressWarnings("unchecked")
    Map<String, Object> kpis =
        dash.get("kpis") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    for (Map.Entry<String, Object> e : kpis.entrySet()) {
      sb.append("kpi,").append(csv(e.getKey())).append(',').append(csv(e.getValue())).append('\n');
    }
    appendRows(sb, "leadFunnel", "stageName", summaryData.get("leadFunnel"));
    appendRows(sb, "leadSources", "sourceCode", summaryData.get("leadSources"));
    appendRows(sb, "campaigns", "campaignName", summaryData.get("campaigns"));
    appendRows(sb, "dealFunnel", "stageName", summaryData.get("dealFunnel"));
    return sb.toString();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> pipeline() {
    return buildPipeline(
        CrmAccessScope.ORG, new ScopeListFilter(CrmAccessScope.ORG, null, null, List.of()));
  }

  /** Slice of summary/pipeline for scheduled report types. */
  @Transactional(readOnly = true)
  public Map<String, Object> reportSlice(String reportType) {
    Map<String, Object> full = summary();
    return switch (reportType == null ? "" : reportType.toUpperCase()) {
      case "SOURCES" -> Map.of("leadSources", full.get("leadSources"), "utmSources", full.get("utmSources"));
      case "CAMPAIGNS" -> Map.of("campaigns", full.get("campaigns"));
      case "OVERDUE" -> Map.of("overdueTasks", full.get("overdueTasks"), "openLeads", full.get("openLeads"));
      case "FUNNEL" ->
          Map.of(
              "leadFunnel", full.get("leadFunnel"),
              "dealFunnel", full.get("dealFunnel"),
              "openDeals", full.get("openDeals"),
              "wonDeals", full.get("wonDeals"),
              "lostDeals", full.get("lostDeals"));
      default -> full;
    };
  }

  private Map<String, Object> buildSummary(CrmAccessScope scope, ScopeListFilter filter) {
    String tenantId = TenantIds.require();
    AnalyticsScopeParams scopeParams = AnalyticsScopeParams.from(filter);
    Map<Long, String> stageNames =
        stageRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAsc(tenantId).stream()
            .collect(Collectors.toMap(CrmStageEntity::getId, CrmStageEntity::getName, (a, b) -> a));

    List<Map<String, Object>> leadFunnel = new ArrayList<>();
    for (Object[] row :
        leadRepository.countByStageScoped(
            tenantId,
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds())) {
      Long stageId = (Long) row[0];
      long count = ((Number) row[1]).longValue();
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("stageId", stageId);
      m.put("stageName", stageNames.getOrDefault(stageId, String.valueOf(stageId)));
      m.put("count", count);
      leadFunnel.add(m);
    }

    List<Map<String, Object>> sources = funnelRows(
        leadRepository.countBySourceScoped(
            tenantId,
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds()),
        "sourceCode");

    Map<Long, String> campaignNames =
        campaignRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId).stream()
            .collect(Collectors.toMap(CrmCampaignEntity::getId, CrmCampaignEntity::getName, (a, b) -> a));
    List<Map<String, Object>> campaigns = new ArrayList<>();
    for (Object[] row :
        leadRepository.countByCampaignScoped(
            tenantId,
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds())) {
      Long campaignId = (Long) row[0];
      long count = ((Number) row[1]).longValue();
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("campaignId", campaignId);
      m.put("campaignName", campaignNames.getOrDefault(campaignId, String.valueOf(campaignId)));
      m.put("count", count);
      campaigns.add(m);
    }

    List<Map<String, Object>> utmSources = funnelRows(
        leadRepository.countByUtmSourceScoped(
            tenantId,
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds()),
        "utmSource");

    List<Map<String, Object>> dealFunnel = new ArrayList<>();
    for (Object[] row :
        opportunityRepository.openFunnelByStageScoped(
            tenantId,
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds())) {
      Long stageId = (Long) row[0];
      long count = ((Number) row[1]).longValue();
      BigDecimal amount =
          row[2] instanceof BigDecimal bd ? bd : BigDecimal.valueOf(((Number) row[2]).doubleValue());
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("stageId", stageId);
      m.put("stageName", stageNames.getOrDefault(stageId, String.valueOf(stageId)));
      m.put("count", count);
      m.put("amount", amount);
      dealFunnel.add(m);
    }

    long openDeals =
        opportunityRepository.countByStatusScoped(
            tenantId, "OPEN", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds());
    long wonDeals =
        opportunityRepository.countByStatusScoped(
            tenantId, "WON", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds());
    long lostDeals =
        opportunityRepository.countByStatusScoped(
            tenantId, "LOST", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds());

    Instant now = Instant.now();
    long overdueTasks =
        taskRepository.countOverdueScoped(
            tenantId, "OPEN", now, scopeParams.scopeMode(), scopeParams.scopeUserId());

    int hotMin = scoreBandService.hotMin();
    long hotLeads =
        leadRepository.countHotLeadsScoped(
            tenantId,
            "OPEN",
            hotMin,
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds());
    long openLeads =
        leadRepository.countByStatusScoped(
            tenantId,
            "OPEN",
            scopeParams.scopeMode(),
            scopeParams.scopeUserId(),
            scopeParams.scopeTeamIds());

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("leadFunnel", leadFunnel);
    out.put("leadSources", sources);
    out.put("campaigns", campaigns);
    out.put("utmSources", utmSources);
    out.put("dealFunnel", dealFunnel);
    out.put("openDeals", openDeals);
    out.put("wonDeals", wonDeals);
    out.put("lostDeals", lostDeals);
    out.put("overdueTasks", overdueTasks);
    out.put("openLeads", openLeads);
    out.put("hotLeads", hotLeads);
    out.put("hotMinScore", hotMin);
    out.put("scope", scope.name());
    return out;
  }

  private Map<String, Object> buildPipeline(CrmAccessScope scope, ScopeListFilter filter) {
    String tenantId = TenantIds.require();
    AnalyticsScopeParams scopeParams = AnalyticsScopeParams.from(filter);
    Instant now = Instant.now();
    Map<Long, String> stageNames =
        stageRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAsc(tenantId).stream()
            .collect(Collectors.toMap(CrmStageEntity::getId, CrmStageEntity::getName, (a, b) -> a));

    Map<String, Integer> agingCounts = new LinkedHashMap<>();
    agingCounts.put("0_7", 0);
    agingCounts.put("8_14", 0);
    agingCounts.put("15_30", 0);
    agingCounts.put("31_plus", 0);
    Map<String, BigDecimal> agingAmount = new LinkedHashMap<>();
    agingAmount.put("0_7", BigDecimal.ZERO);
    agingAmount.put("8_14", BigDecimal.ZERO);
    agingAmount.put("15_30", BigDecimal.ZERO);
    agingAmount.put("31_plus", BigDecimal.ZERO);

    Map<Long, long[]> stageDwell = new LinkedHashMap<>();
    List<Map<String, Object>> agingRows = new ArrayList<>();

    List<CrmOpportunityEntity> open =
        opportunityRepository.findByStatusScoped(
            tenantId, "OPEN", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds());

    for (CrmOpportunityEntity o : open) {
      Instant anchor = o.getUpdatedAt() != null ? o.getUpdatedAt() : o.getCreatedAt();
      long days = anchor == null ? 0 : Duration.between(anchor, now).toDays();
      String bucket = days <= 7 ? "0_7" : days <= 14 ? "8_14" : days <= 30 ? "15_30" : "31_plus";
      agingCounts.put(bucket, agingCounts.get(bucket) + 1);
      BigDecimal amt = o.getAmount() == null ? BigDecimal.ZERO : o.getAmount();
      agingAmount.put(bucket, agingAmount.get(bucket).add(amt));

      Long stageId = o.getStageId();
      long[] dwell = stageDwell.computeIfAbsent(stageId, k -> new long[2]);
      dwell[0]++;
      dwell[1] += days;

      if (agingRows.size() < 40) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", o.getId());
        row.put("name", o.getName());
        row.put("stageId", stageId);
        row.put("stageName", stageNames.getOrDefault(stageId, String.valueOf(stageId)));
        row.put("amount", amt);
        row.put("daysInStage", days);
        row.put("bucket", bucket);
        row.put("ownerUserId", o.getOwnerUserId());
        agingRows.add(row);
      }
    }

    List<Map<String, Object>> agingBuckets = new ArrayList<>();
    for (String b : List.of("0_7", "8_14", "15_30", "31_plus")) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("bucket", b);
      m.put(
          "label",
          b.equals("0_7")
              ? "0–7 days"
              : b.equals("8_14") ? "8–14 days" : b.equals("15_30") ? "15–30 days" : "31+ days");
      m.put("count", agingCounts.get(b));
      m.put("amount", agingAmount.get(b));
      agingBuckets.add(m);
    }

    List<Map<String, Object>> velocityByStage = new ArrayList<>();
    for (Map.Entry<Long, long[]> e : stageDwell.entrySet()) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("stageId", e.getKey());
      m.put("stageName", stageNames.getOrDefault(e.getKey(), String.valueOf(e.getKey())));
      m.put("openCount", e.getValue()[0]);
      m.put(
          "avgDaysInStage",
          e.getValue()[0] == 0
              ? 0
              : Math.round((double) e.getValue()[1] / e.getValue()[0] * 10) / 10.0);
      velocityByStage.add(m);
    }

    List<CrmOpportunityEntity> won =
        opportunityRepository.findByStatusScoped(
            tenantId, "WON", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds());
    List<CrmOpportunityEntity> lost =
        opportunityRepository.findByStatusScoped(
            tenantId, "LOST", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds());

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("agingBuckets", agingBuckets);
    out.put("agingDeals", agingRows);
    out.put("velocityByStage", velocityByStage);
    out.put("avgDaysToWon", avgCycleDays(won, now));
    out.put("avgDaysToLost", avgCycleDays(lost, now));
    out.put("wonByReason", reasonBreakdownFromAggregates(
        opportunityRepository.countClosedByReasonScoped(
            tenantId, "WON", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds())));
    out.put("lostByReason", reasonBreakdownFromAggregates(
        opportunityRepository.countClosedByReasonScoped(
            tenantId, "LOST", scopeParams.scopeMode(), scopeParams.scopeUserId(), scopeParams.scopeTeamIds())));
    out.put("scope", scope.name());
    out.put(
        "counts",
        Map.of(
            "open", open.size(),
            "won", won.size(),
            "lost", lost.size()));
    return out;
  }

  private static List<String> rolePack(CrmAccessScope scope) {
    return switch (scope) {
      case OWN -> List.of("overdueTasks", "openLeads", "hotLeads", "openDeals");
      case TEAM ->
          List.of(
              "overdueTasks",
              "openDeals",
              "pipelineAmount",
              "dealFunnel",
              "agingBuckets",
              "velocityByStage");
      case ORG ->
          List.of(
              "openDeals",
              "wonDeals",
              "pipelineAmount",
              "overdueTasks",
              "lostDeals",
              "leadFunnel",
              "leadSources",
              "campaigns",
              "agingBuckets");
    };
  }

  private static Map<String, Object> kpisFromSummary(Map<String, Object> summaryData) {
    Map<String, Object> kpis = new LinkedHashMap<>();
    kpis.put("openDeals", summaryData.getOrDefault("openDeals", 0));
    kpis.put("wonDeals", summaryData.getOrDefault("wonDeals", 0));
    kpis.put("lostDeals", summaryData.getOrDefault("lostDeals", 0));
    kpis.put("overdueTasks", summaryData.getOrDefault("overdueTasks", 0));
    kpis.put("openLeads", summaryData.getOrDefault("openLeads", 0));
    kpis.put("hotLeads", summaryData.getOrDefault("hotLeads", 0));
    BigDecimal pipelineAmount = BigDecimal.ZERO;
    Object funnel = summaryData.get("dealFunnel");
    if (funnel instanceof List<?> list) {
      for (Object row : list) {
        if (row instanceof Map<?, ?> m && m.get("amount") != null) {
          Object amt = m.get("amount");
          if (amt instanceof BigDecimal bd) {
            pipelineAmount = pipelineAmount.add(bd);
          } else {
            pipelineAmount = pipelineAmount.add(BigDecimal.valueOf(((Number) amt).doubleValue()));
          }
        }
      }
    }
    kpis.put("pipelineAmount", pipelineAmount);
    return kpis;
  }

  private static List<Map<String, Object>> funnelRows(List<Object[]> rows, String keyField) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object[] row : rows) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put(keyField, row[0]);
      m.put("count", ((Number) row[1]).longValue());
      out.add(m);
    }
    return out;
  }

  private static double avgCycleDays(List<CrmOpportunityEntity> closed, Instant now) {
    if (closed.isEmpty()) {
      return 0;
    }
    long total = 0;
    int n = 0;
    for (CrmOpportunityEntity o : closed) {
      Instant start = o.getCreatedAt();
      Instant end = o.getUpdatedAt() != null ? o.getUpdatedAt() : now;
      if (start == null) {
        continue;
      }
      total += Duration.between(start, end).toDays();
      n++;
    }
    return n == 0 ? 0 : Math.round((double) total / n * 10) / 10.0;
  }

  private static List<Map<String, Object>> reasonBreakdownFromAggregates(List<Object[]> aggregates) {
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Object[] row : aggregates) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("reasonCode", row[0]);
      m.put("count", ((Number) row[1]).longValue());
      BigDecimal amount =
          row[2] instanceof BigDecimal bd ? bd : BigDecimal.valueOf(((Number) row[2]).doubleValue());
      m.put("amount", amount);
      rows.add(m);
    }
    return rows;
  }

  private static void appendRows(StringBuilder sb, String section, String keyField, Object rows) {
    if (!(rows instanceof List<?> list)) {
      return;
    }
    for (Object row : list) {
      if (!(row instanceof Map<?, ?> m)) {
        continue;
      }
      sb.append(section)
          .append(',')
          .append(csv(m.get(keyField)))
          .append(',')
          .append(csv(m.get("count") != null ? m.get("count") : m.get("amount")))
          .append('\n');
    }
  }

  private static String csv(Object value) {
    if (value == null) {
      return "";
    }
    String s = String.valueOf(value);
    if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
      return '"' + s.replace("\"", "\"\"") + '"';
    }
    return s;
  }
}
