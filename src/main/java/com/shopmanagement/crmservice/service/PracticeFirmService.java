package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.time.LocalDate;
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
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeClientSubscriptionRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeCommunicationLogRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeComplianceItemRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentRequestRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeEmployeeRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeInvoiceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeNotificationRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeProposalRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceItemRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTaskRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTimesheetRepository;
import com.shopmanagement.crmservice.practice.PracticeMisStatuses;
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
  private final PracticeAssignmentRepository assignmentRepository;
  private final PracticeTaskRepository practiceTaskRepository;
  private final PracticeComplianceItemRepository complianceItemRepository;
  private final PracticeDocumentRepository documentRepository;
  private final PracticeDocumentRequestRepository documentRequestRepository;
  private final PracticeCommunicationLogRepository communicationLogRepository;
  private final PracticeNotificationRepository notificationRepository;
  private final AccountContactService accountContactService;
  private final PracticeCatalogueService catalogueService;
  private final PracticeSubscriptionService subscriptionService;
  private final PracticeAssignmentService assignmentService;
  private final PracticeDocumentService documentService;
  private final PracticeDocumentRequestService documentRequestService;
  private final PracticeCommunicationService communicationService;
  private final PracticeInvoiceService invoiceService;
  private final PracticeExpenseService expenseService;
  private final PracticeInvoiceRepository invoiceRepository;
  private final PracticeEmployeeRepository employeeRepository;
  private final PracticeTimesheetRepository timesheetRepository;
  private final PracticeMisService misService;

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
      PracticeAssignmentRepository assignmentRepository,
      PracticeTaskRepository practiceTaskRepository,
      PracticeComplianceItemRepository complianceItemRepository,
      PracticeDocumentRepository documentRepository,
      PracticeDocumentRequestRepository documentRequestRepository,
      PracticeCommunicationLogRepository communicationLogRepository,
      PracticeNotificationRepository notificationRepository,
      AccountContactService accountContactService,
      PracticeCatalogueService catalogueService,
      PracticeSubscriptionService subscriptionService,
      PracticeAssignmentService assignmentService,
      PracticeDocumentService documentService,
      PracticeDocumentRequestService documentRequestService,
      PracticeCommunicationService communicationService,
      PracticeInvoiceService invoiceService,
      PracticeExpenseService expenseService,
      PracticeInvoiceRepository invoiceRepository,
      PracticeEmployeeRepository employeeRepository,
      PracticeTimesheetRepository timesheetRepository,
      PracticeMisService misService) {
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
    this.assignmentRepository = assignmentRepository;
    this.practiceTaskRepository = practiceTaskRepository;
    this.complianceItemRepository = complianceItemRepository;
    this.documentRepository = documentRepository;
    this.documentRequestRepository = documentRequestRepository;
    this.communicationLogRepository = communicationLogRepository;
    this.notificationRepository = notificationRepository;
    this.accountContactService = accountContactService;
    this.catalogueService = catalogueService;
    this.subscriptionService = subscriptionService;
    this.assignmentService = assignmentService;
    this.documentService = documentService;
    this.documentRequestService = documentRequestService;
    this.communicationService = communicationService;
    this.invoiceService = invoiceService;
    this.expenseService = expenseService;
    this.invoiceRepository = invoiceRepository;
    this.employeeRepository = employeeRepository;
    this.timesheetRepository = timesheetRepository;
    this.misService = misService;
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
    out.put("defaultCostRatePerHour", settings.getOrDefault("defaultCostRatePerHour", 500));
    out.put("practiceEnabled", isPracticeTemplate(ws.getTemplateCode()));
    // Letterhead / tax invoice fields (settingsJson — no schema migration).
    out.put("legalName", settings.getOrDefault("legalName", ws.getName()));
    out.put("firmGstin", firstSetting(settings, "firmGstin", "gstin"));
    out.put("firmPan", firstSetting(settings, "firmPan", "pan"));
    out.put("firmStateCode", firstSetting(settings, "firmStateCode", "stateCode"));
    out.put("firmAddress", settings.get("firmAddress"));
    out.put("addressLine1", settings.get("addressLine1"));
    out.put("addressLine2", settings.get("addressLine2"));
    out.put("city", settings.get("city"));
    out.put("pincode", settings.get("pincode"));
    out.put("firmPhone", firstSetting(settings, "firmPhone", "phone"));
    out.put("firmEmail", firstSetting(settings, "firmEmail", "email"));
    out.put("logoUrl", firstSetting(settings, "logoUrl", "logo"));
    out.put("bankName", settings.get("bankName"));
    out.put("bankAccountName", settings.get("bankAccountName"));
    out.put("bankAccountNumber", firstSetting(settings, "bankAccountNumber", "bankAccount"));
    out.put("bankIfsc", settings.get("bankIfsc"));
    out.put("bankUpi", settings.get("bankUpi"));
    out.put("invoiceFooter", firstSetting(settings, "invoiceFooter", "terms"));
    out.put("signatureLabel", firstSetting(settings, "signatureLabel", "authorisedSignatory"));
    out.put("settings", settings);
    return out;
  }

  /**
   * Patch firm letterhead into workspace name + settingsJson. Backward compatible — unknown keys
   * are ignored; existing settings keys are preserved.
   */
  @Transactional
  public Map<String, Object> updateFirmProfile(Map<String, Object> body) {
    if (body == null || body.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "body required");
    }
    String tenantId = TenantIds.require();
    CrmWorkspaceEntity ws =
        workspaceRepository
            .findByTenantIdAndDeletedAtIsNull(tenantId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workspace not bootstrapped"));
    Map<String, Object> settings =
        ws.getSettingsJson() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(ws.getSettingsJson());
    String name = str(body.get("name"));
    if (name == null) {
      name = str(body.get("legalName"));
    }
    if (name != null && !name.isBlank()) {
      ws.setName(name.trim());
      settings.put("legalName", name.trim());
    }
    putSetting(settings, body, "legalName");
    putSetting(settings, body, "firmGstin", "gstin");
    putSetting(settings, body, "gstin");
    putSetting(settings, body, "firmPan", "pan");
    putSetting(settings, body, "pan");
    putSetting(settings, body, "firmStateCode", "stateCode");
    putSetting(settings, body, "stateCode");
    putSetting(settings, body, "firmAddress");
    putSetting(settings, body, "addressLine1");
    putSetting(settings, body, "addressLine2");
    putSetting(settings, body, "city");
    putSetting(settings, body, "pincode");
    putSetting(settings, body, "firmPhone", "phone");
    putSetting(settings, body, "phone");
    putSetting(settings, body, "firmEmail", "email");
    putSetting(settings, body, "email");
    putSetting(settings, body, "logoUrl", "logo");
    putSetting(settings, body, "bankName");
    putSetting(settings, body, "bankAccountName");
    putSetting(settings, body, "bankAccountNumber", "bankAccount");
    putSetting(settings, body, "bankIfsc");
    putSetting(settings, body, "bankUpi");
    putSetting(settings, body, "invoiceFooter", "terms");
    putSetting(settings, body, "signatureLabel", "authorisedSignatory");
    if (body.get("fiscalYearStartMonth") != null) {
      settings.put("fiscalYearStartMonth", body.get("fiscalYearStartMonth"));
    }
    if (body.get("defaultCostRatePerHour") != null) {
      settings.put("defaultCostRatePerHour", body.get("defaultCostRatePerHour"));
    }
    ws.setSettingsJson(settings);
    ws.touch();
    workspaceRepository.save(ws);
    return firmConfig();
  }

  private static Object firstSetting(Map<String, Object> settings, String... keys) {
    for (String key : keys) {
      Object v = settings.get(key);
      if (v != null && !String.valueOf(v).isBlank()) {
        return v;
      }
    }
    return null;
  }

  private static void putSetting(Map<String, Object> settings, Map<String, Object> body, String... keys) {
    for (String key : keys) {
      if (!body.containsKey(key)) {
        continue;
      }
      Object v = body.get(key);
      if (v == null || String.valueOf(v).isBlank()) {
        settings.remove(key);
      } else {
        settings.put(key, String.valueOf(v).trim());
      }
      return;
    }
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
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
    if (!settings.containsKey("defaultCostRatePerHour")) {
      settings.put("defaultCostRatePerHour", 500);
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
    List<String> closedAssignment = List.of("COMPLETED", "CANCELLED");
    List<String> closedPracticeTasks = List.of("COMPLETED", "CANCELLED");
    long openAssignments =
        assignmentRepository.countByTenantIdAndDeletedAtIsNullAndStatusNotIn(
            tenantId, closedAssignment);
    long openPracticeTasks =
        practiceTaskRepository.countByTenantIdAndDeletedAtIsNullAndStatusNotIn(
            tenantId, closedPracticeTasks);
    LocalDate today = LocalDate.now();
    long overdueAssignments =
        assignmentRepository.countByTenantIdAndDueDateBeforeAndDeletedAtIsNullAndStatusNotIn(
            tenantId, today, closedAssignment);
    long dueThisWeek =
        assignmentRepository.countByTenantIdAndDueDateBetweenAndDeletedAtIsNullAndStatusNotIn(
            tenantId, today, today.plusDays(7), closedAssignment);
    long complianceMasters = complianceItemRepository.countByTenantIdAndActiveTrueAndDeletedAtIsNull(tenantId);
    long filedConfirmed =
        assignmentRepository.countByTenantIdAndComplianceStatusAndDeletedAtIsNull(tenantId, "FILED");

    long employeesActive = employeeRepository.countByTenantIdAndActiveTrueAndDeletedAtIsNull(tenantId);
    LocalDate monthStart = today.withDayOfMonth(1);
    java.math.BigDecimal hoursMtd =
        timesheetRepository.sumHoursInPeriod(
            tenantId, PracticeMisStatuses.COST_COUNTED, monthStart, today);
    if (hoursMtd == null) {
      hoursMtd = java.math.BigDecimal.ZERO;
    }
    long timesheetsPending =
        timesheetRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "SUBMITTED");
    Map<String, Object> exceptions = misService.exceptions();
    @SuppressWarnings("unchecked")
    Map<String, Object> exceptionCounts =
        exceptions.get("counts") instanceof Map<?, ?> m
            ? (Map<String, Object>) m
            : Map.of();

    Map<String, Object> business = new LinkedHashMap<>();
    business.put("teamActive", employeesActive > 0 ? employeesActive : teamActive);
    business.put("crmTeamActive", teamActive);
    business.put("employeesActive", employeesActive);
    business.put("serviceCategories", categories);
    business.put("catalogueServices", catalogueServices);
    business.put("activeSubscriptions", activeSubscriptions);
    business.put("openProposals", openProposals);
    business.put("openLeads", openLeads + qualifiedLeads);
    business.put("openEngagements", openDeals);
    business.put("timesheetsPendingApproval", timesheetsPending);
    business.put("live", true);
    business.put("phase", 6);

    Map<String, Object> client = new LinkedHashMap<>();
    client.put("total", clientsTotal);
    client.put("active", clientsActive);
    client.put("prospect", clientsProspect);
    client.put("exceptionsTotal", exceptionCounts.getOrDefault("total", 0));
    client.put("live", true);
    client.put("phase", 6);

    Map<String, Object> work = new LinkedHashMap<>();
    work.put("openTasks", openPracticeTasks > 0 ? openPracticeTasks : openTasks);
    work.put("overdueTasks", overdueAssignments > 0 ? overdueAssignments : overdueTasks);
    work.put("openAssignments", openAssignments);
    work.put("openPracticeTasks", openPracticeTasks);
    work.put("openEngagements", openDeals);
    work.put("crmSlaOpenTasks", openTasks);
    work.put("approvedHoursMtd", hoursMtd);
    work.put("overduePracticeTasks", exceptionCounts.getOrDefault("overdueTasks", 0));
    work.put("live", true);
    work.put("phase", 6);

    Map<String, Object> compliance = new LinkedHashMap<>();
    compliance.put("dueThisWeek", dueThisWeek);
    compliance.put("overdue", overdueAssignments);
    compliance.put("masterItems", complianceMasters);
    compliance.put("filed", filedConfirmed);
    compliance.put("risks", exceptionCounts.getOrDefault("complianceRisks", 0));
    compliance.put("missingDocs", exceptionCounts.getOrDefault("missingDocs", 0));
    compliance.put("live", true);
    compliance.put("phase", 6);

    Map<String, Object> financial = new LinkedHashMap<>(invoiceService.receivablesSummary());
    financial.put("expensesMtd", expenseService.expensesMtd());
    financial.put("unpaidInvoices", exceptionCounts.getOrDefault("unpaidInvoices", 0));
    financial.put("approvedHoursMtd", hoursMtd);
    financial.put("live", true);
    financial.put("phase", 6);

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("asOf", Instant.now().toString());
    out.put("templateCode", ws == null ? null : ws.getTemplateCode());
    out.put("practiceEnabled", ws != null && isPracticeTemplate(ws.getTemplateCode()));
    out.put("business", business);
    out.put("client", client);
    out.put("work", work);
    out.put("compliance", compliance);
    out.put("financial", financial);
    out.put("exceptions", exceptionCounts);
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> client360(Long accountId) {
    String tenantId = TenantIds.require();
    Map<String, Object> summary = accountContactService.accountSummary(accountId);
    List<Map<String, Object>> subscriptions = subscriptionService.list(accountId, null);
    List<Map<String, Object>> assignments = assignmentService.list(accountId, null, null);
    List<Map<String, Object>> documents = documentService.listDocuments(accountId, null, null);
    List<Map<String, Object>> documentRequests = documentRequestService.list(accountId, null);
    List<Map<String, Object>> communications = communicationService.list(accountId);
    List<Map<String, Object>> invoices = invoiceService.list(accountId, null);
    long subCount =
        subscriptionRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    long assignmentCount =
        assignmentRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    long practiceTaskCount =
        practiceTaskRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    long documentCount =
        documentRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    long requestCount =
        documentRequestRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    long commCount =
        communicationLogRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    long unreadNotifications =
        notificationRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "UNREAD");
    long invoiceCount =
        invoiceRepository.countByTenantIdAndAccountIdAndDeletedAtIsNull(tenantId, accountId);
    Map<String, Object> tabs = new LinkedHashMap<>();
    tabs.put("overview", Map.of("available", true));
    tabs.put("contacts", Map.of("available", true, "count", ((List<?>) summary.get("contacts")).size()));
    tabs.put(
        "services",
        Map.of("available", true, "count", subCount, "phase", 2));
    tabs.put(
        "work",
        Map.of(
            "available",
            true,
            "phase",
            3,
            "assignmentCount",
            assignmentCount,
            "taskCount",
            practiceTaskCount));
    tabs.put(
        "compliance",
        Map.of("available", true, "phase", 3, "assignmentCount", assignmentCount));
    tabs.put("finance", Map.of("available", true, "phase", 5, "invoiceCount", invoiceCount));
    tabs.put(
        "documents",
        Map.of(
            "available",
            true,
            "phase",
            4,
            "documentCount",
            documentCount,
            "requestCount",
            requestCount));
    tabs.put(
        "communications",
        Map.of("available", true, "phase", 4, "count", commCount));
    Map<String, Object> out = new LinkedHashMap<>(summary);
    out.put("tabs", tabs);
    out.put("subscriptions", subscriptions);
    out.put("assignments", assignments);
    out.put("documents", documents);
    out.put("documentRequests", documentRequests);
    out.put("communications", communications);
    out.put("invoices", invoices);
    out.put("notificationsUnread", unreadNotifications);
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
