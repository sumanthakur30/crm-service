package com.shopmanagement.crmservice.web;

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
import com.shopmanagement.crmservice.service.PracticeCatalogueService;
import com.shopmanagement.crmservice.service.PracticeFirmService;
import com.shopmanagement.crmservice.service.PracticeProposalService;
import com.shopmanagement.crmservice.service.PracticeSubscriptionService;

/**
 * CA/CS Practice Management — firm config, Client 360, catalogue, subscriptions, proposals.
 * Additive under /api/v1/crm/practice/**; does not alter retail shop paths.
 */
@RestController
@RequestMapping("/api/v1/crm/practice")
public class PracticeController {

  private final PracticeFirmService practiceFirmService;
  private final PracticeCatalogueService catalogueService;
  private final PracticeSubscriptionService subscriptionService;
  private final PracticeProposalService proposalService;
  private final CrmEntitlementGuard entitlementGuard;

  public PracticeController(
      PracticeFirmService practiceFirmService,
      PracticeCatalogueService catalogueService,
      PracticeSubscriptionService subscriptionService,
      PracticeProposalService proposalService,
      CrmEntitlementGuard entitlementGuard) {
    this.practiceFirmService = practiceFirmService;
    this.catalogueService = catalogueService;
    this.subscriptionService = subscriptionService;
    this.proposalService = proposalService;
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
}
