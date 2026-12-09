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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopmanagement.crmservice.entitlement.CrmEntitlementGuard;
import com.shopmanagement.crmservice.practice.PracticeEntityTypes;
import com.shopmanagement.crmservice.practice.PracticeWorkflowStatuses;
import com.shopmanagement.crmservice.service.PracticeAssignmentService;
import com.shopmanagement.crmservice.service.PracticeCatalogueService;
import com.shopmanagement.crmservice.service.PracticeComplianceService;
import com.shopmanagement.crmservice.service.PracticeFirmService;
import com.shopmanagement.crmservice.service.PracticeProposalService;
import com.shopmanagement.crmservice.service.PracticeRecurringWorkService;
import com.shopmanagement.crmservice.service.PracticeReminderService;
import com.shopmanagement.crmservice.service.PracticeSubscriptionService;
import com.shopmanagement.crmservice.service.PracticeTaskService;

/**
 * CA/CS Practice Management — firm config, Client 360, catalogue, subscriptions, proposals,
 * assignments, tasks, compliance calendar, recurring engine (Phase 1–3).
 * Additive under /api/v1/crm/practice/**; does not alter retail shop paths.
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
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping("/firm")
  public Map<String, Object> firm() {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.firmConfig();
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
        "reminder", PracticeWorkflowStatuses.REMINDER.stream().sorted().toList());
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
}
