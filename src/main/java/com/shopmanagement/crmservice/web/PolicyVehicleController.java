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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.shopmanagement.crmservice.entitlement.CrmEntitlementGuard;
import com.shopmanagement.crmservice.service.PolicyVehicleService;

/**
 * Policy vehicle schedule (individual + fleet). Nested under policies; FEATURE_CRM_INSURANCE.
 */
@RestController
@RequestMapping("/api/v1/crm/policies/{policyId}/vehicles")
public class PolicyVehicleController {

  private final PolicyVehicleService policyVehicleService;
  private final CrmEntitlementGuard entitlementGuard;

  public PolicyVehicleController(
      PolicyVehicleService policyVehicleService, CrmEntitlementGuard entitlementGuard) {
    this.policyVehicleService = policyVehicleService;
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping
  public List<Map<String, Object>> list(@PathVariable Long policyId) {
    entitlementGuard.requireInsuranceAccess();
    return policyVehicleService.listForPolicy(policyId);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> attach(
      @PathVariable Long policyId, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return policyVehicleService.attach(policyId, body);
  }

  @PatchMapping("/{linkId}")
  public Map<String, Object> update(
      @PathVariable Long policyId,
      @PathVariable Long linkId,
      @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return policyVehicleService.update(policyId, linkId, body);
  }

  @DeleteMapping("/{linkId}")
  public Map<String, Object> detach(@PathVariable Long policyId, @PathVariable Long linkId) {
    entitlementGuard.requireInsuranceAccess();
    return policyVehicleService.detach(policyId, linkId);
  }

  @PostMapping("/copy-from/{fromPolicyId}")
  public List<Map<String, Object>> copyFrom(
      @PathVariable Long policyId, @PathVariable Long fromPolicyId) {
    entitlementGuard.requireInsuranceAccess();
    return policyVehicleService.copySchedule(fromPolicyId, policyId);
  }
}
