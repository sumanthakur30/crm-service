package com.shopmanagement.crmservice.web;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopmanagement.crmservice.entitlement.CrmEntitlementGuard;
import com.shopmanagement.crmservice.service.CommissionService;

/**
 * Insurance commission rules + ledger (IV-3). Gated by FEATURE_CRM_INSURANCE.
 */
@RestController
@RequestMapping("/api/v1/crm")
public class CommissionController {

  private final CommissionService commissionService;
  private final CrmEntitlementGuard entitlementGuard;

  public CommissionController(
      CommissionService commissionService, CrmEntitlementGuard entitlementGuard) {
    this.commissionService = commissionService;
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping("/commission-rules")
  public List<Map<String, Object>> listRules() {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.listRules();
  }

  @GetMapping("/commission-rules/{id}")
  public Map<String, Object> getRule(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.getRule(id);
  }

  @PostMapping("/commission-rules")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> createRule(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.createRule(body);
  }

  @PatchMapping("/commission-rules/{id}")
  public Map<String, Object> updateRule(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.updateRule(id, body);
  }

  @DeleteMapping("/commission-rules/{id}")
  public Map<String, Object> deleteRule(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.softDeleteRule(id);
  }

  @GetMapping("/commission-entries")
  public List<Map<String, Object>> listEntries(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String agentUserId,
      @RequestParam(required = false) Long policyId) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.listEntries(status, agentUserId, policyId);
  }

  @GetMapping("/commission-entries/{id}")
  public Map<String, Object> getEntry(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.getEntry(id);
  }

  @PostMapping("/commission-entries/{id}/mark-paid")
  public Map<String, Object> markPaid(
      @PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.markPaid(id, body == null ? Map.of() : body);
  }

  @GetMapping("/analytics/insurance-summary")
  public Map<String, Object> insuranceSummary() {
    entitlementGuard.requireInsuranceAccess();
    return commissionService.insuranceSummary();
  }
}
