package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmCommissionEntryEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmCommissionRuleEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyRenewalEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmCommissionEntryRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmCommissionRuleRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRenewalRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Insurance commission rules + ledger (IV-3). D9: % of premium by product_type (+ optional insurer).
 * Does not touch retail ERP convert.
 */
@Service
public class CommissionService {

  private static final Set<String> ENTRY_STATUSES = Set.of("PENDING", "PAID", "CANCELLED");
  private static final Set<String> ACTIVE_ENTRY = Set.of("PENDING", "PAID");
  private static final BigDecimal HUNDRED = new BigDecimal("100");

  private final CrmCommissionRuleRepository ruleRepository;
  private final CrmCommissionEntryRepository entryRepository;
  private final CrmPolicyRepository policyRepository;
  private final CrmPolicyRenewalRepository renewalRepository;
  private final TimelineService timelineService;

  public CommissionService(
      CrmCommissionRuleRepository ruleRepository,
      CrmCommissionEntryRepository entryRepository,
      CrmPolicyRepository policyRepository,
      CrmPolicyRenewalRepository renewalRepository,
      TimelineService timelineService) {
    this.ruleRepository = ruleRepository;
    this.entryRepository = entryRepository;
    this.policyRepository = policyRepository;
    this.renewalRepository = renewalRepository;
    this.timelineService = timelineService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listRules() {
    String tenantId = TenantIds.require();
    return ruleRepository
        .findByTenantIdAndDeletedAtIsNullOrderByPriorityAscProductTypeAsc(tenantId)
        .stream()
        .map(CommissionService::ruleToMap)
        .toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> getRule(Long id) {
    return ruleToMap(requireRule(id));
  }

  @Transactional
  public Map<String, Object> createRule(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    CrmCommissionRuleEntity rule = new CrmCommissionRuleEntity();
    rule.setTenantId(tenantId);
    applyRuleFields(rule, body, true);
    rule = ruleRepository.save(rule);
    return ruleToMap(rule);
  }

  @Transactional
  public Map<String, Object> updateRule(Long id, Map<String, Object> body) {
    CrmCommissionRuleEntity rule = requireRule(id);
    applyRuleFields(rule, body, false);
    rule.touch();
    return ruleToMap(ruleRepository.save(rule));
  }

  @Transactional
  public Map<String, Object> softDeleteRule(Long id) {
    CrmCommissionRuleEntity rule = requireRule(id);
    rule.setActive(false);
    rule.softDelete();
    ruleRepository.save(rule);
    Map<String, Object> m = ruleToMap(rule);
    m.put("deleted", true);
    return m;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listEntries(String status, String agentUserId, Long policyId) {
    String tenantId = TenantIds.require();
    String normalizedStatus = blankToNull(status) == null ? null : normalizeEntryStatus(status);
    String agent = blankToNull(agentUserId);
    List<CrmCommissionEntryEntity> rows;
    if (policyId != null) {
      rows =
          entryRepository.findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, policyId);
    } else if (agent != null && normalizedStatus != null) {
      rows =
          entryRepository.findByTenantIdAndAgentUserIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, agent, normalizedStatus);
    } else if (agent != null) {
      rows =
          entryRepository.findByTenantIdAndAgentUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, agent);
    } else if (normalizedStatus != null) {
      rows =
          entryRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, normalizedStatus);
    } else {
      rows = entryRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId);
    }
    return rows.stream().map(CommissionService::entryToMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> getEntry(Long id) {
    return entryToMap(requireEntry(id));
  }

  @Transactional
  public Map<String, Object> markPaid(Long id, Map<String, Object> body) {
    CrmCommissionEntryEntity entry = requireEntry(id);
    if ("PAID".equals(entry.getStatus())) {
      return entryToMap(entry);
    }
    if (!"PENDING".equals(entry.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Only PENDING commission entries can be marked paid");
    }
    entry.setStatus("PAID");
    entry.setPaidAt(Instant.now());
    if (body != null && body.containsKey("paidAmount")) {
      BigDecimal paid = decimalOrNull(body.get("paidAmount"));
      if (paid != null) {
        entry.setAgentAmount(paid);
      }
    }
    entry.touch();
    entry = entryRepository.save(entry);
    timelineService.recordEvent(
        "POLICY",
        entry.getPolicyId(),
        "COMMISSION_PAID",
        "Commission marked paid",
        Map.of("entryId", entry.getId(), "agentAmount", entry.getAgentAmount()));
    return entryToMap(entry);
  }

  /**
   * Idempotent: create PENDING commission for an activated policy when a matching % rule exists.
   * Returns empty when skipped (no premium / no rule / already has PENDING|PAID).
   */
  @Transactional
  public Optional<Map<String, Object>> calcOnActivate(CrmPolicyEntity policy) {
    if (policy == null || policy.getId() == null) {
      return Optional.empty();
    }
    String tenantId = policy.getTenantId();
    Optional<CrmCommissionEntryEntity> existing =
        entryRepository.findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
            tenantId, policy.getId(), ACTIVE_ENTRY);
    if (existing.isPresent()) {
      return Optional.of(entryToMap(existing.get()));
    }
    if (policy.getPremiumAmount() == null
        || policy.getPremiumAmount().compareTo(BigDecimal.ZERO) <= 0) {
      return Optional.empty();
    }

    Optional<CrmCommissionRuleEntity> rule =
        resolveRule(tenantId, policy.getProductType(), policy.getInsurerCode());
    if (rule.isEmpty()) {
      timelineService.recordEvent(
          "POLICY",
          policy.getId(),
          "COMMISSION_SKIPPED",
          "No commission rule matched product/insurer",
          Map.of(
              "productType",
              policy.getProductType() == null ? "" : policy.getProductType(),
              "insurerCode",
              policy.getInsurerCode() == null ? "" : policy.getInsurerCode()));
      return Optional.empty();
    }

    CrmCommissionRuleEntity matched = rule.get();
    BigDecimal base = policy.getPremiumAmount();
    CrmCommissionEntryEntity entry = new CrmCommissionEntryEntity();
    entry.setTenantId(tenantId);
    entry.setPolicyId(policy.getId());
    entry.setAgentUserId(policy.getOwnerUserId());
    entry.setRuleId(matched.getId());
    entry.setBasePremium(base);
    entry.setAgentAmount(percentOf(base, matched.getAgentPct()));
    entry.setAdminAmount(percentOf(base, matched.getAdminPct()));
    entry.setCurrency(policy.getCurrency() == null ? "INR" : policy.getCurrency());
    entry.setStatus("PENDING");
    Map<String, Object> attrs = new LinkedHashMap<>();
    attrs.put("productType", policy.getProductType());
    attrs.put("insurerCode", policy.getInsurerCode());
    attrs.put("agentPct", matched.getAgentPct());
    attrs.put("adminPct", matched.getAdminPct());
    entry.setAttributes(attrs);

    try {
      entry = entryRepository.save(entry);
    } catch (DataIntegrityViolationException ex) {
      return entryRepository
          .findFirstByTenantIdAndPolicyIdAndStatusInAndDeletedAtIsNull(
              tenantId, policy.getId(), ACTIVE_ENTRY)
          .map(CommissionService::entryToMap);
    }

    timelineService.recordEvent(
        "POLICY",
        policy.getId(),
        "COMMISSION_CREATED",
        "Commission PENDING · agent "
            + entry.getAgentAmount()
            + " / admin "
            + entry.getAdminAmount(),
        Map.of("entryId", entry.getId(), "ruleId", matched.getId()));
    return Optional.of(entryToMap(entry));
  }

  @Transactional(readOnly = true)
  public Map<String, Object> insuranceSummary() {
    String tenantId = TenantIds.require();
    List<CrmPolicyEntity> policies =
        policyRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    long activePolicies = 0;
    BigDecimal premiumTotal = BigDecimal.ZERO;
    BigDecimal premiumActive = BigDecimal.ZERO;
    for (CrmPolicyEntity p : policies) {
      if ("ACTIVE".equals(p.getStatus())) {
        activePolicies++;
        if (p.getPremiumAmount() != null) {
          premiumActive = premiumActive.add(p.getPremiumAmount());
        }
      }
      if (p.getPremiumAmount() != null) {
        premiumTotal = premiumTotal.add(p.getPremiumAmount());
      }
    }

    List<CrmPolicyRenewalEntity> openRenewals =
        renewalRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAsc(
            tenantId, PolicyRenewalService.OPEN_STATUSES);
    LocalDate today = LocalDate.now();
    long overdue = 0;
    long due = 0;
    long upcoming = 0;
    for (CrmPolicyRenewalEntity r : openRenewals) {
      String bucket = PolicyRenewalService.deriveOpenStatus(r.getDueDate(), today);
      switch (bucket) {
        case "OVERDUE" -> overdue++;
        case "DUE" -> due++;
        default -> upcoming++;
      }
    }

    long pendingCount = entryRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "PENDING");
    long paidCount = entryRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "PAID");
    BigDecimal pendingAgent =
        Optional.ofNullable(entryRepository.sumAgentAmountByStatus(tenantId, "PENDING"))
            .orElse(BigDecimal.ZERO);
    BigDecimal paidAgent =
        Optional.ofNullable(entryRepository.sumAgentAmountByStatus(tenantId, "PAID"))
            .orElse(BigDecimal.ZERO);

    Map<String, Object> out = new LinkedHashMap<>();
    out.put(
        "policies",
        Map.of(
            "total",
            policies.size(),
            "active",
            activePolicies,
            "premiumTotal",
            premiumTotal,
            "premiumActive",
            premiumActive));
    out.put(
        "renewals",
        Map.of(
            "open", openRenewals.size(),
            "overdue", overdue,
            "due", due,
            "upcoming", upcoming));
    out.put(
        "commission",
        Map.of(
            "pendingCount", pendingCount,
            "paidCount", paidCount,
            "pendingAgentAmount", pendingAgent,
            "paidAgentAmount", paidAgent));
    return out;
  }

  /**
   * Resolve best rule: exact product+insurer, then product+null insurer, then null+null default.
   * Within a tier, lowest priority wins.
   */
  Optional<CrmCommissionRuleEntity> resolveRule(
      String tenantId, String productType, String insurerCode) {
    String product = blankToNull(productType);
    String insurer = blankToNull(insurerCode);
    List<CrmCommissionRuleEntity> active =
        ruleRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderByPriorityAscIdAsc(
            tenantId);
    if (active.isEmpty()) {
      return Optional.empty();
    }

    List<CrmCommissionRuleEntity> exact = new ArrayList<>();
    List<CrmCommissionRuleEntity> productOnly = new ArrayList<>();
    List<CrmCommissionRuleEntity> defaults = new ArrayList<>();
    for (CrmCommissionRuleEntity r : active) {
      String rp = blankToNull(r.getProductType());
      String ri = blankToNull(r.getInsurerCode());
      boolean productMatch = product != null && rp != null && product.equalsIgnoreCase(rp);
      boolean insurerMatch = insurer != null && ri != null && insurer.equalsIgnoreCase(ri);
      if (productMatch && insurerMatch) {
        exact.add(r);
      } else if (productMatch && ri == null) {
        productOnly.add(r);
      } else if (rp == null && ri == null) {
        defaults.add(r);
      }
    }

    Comparator<CrmCommissionRuleEntity> byPriority =
        Comparator.comparingInt(CrmCommissionRuleEntity::getPriority)
            .thenComparing(CrmCommissionRuleEntity::getId, Comparator.nullsLast(Long::compareTo));
    if (!exact.isEmpty()) {
      exact.sort(byPriority);
      return Optional.of(exact.get(0));
    }
    if (!productOnly.isEmpty()) {
      productOnly.sort(byPriority);
      return Optional.of(productOnly.get(0));
    }
    if (!defaults.isEmpty()) {
      defaults.sort(byPriority);
      return Optional.of(defaults.get(0));
    }
    return Optional.empty();
  }

  private void applyRuleFields(
      CrmCommissionRuleEntity rule, Map<String, Object> body, boolean creating) {
    if (body.containsKey("productType") || creating) {
      rule.setProductType(blankToNull(str(body.get("productType"))));
    }
    if (body.containsKey("insurerCode") || creating) {
      rule.setInsurerCode(blankToNull(str(body.get("insurerCode"))));
    }
    if (body.containsKey("agentPct") || creating) {
      BigDecimal pct = decimalReq(body, "agentPct");
      validatePct(pct, "agentPct");
      rule.setAgentPct(pct);
    }
    if (body.containsKey("adminPct") || creating) {
      BigDecimal pct =
          body.containsKey("adminPct") ? decimalOrNull(body.get("adminPct")) : BigDecimal.ZERO;
      if (pct == null) {
        pct = BigDecimal.ZERO;
      }
      validatePct(pct, "adminPct");
      rule.setAdminPct(pct);
    }
    if (body.containsKey("priority")) {
      rule.setPriority(intOr(body.get("priority"), 100));
    } else if (creating) {
      rule.setPriority(100);
    }
    if (body.containsKey("active")) {
      rule.setActive(Boolean.TRUE.equals(body.get("active")) || "true".equalsIgnoreCase(str(body.get("active"))));
    } else if (creating) {
      rule.setActive(true);
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      rule.setAttributes(copy);
    }
  }

  private CrmCommissionRuleEntity requireRule(Long id) {
    String tenantId = TenantIds.require();
    return ruleRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commission rule not found"));
  }

  private CrmCommissionEntryEntity requireEntry(Long id) {
    String tenantId = TenantIds.require();
    return entryRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Commission entry not found"));
  }

  static BigDecimal percentOf(BigDecimal base, BigDecimal pct) {
    if (base == null || pct == null) {
      return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
    return base.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
  }

  static Map<String, Object> ruleToMap(CrmCommissionRuleEntity r) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", r.getId());
    m.put("productType", r.getProductType());
    m.put("insurerCode", r.getInsurerCode());
    m.put("agentPct", r.getAgentPct());
    m.put("adminPct", r.getAdminPct());
    m.put("priority", r.getPriority());
    m.put("active", r.isActive());
    m.put("attributes", r.getAttributes() == null ? Map.of() : r.getAttributes());
    m.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().toString());
    m.put("updatedAt", r.getUpdatedAt() == null ? null : r.getUpdatedAt().toString());
    return m;
  }

  static Map<String, Object> entryToMap(CrmCommissionEntryEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("policyId", e.getPolicyId());
    m.put("agentUserId", e.getAgentUserId());
    m.put("ruleId", e.getRuleId());
    m.put("basePremium", e.getBasePremium());
    m.put("agentAmount", e.getAgentAmount());
    m.put("adminAmount", e.getAdminAmount());
    m.put("currency", e.getCurrency());
    m.put("status", e.getStatus());
    m.put("paidAt", e.getPaidAt() == null ? null : e.getPaidAt().toString());
    m.put("attributes", e.getAttributes() == null ? Map.of() : e.getAttributes());
    m.put("createdAt", e.getCreatedAt() == null ? null : e.getCreatedAt().toString());
    m.put("updatedAt", e.getUpdatedAt() == null ? null : e.getUpdatedAt().toString());
    return m;
  }

  private static void validatePct(BigDecimal pct, String field) {
    if (pct.compareTo(BigDecimal.ZERO) < 0 || pct.compareTo(HUNDRED) > 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must be between 0 and 100");
    }
  }

  private static String normalizeEntryStatus(String status) {
    String s = status.trim().toUpperCase(Locale.ROOT);
    if (!ENTRY_STATUSES.contains(s)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "status must be one of PENDING, PAID, CANCELLED");
    }
    return s;
  }

  private static BigDecimal decimalReq(Map<String, Object> body, String key) {
    BigDecimal v = decimalOrNull(body.get(key));
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " is required");
    }
    return v;
  }

  private static BigDecimal decimalOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof BigDecimal bd) {
      return bd;
    }
    if (raw instanceof Number n) {
      return BigDecimal.valueOf(n.doubleValue());
    }
    try {
      return new BigDecimal(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid decimal value");
    }
  }

  private static int intOr(Object raw, int fallback) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return fallback;
    }
    if (raw instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid integer value");
    }
  }

  private static String str(Object v) {
    return v == null ? null : String.valueOf(v);
  }

  private static String blankToNull(String v) {
    return v == null || v.isBlank() ? null : v.trim();
  }

}
