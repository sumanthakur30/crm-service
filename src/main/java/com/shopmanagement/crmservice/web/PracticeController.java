package com.shopmanagement.crmservice.web;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shopmanagement.crmservice.entitlement.CrmEntitlementGuard;
import com.shopmanagement.crmservice.practice.PracticeEntityTypes;
import com.shopmanagement.crmservice.service.PracticeFirmService;

/**
 * CA/CS Practice Management Phase 1 — firm config, Client 360, dashboard, service categories.
 * Additive under /api/v1/crm/practice/**; does not alter retail shop paths.
 */
@RestController
@RequestMapping("/api/v1/crm/practice")
public class PracticeController {

  private final PracticeFirmService practiceFirmService;
  private final CrmEntitlementGuard entitlementGuard;

  public PracticeController(
      PracticeFirmService practiceFirmService, CrmEntitlementGuard entitlementGuard) {
    this.practiceFirmService = practiceFirmService;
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

  @GetMapping("/service-categories")
  public List<Map<String, Object>> serviceCategories() {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.listCategories();
  }

  @PostMapping("/service-categories/seed")
  public List<Map<String, Object>> seedServiceCategories() {
    entitlementGuard.requireCrmAccess();
    return practiceFirmService.seedDefaultCategories();
  }

  @GetMapping("/meta/entity-types")
  public Map<String, Object> entityTypes() {
    entitlementGuard.requireCrmAccess();
    return Map.of(
        "entityTypes", PracticeEntityTypes.ENTITY_TYPES.stream().sorted().toList(),
        "clientStatuses", PracticeEntityTypes.CLIENT_STATUSES.stream().sorted().toList());
  }
}
