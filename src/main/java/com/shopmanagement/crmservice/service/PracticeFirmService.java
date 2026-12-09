package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmWorkspaceEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmOpportunityRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTaskRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTeamMemberRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmWorkspaceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeClientSubscriptionRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeProposalRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceItemRepository;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeFirmService {

  private final CrmWorkspaceRepository workspaceRepository;
  private final CrmAccountRepository accountRepository;
  private final CrmLeadRepository leadRepository;
  private final CrmOpportunityRepository opportunityRepository;
  private final CrmTaskRepository taskRepository;
  private final CrmTeamMemberRepository teamMemberRepository;
  private final PracticeServiceCategoryRepository categoryRepository;
  private final PracticeServiceItemRepository itemRepository;
  private final PracticeClientSubscriptionRepository subscriptionRepository;
  private final PracticeProposalRepository proposalRepository;
  private final AccountContactService accountContactService;
  private final PracticeCatalogueService catalogueService;
  private final PracticeSubscriptionService subscriptionService;

  public PracticeFirmService(
      CrmWorkspaceRepository workspaceRepository,
      CrmAccountRepository accountRepository,
      CrmLeadRepository leadRepository,
      CrmOpportunityRepository opportunityRepository,
      CrmTaskRepository taskRepository,
      CrmTeamMemberRepository teamMemberRepository,
      PracticeServiceCategoryRepository categoryRepository,
      PracticeServiceItemRepository itemRepository,
      PracticeClientSubscriptionRepository subscriptionRepository,
      PracticeProposalRepository proposalRepository,
      AccountContactService accountContactService,
      PracticeCatalogueService catalogueService,
      PracticeSubscriptionService subscriptionService) {
    this.workspaceRepository = workspaceRepository;
    this.accountRepository = accountRepository;
    this.leadRepository = leadRepository;
    this.opportunityRepository = opportunityRepository;
    this.taskRepository = taskRepository;
    this.teamMemberRepository = teamMemberRepository;
    this.categoryRepository = categoryRepository;
    this.itemRepository = itemRepository;
    this.subscriptionRepository = subscriptionRepository;
    this.proposalRepository = proposalRepository;
    this.accountContactService = accountContactService;
    this.catalogueService = catalogueService;
    this.subscriptionService = subscriptionService;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> firmConfig() {
    String tenantId = TenantIds.require();
    CrmWorkspaceEntity ws =
        workspaceRepository
            .findByTenantIdAndDeletedAtIsNull(tenantId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workspace not bootstrapped"));
    Map<String, Object> settings =
        ws.getSettingsJson() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(ws.getSettingsJson());
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("workspaceId", ws.getId());
    out.put("tenantId", ws.getTenantId());
    out.put("name", ws.getName());
    out.put("templateCode", ws.getTemplateCode());
    out.put("timezone", ws.getTimezone());
    out.put("currency", ws.getCurrency());
    out.put("fiscalYearStartMonth", settings.getOrDefault("fiscalYearStartMonth", 4));
    out.put("country", settings.getOrDefault("country", "IN"));
    out.put("practiceEnabled", isPracticeTemplate(ws.getTemplateCode()));
    out.put("settings", settings);
    return out;
  }

  @Transactional
  public Map<String, Object> ensurePracticeFirmDefaults() {
    String tenantId = TenantIds.require();
    CrmWorkspaceEntity ws =
        workspaceRepository
            .findByTenantIdAndDeletedAtIsNull(tenantId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workspace not bootstrapped"));
    Map<String, Object> settings =
        ws.getSettingsJson() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(ws.getSettingsJson());
    boolean changed = false;
    if (!settings.containsKey("fiscalYearStartMonth")) {
      settings.put("fiscalYearStartMonth", 4);
      changed = true;
    }
    if (!settings.containsKey("country")) {
      settings.put("country", "IN");
      changed = true;
    }
    if (!settings.containsKey("practiceModule")) {
      settings.put("practiceModule", "CA_CS");
      changed = true;
    }
    if (changed) {
      ws.setSettingsJson(settings);
      ws.touch();
      workspaceRepository.save(ws);
    }
    catalogueService.seedDefaultCategories(tenantId);
    return firmConfig();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> dashboard() {
    String tenantId = TenantIds.require();
    CrmWorkspaceEntity ws =
        workspaceRepository.findByTenantIdAndDeletedAtIsNull(tenantId).orElse(null);

    long clientsTotal = accountRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
    long clientsActive =
        accountRepository.countByTenantIdAndClientStatusAndDeletedAtIsNull(tenantId, "ACTIVE");
    long clientsProspect =
        accountRepository.countByTenantIdAndClientStatusAndDeletedAtIsNull(tenantId, "PROSPECT");
    long openLeads = leadRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "OPEN");
    long qualifiedLeads =
        leadRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "QUALIFIED");
    long openDeals =
        opportunityRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "OPEN");
    long openTasks = taskRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "OPEN");
    long overdueTasks =
        taskRepository.countByTenantIdAndStatusAndDueAtBeforeAndDeletedAtIsNull(
            tenantId, "OPEN", Instant.now());
    long teamActive = teamMemberRepository.countByTenantIdAndActiveTrueAndDeletedAtIsNull(tenantId);
    long categories = categoryRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
    long catalogueServices = itemRepository.countByTenantIdAndDeletedAtIsNull(tenantId);
    long activeSubscriptions =
        subscriptionRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "ACTIVE");
    long openProposals =
        proposalRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "DRAFT")
            + proposalRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "SENT");

    Map<String, Object> business = new LinkedHashMap<>();
    business.put("teamActive", teamActive);
    business.put("serviceCategories", categories);
    business.put("catalogueServices", catalogueServices);
    business.put("activeSubscriptions", activeSubscriptions);
    business.put("openProposals", openProposals);
    business.put("openLeads", openLeads + qualifiedLeads);
    business.put("openEngagements", openDeals);
    business.put("live", true);

    Map<String, Object> client = new LinkedHashMap<>();
    client.put("total", clientsTotal);
    client.put("active", clientsActive);
    client.put("prospect", clientsProspect);
    client.put("live", true);

    Map<String, Object> work = new LinkedHashMap<>();
    work.put("openTasks", openTasks);
    work.put("overdueTasks", overdueTasks);
    work.put("openEngagements", openDeals);
    work.put("live", true);
    work.put("note", "Assignment depth arrives in Phase 3");

    Map<String, Object> compliance = new LinkedHashMap<>();
    compliance.put("dueThisWeek", null);
    compliance.put("overdue", null);
    compliance.put("live", false);
    compliance.put("phase", 3);
    compliance.put("placeholder", "Statutory calendar not seeded yet");

    Map<String, Object> financial = new LinkedHashMap<>();
    financial.put("invoicesDue", null);
    financial.put("collectionsMtd", null);
    financial.put("live", false);
    financial.put("phase", 5);
    financial.put("placeholder", "Practice GST invoices in Phase 5");

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("asOf", Instant.now().toString());
    out.put("templateCode", ws == null ? null : ws.getTemplateCode());
    out.put("practiceEnabled", ws != null && isPracticeTemplate(ws.getTemplateCode()));
    out.put("business", business);
    out.put("client", client);
    out.put("work", work);
    out.put("compliance", compliance);
    out.put("financial", financial);
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> client360(Long accountId) {
    String tenantId = TenantIds.require();
    Map<String, Object> summary = accountContactService.accountSummary(accountId);
    List<Map<String, Object>> subscriptions = subscriptionService.list(accountId, null);
    long subCount =
        subscriptionRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    Map<String, Object> tabs = new LinkedHashMap<>();
    tabs.put("overview", Map.of("available", true));
    tabs.put("contacts", Map.of("available", true, "count", ((List<?>) summary.get("contacts")).size()));
    tabs.put(
        "services",
        Map.of("available", true, "count", subCount, "phase", 2));
    tabs.put("work", Map.of("available", true, "phase", 3, "placeholder", true));
    tabs.put("compliance", Map.of("available", false, "phase", 3, "placeholder", true));
    tabs.put("finance", Map.of("available", false, "phase", 5, "placeholder", true));
    tabs.put("documents", Map.of("available", false, "phase", 4, "placeholder", true));
    Map<String, Object> out = new LinkedHashMap<>(summary);
    out.put("tabs", tabs);
    out.put("subscriptions", subscriptions);
    out.put("hub", "CLIENT_360");
    return out;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listCategories() {
    return catalogueService.listCategories();
  }

  @Transactional
  public List<Map<String, Object>> seedDefaultCategories() {
    return catalogueService.seedDefaultCategories();
  }

  static boolean isPracticeTemplate(String templateCode) {
    return templateCode != null
        && ("CA_CS_PRACTICE".equalsIgnoreCase(templateCode.trim())
            || "PROFESSIONAL".equalsIgnoreCase(templateCode.trim()));
  }
}
