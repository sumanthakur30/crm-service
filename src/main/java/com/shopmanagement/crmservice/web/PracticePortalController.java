package com.shopmanagement.crmservice.web;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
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
import com.shopmanagement.crmservice.service.PracticePortalService;

/**
 * Client portal API under /api/v1/crm/practice/portal/**. CLIENT users see only their linked
 * account. Staff manage portal-user links via /portal-users.
 */
@RestController
@RequestMapping("/api/v1/crm/practice")
public class PracticePortalController {

  private final PracticePortalService portalService;
  private final CrmEntitlementGuard entitlementGuard;

  public PracticePortalController(
      PracticePortalService portalService, CrmEntitlementGuard entitlementGuard) {
    this.portalService = portalService;
    this.entitlementGuard = entitlementGuard;
  }

  // —— Staff: link CLIENT users to firm clients ——

  @GetMapping("/portal-users")
  public List<Map<String, Object>> listPortalUsers(
      @RequestParam(required = false) Long accountId) {
    entitlementGuard.requireCrmAccess();
    return portalService.listPortalUsers(accountId);
  }

  @PostMapping("/portal-users")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> linkPortalUser(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return portalService.linkPortalUser(body);
  }

  @PatchMapping("/portal-users/{id}")
  public Map<String, Object> updatePortalUser(
      @PathVariable Long id, @RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return portalService.updatePortalUser(id, body);
  }

  @DeleteMapping("/portal-users/{id}")
  public Map<String, Object> unlinkPortalUser(@PathVariable Long id) {
    entitlementGuard.requireCrmAccess();
    return portalService.unlinkPortalUser(id);
  }

  // —— Client portal (own account only) ——

  @GetMapping("/portal/me")
  public Map<String, Object> portalMe() {
    entitlementGuard.requireCrmAccess();
    return portalService.me();
  }

  @GetMapping("/portal/invoices")
  public List<Map<String, Object>> portalInvoices() {
    entitlementGuard.requireCrmAccess();
    return portalService.myInvoices();
  }

  @GetMapping("/portal/payments")
  public List<Map<String, Object>> portalPayments() {
    entitlementGuard.requireCrmAccess();
    return portalService.myPayments();
  }

  @GetMapping("/portal/assignments")
  public List<Map<String, Object>> portalAssignments() {
    entitlementGuard.requireCrmAccess();
    return portalService.myAssignments();
  }

  @GetMapping("/portal/documents")
  public List<Map<String, Object>> portalDocuments() {
    entitlementGuard.requireCrmAccess();
    return portalService.myDocuments();
  }

  @GetMapping("/portal/document-requests")
  public List<Map<String, Object>> portalDocumentRequests() {
    entitlementGuard.requireCrmAccess();
    return portalService.myDocumentRequests();
  }

  @PostMapping("/portal/documents")
  @ResponseStatus(HttpStatus.CREATED)
  public Map<String, Object> portalUpload(@RequestBody Map<String, Object> body) {
    entitlementGuard.requireCrmAccess();
    return portalService.uploadDocument(body);
  }
}
