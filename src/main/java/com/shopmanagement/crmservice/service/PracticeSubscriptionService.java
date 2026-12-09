package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeClientSubscriptionEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeServiceItemEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeClientSubscriptionRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceItemRepository;
import com.shopmanagement.crmservice.practice.PracticeFeeFrequencies;
import com.shopmanagement.crmservice.support.TenantIds;

/** Client Master ↔ service catalogue subscriptions / retainership (Phase 2). */
@Service
public class PracticeSubscriptionService {

  private static final Set<String> STATUSES = Set.of("ACTIVE", "PAUSED", "ENDED");

  private final PracticeClientSubscriptionRepository subscriptionRepository;
  private final PracticeServiceItemRepository itemRepository;
  private final PracticeServiceCategoryRepository categoryRepository;
  private final CrmAccountRepository accountRepository;
  private final TimelineService timelineService;

  public PracticeSubscriptionService(
      PracticeClientSubscriptionRepository subscriptionRepository,
      PracticeServiceItemRepository itemRepository,
      PracticeServiceCategoryRepository categoryRepository,
      CrmAccountRepository accountRepository,
      TimelineService timelineService) {
    this.subscriptionRepository = subscriptionRepository;
    this.itemRepository = itemRepository;
    this.categoryRepository = categoryRepository;
    this.accountRepository = accountRepository;
    this.timelineService = timelineService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId, String status) {
    String tenantId = TenantIds.require();
    String normalized = blankToNull(status) == null ? null : normalizeStatus(status);
    List<PracticeClientSubscriptionEntity> rows;
    if (accountId != null) {
      rows =
          subscriptionRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId);
      if (normalized != null) {
        rows = rows.stream().filter(r -> normalized.equals(r.getStatus())).toList();
      }
    } else if (normalized != null) {
      rows =
          subscriptionRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, normalized);
    } else {
      rows = subscriptionRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    }
    return rows.stream().map(PracticeSubscriptionService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = requireAccountId(body.get("accountId"));
    ensureAccount(accountId);

    PracticeClientSubscriptionEntity sub = new PracticeClientSubscriptionEntity();
    sub.setTenantId(tenantId);
    sub.setAccountId(accountId);
    applyCatalogueRefs(sub, body, true);
    applyMutable(sub, body, true);
    PracticeClientSubscriptionEntity saved = subscriptionRepository.save(sub);
    timelineService.recordEvent(
        "ACCOUNT",
        accountId,
        "PRACTICE_SUBSCRIPTION_CREATED",
        "Subscribed: " + saved.getServiceName(),
        Map.of("subscriptionId", saved.getId(), "feeAmount", saved.getFeeAmount()));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeClientSubscriptionEntity sub = require(id);
    if (body.containsKey("accountId") && body.get("accountId") != null) {
      Long accountId = requireAccountId(body.get("accountId"));
      ensureAccount(accountId);
      sub.setAccountId(accountId);
    }
    applyCatalogueRefs(sub, body, false);
    applyMutable(sub, body, false);
    sub.touch();
    return toMap(subscriptionRepository.save(sub));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeClientSubscriptionEntity sub = require(id);
    sub.softDelete();
    subscriptionRepository.save(sub);
    return Map.of("id", id, "deleted", true);
  }

  /** Used when accepting a proposal — creates ACTIVE subscriptions from proposal lines. */
  @Transactional
  public List<Map<String, Object>> createFromProposalLines(
      Long accountId, Long proposalId, List<Map<String, Object>> lines) {
    if (accountId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "accountId required to assign proposal services");
    }
    ensureAccount(accountId);
    String tenantId = TenantIds.require();
    List<Map<String, Object>> created = new java.util.ArrayList<>();
    if (lines == null) {
      return created;
    }
    for (Map<String, Object> line : lines) {
      PracticeClientSubscriptionEntity sub = new PracticeClientSubscriptionEntity();
      sub.setTenantId(tenantId);
      sub.setAccountId(accountId);
      sub.setProposalId(proposalId);
      Long serviceItemId = longOrNull(line.get("serviceItemId"));
      if (serviceItemId != null) {
        PracticeServiceItemEntity item =
            itemRepository
                .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, serviceItemId)
                .orElseThrow(
                    () ->
                        new ResponseStatusException(
                            HttpStatus.BAD_REQUEST, "Unknown serviceItemId " + serviceItemId));
        sub.setServiceItemId(item.getId());
        sub.setCategoryId(item.getCategoryId());
        sub.setServiceName(item.getName());
        sub.setFeeFrequency(
            PracticeFeeFrequencies.normalize(
                firstNonBlank(str(line.get("feeFrequency")), item.getFeeFrequency())));
        BigDecimal fee = decimalOr(line.get("feeAmount"), item.getDefaultFee());
        sub.setFeeAmount(fee == null ? BigDecimal.ZERO : fee);
      } else {
        String name = firstNonBlank(str(line.get("serviceName")), str(line.get("name")), "Service");
        sub.setServiceName(name);
        sub.setCategoryId(longOrNull(line.get("categoryId")));
        sub.setFeeFrequency(PracticeFeeFrequencies.normalize(str(line.get("feeFrequency"))));
        sub.setFeeAmount(decimalOr(line.get("feeAmount"), BigDecimal.ZERO));
      }
      sub.setRetainership(bool(line.get("retainership")));
      sub.setStartDate(LocalDate.now());
      sub.setStatus("ACTIVE");
      sub.setNotes(str(line.get("notes")));
      created.add(toMap(subscriptionRepository.save(sub)));
    }
    return created;
  }

  private void applyCatalogueRefs(
      PracticeClientSubscriptionEntity sub, Map<String, Object> body, boolean creating) {
    String tenantId = TenantIds.require();
    Long serviceItemId = longOrNull(body.get("serviceItemId"));
    if (serviceItemId != null) {
      PracticeServiceItemEntity item =
          itemRepository
              .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, serviceItemId)
              .orElseThrow(
                  () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "serviceItemId not found"));
      sub.setServiceItemId(item.getId());
      sub.setCategoryId(item.getCategoryId());
      if (creating || !body.containsKey("serviceName")) {
        sub.setServiceName(item.getName());
      }
      if (creating && !body.containsKey("feeAmount") && item.getDefaultFee() != null) {
        sub.setFeeAmount(item.getDefaultFee());
      }
      if (creating && !body.containsKey("feeFrequency")) {
        sub.setFeeFrequency(item.getFeeFrequency());
      }
    } else if (body.containsKey("serviceItemId")) {
      sub.setServiceItemId(null);
    }

    if (body.containsKey("categoryId")) {
      Long categoryId = longOrNull(body.get("categoryId"));
      if (categoryId != null) {
        categoryRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, categoryId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "categoryId not found"));
      }
      sub.setCategoryId(categoryId);
    }

    if (body.containsKey("serviceName") || creating) {
      String name = str(body.get("serviceName"));
      if (name == null || name.isBlank()) {
        if (sub.getServiceName() == null || sub.getServiceName().isBlank()) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "serviceName or serviceItemId is required");
        }
      } else {
        sub.setServiceName(name);
      }
    }
  }

  private void applyMutable(
      PracticeClientSubscriptionEntity sub, Map<String, Object> body, boolean creating) {
    if (body.containsKey("feeAmount") || creating) {
      BigDecimal fee = decimalOr(body.get("feeAmount"), creating ? BigDecimal.ZERO : sub.getFeeAmount());
      sub.setFeeAmount(fee == null ? BigDecimal.ZERO : fee);
    }
    if (body.containsKey("feeFrequency") || creating) {
      sub.setFeeFrequency(
          PracticeFeeFrequencies.normalize(
              firstNonBlank(str(body.get("feeFrequency")), creating ? "YEARLY" : sub.getFeeFrequency())));
    }
    if (body.containsKey("retainership") || creating) {
      sub.setRetainership(bool(body.get("retainership")));
    }
    if (body.containsKey("billingDay")) {
      Integer day = intOrNull(body.get("billingDay"));
      if (day != null && (day < 1 || day > 28)) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "billingDay must be 1–28");
      }
      sub.setBillingDay(day);
    }
    if (body.containsKey("startDate")) {
      sub.setStartDate(dateOrNull(body.get("startDate")));
    } else if (creating) {
      sub.setStartDate(LocalDate.now());
    }
    if (body.containsKey("endDate")) {
      sub.setEndDate(dateOrNull(body.get("endDate")));
    }
    if (body.containsKey("status") || creating) {
      sub.setStatus(
          normalizeStatus(firstNonBlank(str(body.get("status")), creating ? "ACTIVE" : sub.getStatus())));
    }
    if (body.containsKey("notes")) {
      sub.setNotes(str(body.get("notes")));
    }
    if (body.containsKey("proposalId")) {
      sub.setProposalId(longOrNull(body.get("proposalId")));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> map = new LinkedHashMap<>();
      attrs.forEach((k, v) -> map.put(String.valueOf(k), v));
      sub.setAttributes(map);
    }
  }

  private PracticeClientSubscriptionEntity require(Long id) {
    return subscriptionRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription not found"));
  }

  private void ensureAccount(Long accountId) {
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Account not found"));
  }

  private static Map<String, Object> toMap(PracticeClientSubscriptionEntity s) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", s.getId());
    m.put("accountId", s.getAccountId());
    m.put("serviceItemId", s.getServiceItemId());
    m.put("categoryId", s.getCategoryId());
    m.put("serviceName", s.getServiceName());
    m.put("feeAmount", s.getFeeAmount());
    m.put("feeFrequency", s.getFeeFrequency());
    m.put("retainership", s.isRetainership());
    m.put("billingDay", s.getBillingDay());
    m.put("startDate", s.getStartDate() == null ? null : s.getStartDate().toString());
    m.put("endDate", s.getEndDate() == null ? null : s.getEndDate().toString());
    m.put("status", s.getStatus());
    m.put("notes", s.getNotes());
    m.put("proposalId", s.getProposalId());
    m.put("attributes", s.getAttributes() == null ? Map.of() : s.getAttributes());
    return m;
  }

  private static String normalizeStatus(String raw) {
    String v = raw == null ? "ACTIVE" : raw.trim().toUpperCase(Locale.ROOT);
    if (!STATUSES.contains(v)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status must be one of " + STATUSES);
    }
    return v;
  }

  private static Long requireAccountId(Object raw) {
    Long id = longOrNull(raw);
    if (id == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountId is required");
    }
    return id;
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static String firstNonBlank(String... values) {
    if (values == null) {
      return null;
    }
    for (String v : values) {
      if (v != null && !v.isBlank()) {
        return v;
      }
    }
    return null;
  }

  private static boolean bool(Object o) {
    if (o instanceof Boolean b) {
      return b;
    }
    return o != null && Boolean.parseBoolean(String.valueOf(o));
  }

  private static Long longOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid id: " + o);
    }
  }

  private static Integer intOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid integer: " + o);
    }
  }

  private static BigDecimal decimalOr(Object o, BigDecimal fallback) {
    if (o == null || String.valueOf(o).isBlank()) {
      return fallback;
    }
    if (o instanceof BigDecimal bd) {
      return bd;
    }
    if (o instanceof Number n) {
      return BigDecimal.valueOf(n.doubleValue());
    }
    try {
      return new BigDecimal(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid amount: " + o);
    }
  }

  private static LocalDate dateOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof LocalDate d) {
      return d;
    }
    try {
      return LocalDate.parse(String.valueOf(o).trim());
    } catch (Exception ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date: " + o);
    }
  }
}
