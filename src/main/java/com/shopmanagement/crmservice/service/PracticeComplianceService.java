package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeComplianceItemEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeComplianceItemHistoryEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeComplianceItemHistoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeComplianceItemRepository;
import com.shopmanagement.crmservice.practice.PracticeFeeFrequencies;
import com.shopmanagement.crmservice.practice.PracticePeriodKeys;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeComplianceService {

  private final PracticeComplianceItemRepository itemRepository;
  private final PracticeComplianceItemHistoryRepository historyRepository;
  private final PracticeAssignmentRepository assignmentRepository;

  public PracticeComplianceService(
      PracticeComplianceItemRepository itemRepository,
      PracticeComplianceItemHistoryRepository historyRepository,
      PracticeAssignmentRepository assignmentRepository) {
    this.itemRepository = itemRepository;
    this.historyRepository = historyRepository;
    this.assignmentRepository = assignmentRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Boolean activeOnly) {
    String tenantId = TenantIds.require();
    List<PracticeComplianceItemEntity> rows =
        Boolean.TRUE.equals(activeOnly)
            ? itemRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
                tenantId)
            : itemRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
    return rows.stream().map(PracticeComplianceService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> history(Long id) {
    String tenantId = TenantIds.require();
    require(id);
    return historyRepository
        .findByTenantIdAndComplianceItemIdOrderByChangedAtDesc(tenantId, id)
        .stream()
        .map(
            h -> {
              Map<String, Object> m = new LinkedHashMap<>();
              m.put("id", h.getId());
              m.put("complianceItemId", h.getComplianceItemId());
              m.put("changedAt", h.getChangedAt() == null ? null : h.getChangedAt().toString());
              m.put("changedBy", h.getChangedBy());
              m.put("changeSummary", h.getChangeSummary());
              m.put("sourceRef", h.getSourceRef());
              m.put("snapshot", h.getSnapshotJson());
              return m;
            })
        .toList();
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    String code = requireCode(body.get("code"));
    if (itemRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Compliance code already exists: " + code);
    }
    PracticeComplianceItemEntity item = new PracticeComplianceItemEntity();
    item.setTenantId(tenantId);
    item.setCode(code);
    applyMutable(item, body, true);
    PracticeComplianceItemEntity saved = itemRepository.save(item);
    recordHistory(saved, "CREATED", str(body.get("changedBy")), saved.getSourceRef());
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeComplianceItemEntity item = require(id);
    applyMutable(item, body, false);
    item.touch();
    PracticeComplianceItemEntity saved = itemRepository.save(item);
    recordHistory(
        saved,
        firstNonBlank(str(body.get("changeSummary")), "UPDATED"),
        str(body.get("changedBy")),
        firstNonBlank(str(body.get("sourceRef")), saved.getSourceRef()));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeComplianceItemEntity item = require(id);
    item.softDelete();
    itemRepository.save(item);
    recordHistory(item, "DELETED", null, item.getSourceRef());
    return Map.of("id", id, "deleted", true);
  }

  @Transactional
  public List<Map<String, Object>> seedDefaults() {
    String tenantId = TenantIds.require();
    List<Map<String, Object>> seeded = new ArrayList<>();
    for (Object[] row : DEFAULTS) {
      String code = (String) row[0];
      if (itemRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
        continue;
      }
      PracticeComplianceItemEntity item = new PracticeComplianceItemEntity();
      item.setTenantId(tenantId);
      item.setCode(code);
      item.setName((String) row[1]);
      item.setCategory((String) row[2]);
      item.setFrequency((String) row[3]);
      item.setDueDayOfMonth((Integer) row[4]);
      item.setDueMonthOfYear((Integer) row[5]);
      item.setLeadDays((Integer) row[6]);
      item.setSourceRef((String) row[7]);
      item.setEffectiveFrom(LocalDate.now().withDayOfYear(1));
      item.setSortOrder((Integer) row[8]);
      item.setDescription((String) row[9]);
      PracticeComplianceItemEntity saved = itemRepository.save(item);
      recordHistory(saved, "SEEDED", "system", saved.getSourceRef());
      seeded.add(toMap(saved));
    }
    if (seeded.isEmpty()) {
      return list(false);
    }
    return seeded;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> calendar(LocalDate from, LocalDate to, Long accountId, String assigneeUserId) {
    String tenantId = TenantIds.require();
    LocalDate start = from == null ? LocalDate.now().withDayOfMonth(1) : from;
    LocalDate end = to == null ? start.withDayOfMonth(start.lengthOfMonth()) : to;
    if (end.isBefore(start)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "to must be on or after from");
    }
    List<PracticeAssignmentEntity> rows =
        assignmentRepository.findByTenantIdAndDueDateBetweenAndDeletedAtIsNullOrderByDueDateAsc(
            tenantId, start, end);
    if (accountId != null) {
      rows = rows.stream().filter(a -> accountId.equals(a.getAccountId())).toList();
    }
    if (assigneeUserId != null && !assigneeUserId.isBlank()) {
      String a = assigneeUserId.trim();
      rows =
          rows.stream()
              .filter(x -> a.equalsIgnoreCase(blankToEmpty(x.getAssigneeUserId())))
              .toList();
    }
    List<Map<String, Object>> events = new ArrayList<>();
    for (PracticeAssignmentEntity a : rows) {
      if (a.getComplianceItemId() == null && a.getComplianceStatus() == null) {
        // still include work due dates; mark type
      }
      Map<String, Object> ev = new LinkedHashMap<>();
      ev.put("assignmentId", a.getId());
      ev.put("accountId", a.getAccountId());
      ev.put("title", a.getTitle());
      ev.put("dueDate", a.getDueDate() == null ? null : a.getDueDate().toString());
      ev.put(
          "statutoryDueDate",
          a.getStatutoryDueDate() == null ? null : a.getStatutoryDueDate().toString());
      ev.put("status", a.getStatus());
      ev.put("complianceStatus", a.getComplianceStatus());
      ev.put("complianceItemId", a.getComplianceItemId());
      ev.put("assigneeUserId", a.getAssigneeUserId());
      ev.put("periodKey", a.getPeriodKey());
      ev.put("filedConfirmed", a.isFiledConfirmed());
      events.add(ev);
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("from", start.toString());
    out.put("to", end.toString());
    out.put("accountId", accountId);
    out.put("assigneeUserId", assigneeUserId);
    out.put("events", events);
    out.put("count", events.size());
    return out;
  }

  private void applyMutable(
      PracticeComplianceItemEntity item, Map<String, Object> body, boolean creating) {
    if (creating || body.containsKey("name")) {
      String name = str(body.get("name"));
      if (name == null || name.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name required");
      }
      item.setName(name.trim());
    }
    if (body.containsKey("category")) {
      item.setCategory(blankToNull(str(body.get("category"))));
    }
    if (body.containsKey("description")) {
      item.setDescription(blankToNull(str(body.get("description"))));
    }
    if (creating || body.containsKey("frequency")) {
      item.setFrequency(PracticeFeeFrequencies.normalize(str(body.get("frequency"))));
    }
    if (body.containsKey("dueDayOfMonth")) {
      item.setDueDayOfMonth(intOrNull(body.get("dueDayOfMonth")));
    }
    if (body.containsKey("dueMonthOfYear")) {
      item.setDueMonthOfYear(intOrNull(body.get("dueMonthOfYear")));
    }
    if (body.containsKey("leadDays") && body.get("leadDays") != null) {
      item.setLeadDays(Math.max(0, intOr(body.get("leadDays"), 7)));
    }
    if (creating || body.containsKey("effectiveFrom")) {
      LocalDate from = dateOr(body.get("effectiveFrom"), creating ? LocalDate.now() : item.getEffectiveFrom());
      item.setEffectiveFrom(from);
    }
    if (body.containsKey("effectiveTo")) {
      item.setEffectiveTo(dateOrNull(body.get("effectiveTo")));
    }
    if (body.containsKey("sourceRef")) {
      item.setSourceRef(blankToNull(str(body.get("sourceRef"))));
    }
    if (body.containsKey("active") && body.get("active") != null) {
      item.setActive(bool(body.get("active")));
    }
    if (body.containsKey("sortOrder") && body.get("sortOrder") != null) {
      item.setSortOrder(intOr(body.get("sortOrder"), 0));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      item.setAttributes(copy);
    }
  }

  private void recordHistory(
      PracticeComplianceItemEntity item, String summary, String changedBy, String sourceRef) {
    PracticeComplianceItemHistoryEntity h = new PracticeComplianceItemHistoryEntity();
    h.setTenantId(item.getTenantId());
    h.setComplianceItemId(item.getId());
    h.setChangedAt(Instant.now());
    h.setChangedBy(blankToNull(changedBy));
    h.setChangeSummary(summary);
    h.setSourceRef(blankToNull(sourceRef));
    h.setSnapshotJson(toMap(item));
    historyRepository.save(h);
  }

  private PracticeComplianceItemEntity require(Long id) {
    String tenantId = TenantIds.require();
    return itemRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Compliance item not found"));
  }

  static Map<String, Object> toMap(PracticeComplianceItemEntity item) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", item.getId());
    m.put("code", item.getCode());
    m.put("name", item.getName());
    m.put("category", item.getCategory());
    m.put("description", item.getDescription());
    m.put("frequency", item.getFrequency());
    m.put("dueDayOfMonth", item.getDueDayOfMonth());
    m.put("dueMonthOfYear", item.getDueMonthOfYear());
    m.put("leadDays", item.getLeadDays());
    m.put("effectiveFrom", item.getEffectiveFrom() == null ? null : item.getEffectiveFrom().toString());
    m.put("effectiveTo", item.getEffectiveTo() == null ? null : item.getEffectiveTo().toString());
    m.put("sourceRef", item.getSourceRef());
    m.put("active", item.isActive());
    m.put("sortOrder", item.getSortOrder());
    m.put("attributes", item.getAttributes());
    m.put(
        "samplePeriodKey",
        PracticePeriodKeys.forFrequency(item.getFrequency(), LocalDate.now()));
    return m;
  }

  private static final Object[][] DEFAULTS =
      new Object[][] {
        {
          "GSTR1",
          "GSTR-1",
          "GST",
          "MONTHLY",
          11,
          null,
          5,
          "CGST Rules / GST portal",
          10,
          "Outward supplies return"
        },
        {
          "GSTR3B",
          "GSTR-3B",
          "GST",
          "MONTHLY",
          20,
          null,
          5,
          "CGST Rules / GST portal",
          20,
          "Summary return & tax payment"
        },
        {
          "TDS_Q",
          "TDS quarterly return",
          "TDS",
          "QUARTERLY",
          31,
          null,
          10,
          "Income-tax TDS",
          30,
          "Form 24Q/26Q style stub"
        },
        {
          "ITR",
          "Income Tax Return",
          "IT",
          "YEARLY",
          31,
          7,
          30,
          "Income-tax Act",
          40,
          "Firm/client ITR filing window (stub due Jul)"
        },
        {
          "AOC4",
          "AOC-4 financial statements",
          "ROC_MCA",
          "YEARLY",
          29,
          10,
          30,
          "Companies Act / MCA",
          50,
          "ROC filing stub"
        },
        {
          "MGT7",
          "MGT-7 annual return",
          "ROC_MCA",
          "YEARLY",
          29,
          11,
          30,
          "Companies Act / MCA",
          60,
          "ROC annual return stub"
        }
      };

  private static String requireCode(Object raw) {
    String code = str(raw);
    if (code == null || code.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code required");
    }
    return code.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static String blankToEmpty(String s) {
    return s == null ? "" : s.trim();
  }

  private static String firstNonBlank(String a, String b) {
    if (a != null && !a.isBlank()) {
      return a;
    }
    return b;
  }

  private static boolean bool(Object o) {
    if (o instanceof Boolean b) {
      return b;
    }
    return o != null && Boolean.parseBoolean(String.valueOf(o));
  }

  private static Integer intOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return intOr(o, 0);
  }

  private static int intOr(Object o, int def) {
    if (o instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (Exception e) {
      return def;
    }
  }

  private static LocalDate dateOr(Object o, LocalDate def) {
    LocalDate d = dateOrNull(o);
    return d == null ? def : d;
  }

  private static LocalDate dateOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return LocalDate.parse(String.valueOf(o).trim());
  }
}
