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
import com.shopmanagement.crmservice.service.PolicyVehicleService;
import com.shopmanagement.crmservice.service.VehicleService;

/**
 * Motor vehicle register (Phase 1). Gated by FEATURE_CRM_INSURANCE. Additive to Accounts.
 */
@RestController
@RequestMapping("/api/v1/crm/vehicles")
public class VehicleController {

  private final VehicleService vehicleService;
  private final PolicyVehicleService policyVehicleService;
  private final CrmEntitlementGuard entitlementGuard;

  public VehicleController(
      VehicleService vehicleService,
      PolicyVehicleService policyVehicleService,
      CrmEntitlementGuard entitlementGuard) {
    this.vehicleService = vehicleService;
    this.policyVehicleService = policyVehicleService;
    this.entitlementGuard = entitlementGuard;
  }

  @GetMapping
  public List<Map<String, Object>> list(
      @RequestParam(required = false) Long accountId, @RequestParam(required = false) String q) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.list(accountId, q);
  }

  @GetMapping("/check-registration")
  public Map<String, Object> checkRegistration(
      @RequestParam String registration, @RequestParam(required = false) Long excludeId) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.checkRegistration(registration, excludeId);
  }

  @GetMapping("/{id}")
  public Map<String, Object> get(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.get(id);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> create(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.create(body);
  }

  @PatchMapping("/{id}")
  public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.update(id, body);
  }

  @DeleteMapping("/{id}")
  public Map<String, Object> delete(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.softDelete(id);
  }

  @GetMapping("/{id}/owners")
  public List<Map<String, Object>> listOwners(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.listOwners(id);
  }

  @PostMapping("/{id}/owners")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> addOwner(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.addOwner(id, body);
  }

  @PostMapping("/{id}/owners/{ownershipId}/end")
  public Map<String, Object> endOwner(
      @PathVariable Long id,
      @PathVariable Long ownershipId,
      @RequestBody(required = false) Map<String, Object> body) {
    entitlementGuard.requireInsuranceAccess();
    return vehicleService.endOwner(id, ownershipId, body == null ? Map.of() : body);
  }

  @GetMapping("/{id}/policies")
  public List<Map<String, Object>> listPolicies(@PathVariable Long id) {
    entitlementGuard.requireInsuranceAccess();
    return policyVehicleService.listForVehicle(id);
  }
}
