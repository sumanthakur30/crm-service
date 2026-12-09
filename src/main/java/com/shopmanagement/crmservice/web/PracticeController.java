package com.shopmanagement.crmservice.web;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.shopmanagement.crmservice.entitlement.CrmEntitlementGuard;
import com.shopmanagement.crmservice.practice.PracticeDocStatuses;
import com.shopmanagement.crmservice.practice.PracticeEntityTypes;
import com.shopmanagement.crmservice.practice.PracticeWorkflowStatuses;
import com.shopmanagement.crmservice.service.PracticeAiAssistantService;
import com.shopmanagement.crmservice.service.PracticeAssignmentService;
import com.shopmanagement.crmservice.service.PracticeAuditService;
import com.shopmanagement.crmservice.service.PracticeBranchService;
import com.shopmanagement.crmservice.service.PracticeCatalogueService;
import com.shopmanagement.crmservice.service.PracticeCommunicationService;
import com.shopmanagement.crmservice.service.PracticeComplianceService;
import com.shopmanagement.crmservice.service.PracticeDocumentRequestService;
import com.shopmanagement.crmservice.service.PracticeDocumentService;
import com.shopmanagement.crmservice.service.PracticeEmployeeService;
import com.shopmanagement.crmservice.service.PracticeExpenseService;
import com.shopmanagement.crmservice.service.PracticeFirmService;
import com.shopmanagement.crmservice.service.PracticeFinanceAuditService;
import com.shopmanagement.crmservice.service.PracticeIntegrationService;
import com.shopmanagement.crmservice.service.PracticeInvoiceService;
import com.shopmanagement.crmservice.service.PracticeMisService;
import com.shopmanagement.crmservice.service.PracticeNotificationService;
import com.shopmanagement.crmservice.service.PracticeProposalService;
import com.shopmanagement.crmservice.service.PracticeRecurringWorkService;
import com.shopmanagement.crmservice.service.PracticeReminderService;
import com.shopmanagement.crmservice.service.PracticeSubscriptionService;
import com.shopmanagement.crmservice.service.PracticeTaskService;
import com.shopmanagement.crmservice.service.PracticeTaxRateService;
import com.shopmanagement.crmservice.service.PracticeTimesheetService;

/**
 * CA/CS Practice Management — firm config, Client 360, catalogue, subscriptions, proposals,
 * assignments, tasks, compliance, documents, communications, notifications, finance, MIS, Phase 7
 * advanced (branches, AI propose/confirm, integrations). Additive under /api/v1/crm/practice/**;
 * does not alter retail shop paths. Portal routes live on PracticePortalController.
 */
@RestController
@RequestMapping("/api/v1/crm/practice")
public class PracticeController {

  private final PracticeFirmService practiceFirmService;
  private final PracticeCatalogueService catalogueService;
  private final PracticeSubscriptionService subscriptionService;
  private final PracticeProposalService proposalService;
  private final PracticeAssignmentService assignmentService;
  private final PracticeTaskService taskService;
  private final PracticeComplianceService complianceService;
  private final PracticeRecurringWorkService recurringWorkService;
  private final PracticeReminderService reminderService;
  private final PracticeDocumentService documentService;
  private final PracticeDocumentRequestService documentRequestService;
  private final PracticeCommunicationService communicationService;
  private final PracticeNotificationService notificationService;
  private final PracticeTaxRateService taxRateService;
  private final PracticeInvoiceService invoiceService;
  private final PracticeExpenseService expenseService;
  private final PracticeFinanceAuditService financeAuditService;
  private final PracticeEmployeeService employeeService;
  private final PracticeTimesheetService timesheetService;
  private final PracticeMisService misService;
  private final PracticeBranchService branchService;
  private final PracticeAiAssistantService aiAssistantService;
  private final PracticeIntegrationService integrationService;
  private final PracticeAuditService auditService;
  private final CrmEntitlementGuard entitlementGuard;

  public PracticeController(
      PracticeFirmService practiceFirmService,
      PracticeCatalogueService catalogueService,
      PracticeSubscriptionService subscriptionService,
      PracticeProposalService proposalService,
      PracticeAssignmentService assignmentService,
      PracticeTaskService taskService,
      PracticeComplianceService complianceService,
      PracticeRecurringWorkService recurringWorkService,
      PracticeReminderService reminderService,
      PracticeDocumentService documentService,
      PracticeDocumentRequestService documentRequestService,
      PracticeCommunicationService communicationService,
      PracticeNotificationService notificationService,
      PracticeTaxRateService taxRateService,
      PracticeInvoiceService invoiceService,
      PracticeExpenseService expenseService,
      PracticeFinanceAuditService financeAuditService,
      PracticeEmployeeService employeeService,
      PracticeTimesheetService timesheetService,
      PracticeMisService misService,
      PracticeBranchService branchService,
      PracticeAiAssistantService aiAssistantService,
      PracticeIntegrationService integrationService,
      PracticeAuditService auditService,
      CrmEntitlementGuard entitlementGuard) {
    this.practiceFirmService = practiceFirmService;
    this.catalogueService = catalogueService;
    this.subscriptionService = subscriptionService;
    this.proposalService = proposalService;
    this.assignmentService = assignmentService;
    this.taskService = taskService;
    this.complianceService = complianceService;
    this.recurringWorkService = recurringWorkService;
    this.reminderService = reminderService;
    this.documentService = documentService;
    this.documentRequestService = documentRequestService;
    this.communicationService = communicationService;
    this.notificationService = notificationService;
    this.taxRateService = taxRateService;
    this.invoiceService = invoiceService;
    this.expenseService = expenseService;
    this.financeAuditService = financeAuditService;
    this.employeeService = employeeService;
    this.timesheetService = timesheetService;
    this.misService = misService;
    this.branchService = branchService;
    this.aiAssistantService = aiAssistantService;
    this.integrationService = integrationService;
    this.auditService = auditService;
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping("/firm")
  public Map<String, Object> firm() {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.firmConfig();
  }

  @PatchMapping("/firm")
  public Map<String, Object> updateFirm(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.updateFirmProfile(body);
  }

  @PostMapping("/firm/ensure-defaults")
  public Map<String, Object> ensureFirmDefaults() {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.ensurePracticeFirmDefaults();
  }

  @GetMapping("/dashboard")
  public Map<String, Object> dashboard() {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.dashboard();
  }

  @GetMapping("/clients/{accountId}/360")
  public Map<String, Object> client360(@PathVariable Long accountId) {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.client360(accountId);
  }

  // —— Categories (A–F) ——

  @GetMapping("/service-categories")
  public List<Map<String, Object>> serviceCategories() {
    entitlementGuard.requireCrmAccess();
    return catalogueService.listCategories();
  }

  @PostMapping("/service-categories")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createCategory(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.createCategory(body);
  }

  @PatchMapping("/service-categories/{id}")
  public Map<String, Object> updateCategory(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.updateCategory(id, body);
  }

  @DeleteMapping("/service-categories/{id}")
  public Map<String, Object> deleteCategory(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.softDeleteCategory(id);
  }

  @PostMapping("/service-categories/seed")
  public List<Map<String, Object>> seedServiceCategories() {
    entitlementGuard.requireCrmAccess();
    return catalogueService.seedDefaultCategories();
  }

  // —— Catalogue services ——

  @GetMapping("/services")
  public List<Map<String, Object>> listServices(@RequestParam(required = false) Long categoryId) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.listItems(categoryId);
  }

  @GetMapping("/services/{id}")
  public Map<String, Object> getService(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.getItem(id);
  }

  @PostMapping("/services")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createService(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.createItem(body);
  }

  @PatchMapping("/services/{id}")
  public Map<String, Object> updateService(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.updateItem(id, body);
  }

  @DeleteMapping("/services/{id}")
  public Map<String, Object> deleteService(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return catalogueService.softDeleteItem(id);
  }

  @PostMapping("/services/seed")
  public List<Map<String, Object>> seedServices() {
    entitlementGuard.requireCrmAccess();
    return catalogueService.seedDefaultCatalogue();
  }

  @GetMapping("/catalogue")
  public Map<String, Object> catalogue() {
    entitlementGuard.requireCrmAccess();
    return catalogueService.catalogueSnapshot();
  }

  // —— Client subscriptions / retainership ——

  @GetMapping("/subscriptions")
  public List<Map<String, Object>> listSubscriptions(
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String status) {
    entitlementGuard.requireCrmAccess();
    return subscriptionService.list(accountId, status);
  }

  @GetMapping("/subscriptions/{id}")
  public Map<String, Object> getSubscription(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return subscriptionService.get(id);
  }

  @PostMapping("/subscriptions")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createSubscription(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return subscriptionService.create(body);
  }

  @PatchMapping("/subscriptions/{id}")
  public Map<String, Object> updateSubscription(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return subscriptionService.update(id, body);
  }

  @DeleteMapping("/subscriptions/{id}")
  public Map<String, Object> deleteSubscription(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return subscriptionService.softDelete(id);
  }

  // —— Proposals / engagement letters ——

  @GetMapping("/proposals")
  public List<Map<String, Object>> listProposals(
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) Long leadId,
      @RequestParam(required = false) String status) {
    entitlementGuard.requireCrmAccess();
    return proposalService.list(accountId, leadId, status);
  }

  @GetMapping("/proposals/{id}")
  public Map<String, Object> getProposal(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return proposalService.get(id);
  }

  @PostMapping("/proposals")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createProposal(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return proposalService.create(body);
  }

  @PatchMapping("/proposals/{id}")
  public Map<String, Object> updateProposal(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return proposalService.update(id, body);
  }

  @PostMapping("/proposals/{id}/revise")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> reviseProposal(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return proposalService.revise(id);
  }

  @PostMapping("/proposals/{id}/send")
  public Map<String, Object> sendProposal(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return proposalService.markSent(id);
  }

  @PostMapping("/proposals/{id}/reject")
  public Map<String, Object> rejectProposal(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return proposalService.reject(id);
  }

  @PostMapping("/proposals/{id}/accept")
  public Map<String, Object> acceptProposal(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return proposalService.accept(id, body == null ? Map.of() : body);
  }

  @GetMapping("/proposals/{id}/pdf")
  public ResponseEntity<byte[]> proposalPdf(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    byte[] bytes = proposalService.renderPdf(id);
    return ResponseEntity.ok()
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"practice-proposal-" + id + ".pdf\"")
        .contentType(MediaType.APPLICATION_PDF)
        .body(bytes);
  }

  @GetMapping(value = "/proposals/{id}/print", produces = MediaType.TEXT_HTML_VALUE)
  public ResponseEntity<String> proposalPrint(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return ResponseEntity.ok()
        .contentType(MediaType.TEXT_HTML)
        .body(proposalService.renderPrintHtml(id));
  }

  @GetMapping("/meta/entity-types")
  public Map<String, Object> entityTypes() {
    entitlementGuard.requireCrmAccess();
    return Map.of(
        "entityTypes", PracticeEntityTypes.ENTITY_TYPES.stream().sorted().toList(),
        "clientStatuses", PracticeEntityTypes.CLIENT_STATUSES.stream().sorted().toList());
  }

  @GetMapping("/meta/workflow-statuses")
  public Map<String, Object> workflowStatuses() {
    entitlementGuard.requireCrmAccess();
    return Map.of(
        "assignment", PracticeWorkflowStatuses.ASSIGNMENT.stream().sorted().toList(),
        "task", PracticeWorkflowStatuses.TASK.stream().sorted().toList(),
        "compliance", PracticeWorkflowStatuses.COMPLIANCE.stream().sorted().toList(),
        "reminder", PracticeWorkflowStatuses.REMINDER.stream().sorted().toList(),
        "documentRequest", PracticeDocStatuses.DOCUMENT_REQUEST.stream().sorted().toList(),
        "document", PracticeDocStatuses.DOCUMENT.stream().sorted().toList(),
        "communicationChannel", PracticeDocStatuses.COMM_CHANNEL.stream().sorted().toList(),
        "notificationEvent", PracticeDocStatuses.NOTIFICATION_EVENT.stream().sorted().toList(),
        "notificationStatus", PracticeDocStatuses.NOTIFICATION_STATUS.stream().sorted().toList());
  }

  // —— Assignments ——

  @GetMapping("/assignments")
  public List<Map<String, Object>> listAssignments(
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String assigneeUserId) {
    entitlementGuard.requireCrmAccess();
    return assignmentService.list(accountId, status, assigneeUserId);
  }

  @GetMapping("/assignments/{id}")
  public Map<String, Object> getAssignment(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return assignmentService.get(id);
  }

  @PostMapping("/assignments")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createAssignment(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return assignmentService.create(body);
  }

  @PatchMapping("/assignments/{id}")
  public Map<String, Object> updateAssignment(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return assignmentService.update(id, body);
  }

  @PostMapping("/assignments/{id}/mark-filed")
  public Map<String, Object> markAssignmentFiled(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return assignmentService.markFiled(id, body == null ? Map.of() : body);
  }

  @DeleteMapping("/assignments/{id}")
  public Map<String, Object> deleteAssignment(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return assignmentService.softDelete(id);
  }

  // —— Tasks ——

  @GetMapping("/tasks")
  public List<Map<String, Object>> listTasks(
      @RequestParam(required = false) Long assignmentId,
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String assigneeUserId) {
    entitlementGuard.requireCrmAccess();
    return taskService.list(assignmentId, accountId, status, assigneeUserId);
  }

  @GetMapping("/tasks/{id}")
  public Map<String, Object> getTask(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return taskService.get(id);
  }

  @PostMapping("/tasks")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createTask(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taskService.create(body);
  }

  @PatchMapping("/tasks/{id}")
  public Map<String, Object> updateTask(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taskService.update(id, body);
  }

  @PostMapping("/tasks/{id}/comments")
  public Map<String, Object> addTaskComment(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taskService.addComment(id, body == null ? Map.of() : body);
  }

  @PostMapping("/tasks/{id}/time")
  public Map<String, Object> logTaskTime(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taskService.logTime(id, body == null ? Map.of() : body);
  }

  @DeleteMapping("/tasks/{id}")
  public Map<String, Object> deleteTask(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return taskService.softDelete(id);
  }

  // —— Compliance master + calendar ——

  @GetMapping("/compliance-items")
  public List<Map<String, Object>> listComplianceItems(
      @RequestParam(required = false) Boolean activeOnly) {
    entitlementGuard.requireCrmAccess();
    return complianceService.list(activeOnly);
  }

  @GetMapping("/compliance-items/{id}")
  public Map<String, Object> getComplianceItem(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return complianceService.get(id);
  }

  @GetMapping("/compliance-items/{id}/history")
  public List<Map<String, Object>> complianceItemHistory(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return complianceService.history(id);
  }

  @PostMapping("/compliance-items")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createComplianceItem(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return complianceService.create(body);
  }

  @PatchMapping("/compliance-items/{id}")
  public Map<String, Object> updateComplianceItem(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return complianceService.update(id, body);
  }

  @DeleteMapping("/compliance-items/{id}")
  public Map<String, Object> deleteComplianceItem(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return complianceService.softDelete(id);
  }

  @PostMapping("/compliance-items/seed")
  public List<Map<String, Object>> seedComplianceItems() {
    entitlementGuard.requireCrmAccess();
    return complianceService.seedDefaults();
  }

  @GetMapping("/compliance/calendar")
  public Map<String, Object> complianceCalendar(
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String assigneeUserId) {
    entitlementGuard.requireCrmAccess();
    LocalDate fromDate = from == null || from.isBlank() ? null : LocalDate.parse(from.trim());
    LocalDate toDate = to == null || to.isBlank() ? null : LocalDate.parse(to.trim());
    return complianceService.calendar(fromDate, toDate, accountId, assigneeUserId);
  }

  // —— Recurring work engine ——

  @PostMapping("/recurring/generate")
  public Map<String, Object> generateRecurring(@RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return recurringWorkService.generate(body == null ? Map.of() : body);
  }

  // —— Reminders scaffolding ——

  @GetMapping("/reminders")
  public List<Map<String, Object>> listReminders(@RequestParam(required = false) String status) {
    entitlementGuard.requireCrmAccess();
    return reminderService.list(status);
  }

  @GetMapping("/reminders/{id}")
  public Map<String, Object> getReminder(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return reminderService.get(id);
  }

  @PostMapping("/reminders")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createReminder(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return reminderService.create(body);
  }

  @PatchMapping("/reminders/{id}")
  public Map<String, Object> updateReminder(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return reminderService.update(id, body);
  }

  @PostMapping("/reminders/{id}/dismiss")
  public Map<String, Object> dismissReminder(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return reminderService.dismiss(id);
  }

  @PostMapping("/reminders/process-due")
  public Map<String, Object> processDueReminders() {
    entitlementGuard.requireCrmAccess();
    return reminderService.processDue();
  }

  @DeleteMapping("/reminders/{id}")
  public Map<String, Object> deleteReminder(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return reminderService.softDelete(id);
  }

  // —— Document categories / folders / vault (Phase 4) ——

  @GetMapping("/document-categories")
  public List<Map<String, Object>> listDocumentCategories(
      @RequestParam(required = false) Boolean activeOnly) {
    entitlementGuard.requireCrmAccess();
    return documentService.listCategories(activeOnly);
  }

  @PostMapping("/document-categories")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createDocumentCategory(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return documentService.createCategory(body);
  }

  @PostMapping("/document-categories/seed")
  public List<Map<String, Object>> seedDocumentCategories() {
    entitlementGuard.requireCrmAccess();
    return documentService.seedCategories();
  }

  @GetMapping("/document-folders")
  public List<Map<String, Object>> listDocumentFolders(
      @RequestParam Long accountId, @RequestParam(required = false) String fiscalYear) {
    entitlementGuard.requireCrmAccess();
    return documentService.listFolders(accountId, fiscalYear);
  }

  @PostMapping("/document-folders")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createDocumentFolder(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return documentService.createFolder(body);
  }

  @PostMapping("/document-folders/ensure-fy")
  public Map<String, Object> ensureFyFolders(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    Long accountId =
        body.get("accountId") instanceof Number n
            ? n.longValue()
            : Long.parseLong(String.valueOf(body.get("accountId")));
    String fy = body.get("fiscalYear") == null ? null : String.valueOf(body.get("fiscalYear"));
    return documentService.ensureFyFolders(accountId, fy);
  }

  @GetMapping("/documents")
  public List<Map<String, Object>> listDocuments(
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) Long folderId,
      @RequestParam(required = false) Long documentRequestId) {
    entitlementGuard.requireCrmAccess();
    return documentService.listDocuments(accountId, folderId, documentRequestId);
  }

  @GetMapping("/documents/{id}")
  public Map<String, Object> getDocument(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return documentService.getDocument(id);
  }

  @GetMapping("/documents/{id}/versions")
  public List<Map<String, Object>> listDocumentVersions(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return documentService.listVersions(id);
  }

  @PostMapping("/documents")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> uploadDocumentJson(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return documentService.uploadJson(body);
  }

  @PostMapping(value = "/documents/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> uploadDocumentMultipart(
      @RequestParam Long accountId,
      @RequestPart("file") MultipartFile file,
      @RequestParam(required = false) Long folderId,
      @RequestParam(required = false) Long categoryId,
      @RequestParam(required = false) String title,
      @RequestParam(required = false) Long taskId,
      @RequestParam(required = false) Long assignmentId,
      @RequestParam(required = false) Long complianceItemId,
      @RequestParam(required = false) Long documentRequestId,
      @RequestParam(required = false) Long documentId,
      @RequestParam(required = false) String uploadedBy,
      @RequestParam(required = false) String changeNote,
      @RequestParam(required = false) String fiscalYear) {
    entitlementGuard.requireCrmAccess();
    return documentService.uploadMultipart(
        accountId,
        file,
        folderId,
        categoryId,
        title,
        taskId,
        assignmentId,
        complianceItemId,
        documentRequestId,
        documentId,
        uploadedBy,
        changeNote,
        fiscalYear);
  }

  @GetMapping("/documents/{id}/download")
  public ResponseEntity<byte[]> downloadDocument(
      @PathVariable Long id, @RequestParam(required = false) Integer version) {
    entitlementGuard.requireCrmAccess();
    Map<String, Object> meta = documentService.downloadMeta(id, version);
    byte[] bytes = documentService.downloadContent(id, version);
    String fileName = String.valueOf(meta.getOrDefault("fileName", "document-" + id));
    String contentType = String.valueOf(meta.getOrDefault("contentType", MediaType.APPLICATION_OCTET_STREAM_VALUE));
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
        .contentType(MediaType.parseMediaType(contentType))
        .body(bytes);
  }

  @GetMapping("/documents/{id}/preview")
  public ResponseEntity<byte[]> previewDocument(
      @PathVariable Long id, @RequestParam(required = false) Integer version) {
    entitlementGuard.requireCrmAccess();
    Map<String, Object> meta = documentService.downloadMeta(id, version);
    byte[] bytes = documentService.downloadContent(id, version);
    String contentType = String.valueOf(meta.getOrDefault("contentType", MediaType.APPLICATION_OCTET_STREAM_VALUE));
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
        .contentType(MediaType.parseMediaType(contentType))
        .body(bytes);
  }

  @PatchMapping("/documents/{id}")
  public Map<String, Object> updateDocument(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return documentService.updateDocument(id, body);
  }

  @DeleteMapping("/documents/{id}")
  public Map<String, Object> deleteDocument(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return documentService.softDelete(id);
  }

  // —— Document requests ——

  @GetMapping("/document-requests")
  public List<Map<String, Object>> listDocumentRequests(
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String status) {
    entitlementGuard.requireCrmAccess();
    return documentRequestService.list(accountId, status);
  }

  @GetMapping("/document-requests/{id}")
  public Map<String, Object> getDocumentRequest(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return documentRequestService.get(id);
  }

  @PostMapping("/document-requests")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createDocumentRequest(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return documentRequestService.create(body);
  }

  @PatchMapping("/document-requests/{id}")
  public Map<String, Object> updateDocumentRequest(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return documentRequestService.update(id, body);
  }

  @PostMapping("/document-requests/{id}/transition")
  public Map<String, Object> transitionDocumentRequest(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    String status = body == null ? null : String.valueOf(body.get("status"));
    return documentRequestService.transition(id, status, body == null ? Map.of() : body);
  }

  @DeleteMapping("/document-requests/{id}")
  public Map<String, Object> deleteDocumentRequest(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return documentRequestService.softDelete(id);
  }

  // —— Communication log ——

  @GetMapping("/communications")
  public List<Map<String, Object>> listCommunications(@RequestParam Long accountId) {
    entitlementGuard.requireCrmAccess();
    return communicationService.list(accountId);
  }

  @GetMapping("/communications/{id}")
  public Map<String, Object> getCommunication(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return communicationService.get(id);
  }

  @PostMapping("/communications")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createCommunication(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return communicationService.create(body);
  }

  @PatchMapping("/communications/{id}")
  public Map<String, Object> updateCommunication(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return communicationService.update(id, body);
  }

  @DeleteMapping("/communications/{id}")
  public Map<String, Object> deleteCommunication(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return communicationService.softDelete(id);
  }

  // —— In-app notifications ——

  @GetMapping("/notifications")
  public List<Map<String, Object>> listNotifications(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String recipientUserId) {
    entitlementGuard.requireCrmAccess();
    return notificationService.list(status, recipientUserId);
  }

  @GetMapping("/notifications/summary")
  public Map<String, Object> notificationSummary() {
    entitlementGuard.requireCrmAccess();
    return notificationService.summary();
  }

  @PostMapping("/notifications")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createNotification(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return notificationService.create(body);
  }

  @PostMapping("/notifications/{id}/read")
  public Map<String, Object> markNotificationRead(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return notificationService.markRead(id);
  }

  @PostMapping("/notifications/{id}/dismiss")
  public Map<String, Object> dismissNotification(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return notificationService.dismiss(id);
  }

  @DeleteMapping("/notifications/{id}")
  public Map<String, Object> deleteNotification(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return notificationService.softDelete(id);
  }

  // —— Phase 5 finance (tax rates, invoices, payments, notes, expenses, ageing) ——

  @GetMapping("/tax-rates")
  public List<Map<String, Object>> listTaxRates() {
    entitlementGuard.requireCrmAccess();
    return taxRateService.list();
  }

  @PostMapping("/tax-rates")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createTaxRate(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taxRateService.create(body);
  }

  @PatchMapping("/tax-rates/{id}")
  public Map<String, Object> updateTaxRate(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taxRateService.update(id, body);
  }

  @DeleteMapping("/tax-rates/{id}")
  public Map<String, Object> deleteTaxRate(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return taxRateService.softDelete(id);
  }

  @PostMapping("/tax-rates/seed")
  public List<Map<String, Object>> seedTaxRates() {
    entitlementGuard.requireCrmAccess();
    return taxRateService.seedDefaults();
  }

  @PostMapping("/tax/preview")
  public Map<String, Object> previewTax(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return taxRateService.previewTax(body == null ? Map.of() : body);
  }

  @GetMapping("/invoices")
  public List<Map<String, Object>> listInvoices(
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String status) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.list(accountId, status);
  }

  @GetMapping("/invoices/{id}")
  public Map<String, Object> getInvoice(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.get(id);
  }

  @PostMapping("/invoices")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createInvoice(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.create(body);
  }

  @PatchMapping("/invoices/{id}")
  public Map<String, Object> updateInvoice(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.updateDraft(id, body);
  }

  @PostMapping("/invoices/{id}/issue")
  public Map<String, Object> issueInvoice(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.issue(id);
  }

  @PostMapping("/invoices/{id}/cancel")
  public Map<String, Object> cancelInvoice(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.cancel(id, body == null ? Map.of() : body);
  }

  @PostMapping("/invoices/{id}/payments")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> recordInvoicePayment(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.recordPayment(id, body);
  }

  @PostMapping("/invoices/{id}/credit-notes")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createCreditNote(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.createCreditNote(id, body);
  }

  @GetMapping("/invoices/{id}/pdf")
  public ResponseEntity<byte[]> invoicePdf(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    byte[] pdf = invoiceService.pdf(id);
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"invoice-" + id + ".pdf\"")
        .contentType(MediaType.APPLICATION_PDF)
        .body(pdf);
  }

  @GetMapping(value = "/invoices/{id}/print", produces = MediaType.TEXT_HTML_VALUE)
  public String invoicePrint(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.printHtml(id);
  }

  @GetMapping("/invoices/{id}/audit")
  public List<Map<String, Object>> invoiceAudit(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return financeAuditService.list("INVOICE", id);
  }

  @GetMapping("/receivables/ageing")
  public Map<String, Object> receivablesAgeing() {
    entitlementGuard.requireCrmAccess();
    return invoiceService.ageing();
  }

  @GetMapping("/receivables/summary")
  public Map<String, Object> receivablesSummary() {
    entitlementGuard.requireCrmAccess();
    return invoiceService.receivablesSummary();
  }

  @GetMapping("/debit-notes")
  public List<Map<String, Object>> listDebitNotes(@RequestParam(required = false) Long accountId) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.listDebitNotes(accountId);
  }

  @PostMapping("/debit-notes")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createDebitNote(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return invoiceService.createDebitNote(body);
  }

  @GetMapping("/expense-categories")
  public List<Map<String, Object>> listExpenseCategories() {
    entitlementGuard.requireCrmAccess();
    return expenseService.listCategories();
  }

  @PostMapping("/expense-categories")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createExpenseCategory(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return expenseService.createCategory(body);
  }

  @PostMapping("/expense-categories/seed")
  public List<Map<String, Object>> seedExpenseCategories() {
    entitlementGuard.requireCrmAccess();
    return expenseService.seedCategories();
  }

  @GetMapping("/expenses")
  public List<Map<String, Object>> listExpenses() {
    entitlementGuard.requireCrmAccess();
    return expenseService.listExpenses();
  }

  @PostMapping("/expenses")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createExpense(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return expenseService.createExpense(body);
  }

  @DeleteMapping("/expenses/{id}")
  public Map<String, Object> deleteExpense(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return expenseService.softDeleteExpense(id);
  }

  // —— Phase 6 MIS: employees, timesheets, profitability, exceptions, briefing ——

  @GetMapping("/employees")
  public List<Map<String, Object>> listEmployees(
      @RequestParam(required = false) Boolean activeOnly,
      @RequestParam(required = false) Long branchId) {
    entitlementGuard.requireCrmAccess();
    return employeeService.list(activeOnly, branchId);
  }

  @GetMapping("/employees/workload")
  public List<Map<String, Object>> employeeWorkload() {
    entitlementGuard.requireCrmAccess();
    return employeeService.workload();
  }

  @PostMapping("/employees/suggest-assignee")
  public Map<String, Object> suggestAssignee(@RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return employeeService.suggestAssignee(body == null ? Map.of() : body);
  }

  @GetMapping("/employees/{id}")
  public Map<String, Object> getEmployee(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return employeeService.get(id);
  }

  @PostMapping("/employees")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createEmployee(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return employeeService.create(body);
  }

  @PatchMapping("/employees/{id}")
  public Map<String, Object> updateEmployee(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return employeeService.update(id, body);
  }

  @DeleteMapping("/employees/{id}")
  public Map<String, Object> deleteEmployee(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return employeeService.softDelete(id);
  }

  @GetMapping("/timesheets")
  public List<Map<String, Object>> listTimesheets(
      @RequestParam(required = false) Long employeeId,
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          LocalDate from,
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          LocalDate to) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.list(employeeId, accountId, status, from, to);
  }

  @GetMapping("/timesheets/{id}")
  public Map<String, Object> getTimesheet(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.get(id);
  }

  @PostMapping("/timesheets")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createTimesheet(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.create(body);
  }

  @PatchMapping("/timesheets/{id}")
  public Map<String, Object> updateTimesheet(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.update(id, body);
  }

  @PostMapping("/timesheets/{id}/submit")
  public Map<String, Object> submitTimesheet(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.submit(id);
  }

  @PostMapping("/timesheets/{id}/approve")
  public Map<String, Object> approveTimesheet(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.approve(id, body == null ? Map.of() : body);
  }

  @PostMapping("/timesheets/{id}/reject")
  public Map<String, Object> rejectTimesheet(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.reject(id, body == null ? Map.of() : body);
  }

  @DeleteMapping("/timesheets/{id}")
  public Map<String, Object> deleteTimesheet(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return timesheetService.softDelete(id);
  }

  @GetMapping("/mis/profitability")
  public Map<String, Object> profitability(
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          LocalDate from,
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          LocalDate to,
      @RequestParam(required = false) Long accountId) {
    entitlementGuard.requireCrmAccess();
    return misService.profitability(from, to, accountId);
  }

  @GetMapping("/mis/exceptions")
  public Map<String, Object> exceptions() {
    entitlementGuard.requireCrmAccess();
    return misService.exceptions();
  }

  @GetMapping("/mis/partner-briefing")
  public Map<String, Object> partnerBriefing() {
    entitlementGuard.requireCrmAccess();
    return misService.partnerBriefing();
  }

  @GetMapping(value = "/mis/export.csv", produces = "text/csv")
  public ResponseEntity<String> exportMisCsv(
      @RequestParam String report,
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          LocalDate from,
      @RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(
              iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
          LocalDate to) {
    entitlementGuard.requireCrmAccess();
    String csv = misService.exportCsv(report, from, to);
    String filename = "practice-" + report + ".csv";
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
        .contentType(new MediaType("text", "csv"))
        .body(csv);
  }

  // —— Phase 7: branches, AI propose/confirm, integrations, audit ——

  @GetMapping("/branches")
  public List<Map<String, Object>> listBranches(
      @RequestParam(required = false) Boolean activeOnly) {
    entitlementGuard.requireCrmAccess();
    return branchService.list(activeOnly);
  }

  @GetMapping("/branches/{id}")
  public Map<String, Object> getBranch(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return branchService.get(id);
  }

  @PostMapping("/branches")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createBranch(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return branchService.create(body);
  }

  @PatchMapping("/branches/{id}")
  public Map<String, Object> updateBranch(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return branchService.update(id, body);
  }

  @DeleteMapping("/branches/{id}")
  public Map<String, Object> deleteBranch(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return branchService.softDelete(id);
  }

  @PostMapping("/ai/search")
  public Map<String, Object> aiSearch(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.search(body);
  }

  @PostMapping("/ai/summarize")
  public Map<String, Object> aiSummarize(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.summarize(body);
  }

  @GetMapping("/ai/proposals")
  public List<Map<String, Object>> listAiProposals(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Long accountId) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.listProposals(status, accountId);
  }

  @GetMapping("/ai/proposals/{id}")
  public Map<String, Object> getAiProposal(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.getProposal(id);
  }

  @PostMapping("/ai/propose")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> aiPropose(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.propose(body);
  }

  @PostMapping("/ai/proposals/{id}/confirm")
  public Map<String, Object> aiConfirm(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.confirm(id, body == null ? Map.of() : body);
  }

  @PostMapping("/ai/proposals/{id}/reject")
  public Map<String, Object> aiReject(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return aiAssistantService.reject(id, body == null ? Map.of() : body);
  }

  @GetMapping("/integrations")
  public Map<String, Object> integrationsSummary() {
    entitlementGuard.requireCrmAccess();
    return integrationService.summary();
  }

  @GetMapping("/integrations/list")
  public List<Map<String, Object>> listIntegrations() {
    entitlementGuard.requireCrmAccess();
    return integrationService.listOrSeed();
  }

  @PutMapping("/integrations")
  public Map<String, Object> upsertIntegration(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return integrationService.upsert(body);
  }

  @GetMapping("/audit")
  public List<Map<String, Object>> listAudit(
      @RequestParam(required = false) String entityType,
      @RequestParam(required = false) Long entityId,
      @RequestParam(required = false) Integer limit) {
    entitlementGuard.requireCrmAccess();
    return auditService.list(entityType, entityId, limit);
  }
}
