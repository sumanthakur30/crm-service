package com.shopmanagement.crmservice.web;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopmanagement.crmservice.entitlement.CrmEntitlementGuard;
import com.shopmanagement.crmservice.service.PolicyRenewalService;

/**
 * Insurance policy renewals (IV-2). Gated by FEATURE_CRM_INSURANCE. Does not alter retail ERP convert.
 */
@RestController
@RequestMapping("/api/v1/crm")
public class PolicyRenewalController {

  private final PolicyRenewalService renewalService;
  private final CrmEntitlementGuard entitlementGuard;

  public PolicyRenewalController(
      PolicyRenewalService renewalService, CrmEntitlementGuard entitlementGuard) {
    this.renewalService = renewalService;
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping("/policy-renewals")
  public List<Map<String, Object>> list(
      @RequestParam(required = false) String status,
      @RequestParam(required = false) Long policyId,
      @RequestParam(required = false) Boolean openOnly) {
    entitlementGuard.requireInsuranceAccess();
    return renewalService.list(status, policyId, openOnly);
  }

  @GetMapping("/policy-renewals/board")
  public Map<String, Object> board() {
    entitlementGuard.requireInsuranceAccess();
    return renewalService.board();
  }

  @GetMapping("/policy-renewals/{id}")
  public Map<String, Object> get(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return renewalService.get(id);
  }

  @PostMapping("/policy-renewals")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> create(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return renewalService.create(body);
  }

  @PostMapping("/policy-renewals/{id}/complete")
  public Map<String, Object> complete(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return renewalService.complete(id, body);
  }

  @PostMapping("/policies/{policyId}/ensure-renewal")
  public Map<String, Object> ensureForPolicy(@PathVariable Long policyId) {
    entitlementGuard.requireInsuranceAccess();
    return renewalService.ensureOpenForPolicy(policyId);
  }
}
