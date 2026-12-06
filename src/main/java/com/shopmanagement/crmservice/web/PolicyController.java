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
import com.shopmanagement.crmservice.service.PolicyService;

/**
 * Insurance policy CRUD (IV-1). Gated by FEATURE_CRM_INSURANCE. Does not alter retail ERP convert.
 */
@RestController
@RequestMapping("/api/v1/crm/policies")
public class PolicyController {

  private final PolicyService policyService;
  private final CrmEntitlementGuard entitlementGuard;

  public PolicyController(PolicyService policyService, CrmEntitlementGuard entitlementGuard) {
    this.policyService = policyService;
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping
  public List<Map<String, Object>> list(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Long accountId,
      @RequestParam(required = false) String renewalWindow,
      @RequestParam(required = false) String q) {
    entitlementGuard.requireInsuranceAccess();
    return policyService.list(status, accountId, renewalWindow, q);
  }

  @GetMapping("/{id}")
  public Map<String, Object> get(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return policyService.get(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> create(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return policyService.create(body);
  }

  @PatchMapping("/{id}")
  public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return policyService.update(id, body);
  }

  @PostMapping("/{id}/activate")
  public Map<String, Object> activate(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return policyService.activate(id);
  }

  @DeleteMapping("/{id}")
  public Map<String, Object> delete(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return policyService.softDelete(id);
  }
}
