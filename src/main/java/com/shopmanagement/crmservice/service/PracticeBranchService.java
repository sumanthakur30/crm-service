package com.shopmanagement.crmservice.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeBranchEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeBranchRepository;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeBranchService {

  private final PracticeBranchRepository branchRepository;
  private final PracticeAuditService auditService;

  public PracticeBranchService(
      PracticeBranchRepository branchRepository, PracticeAuditService auditService) {
    this.branchRepository = branchRepository;
    this.auditService = auditService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Boolean activeOnly) {
    String tenantId = TenantIds.require();
    List<PracticeBranchEntity> rows =
        Boolean.TRUE.equals(activeOnly)
            ? branchRepository
                .findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId)
            : branchRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
    return rows.stream().map(this::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String code = reqUpper(body, "code");
    String name = req(body, "name");
    String tenantId = TenantIds.require();
    branchRepository
        .findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code)
        .ifPresent(
            b -> {
              throw new ResponseStatusException(HttpStatus.CONFLICT, "Branch code already exists");
            });
    PracticeBranchEntity e = new PracticeBranchEntity();
    e.setTenantId(tenantId);
    e.setCode(code);
    e.setName(name);
    e.setCity(str(body.get("city")));
    e.setStateCode(str(body.get("stateCode")));
    e.setPhone(str(body.get("phone")));
    e.setEmail(str(body.get("email")));
    e.setActive(body.get("active") == null || Boolean.parseBoolean(String.valueOf(body.get("active"))));
    e.setSortOrder(intOr(body.get("sortOrder"), 0));
    e.setNotes(str(body.get("notes")));
    PracticeBranchEntity saved = branchRepository.save(e);
    auditService.record(
        "BRANCH", saved.getId(), "CREATE", "Branch created: " + saved.getCode(), toMap(saved));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeBranchEntity e = require(id);
    if (body.containsKey("name")) {
      e.setName(req(body, "name"));
    }
    if (body.containsKey("city")) {
      e.setCity(str(body.get("city")));
    }
    if (body.containsKey("stateCode")) {
      e.setStateCode(str(body.get("stateCode")));
    }
    if (body.containsKey("phone")) {
      e.setPhone(str(body.get("phone")));
    }
    if (body.containsKey("email")) {
      e.setEmail(str(body.get("email")));
    }
    if (body.containsKey("active")) {
      e.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
    }
    if (body.containsKey("sortOrder")) {
      e.setSortOrder(intOr(body.get("sortOrder"), e.getSortOrder()));
    }
    if (body.containsKey("notes")) {
      e.setNotes(str(body.get("notes")));
    }
    e.touch();
    PracticeBranchEntity saved = branchRepository.save(e);
    auditService.record(
        "BRANCH", saved.getId(), "UPDATE", "Branch updated: " + saved.getCode(), toMap(saved));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeBranchEntity e = require(id);
    e.softDelete();
    branchRepository.save(e);
    auditService.record("BRANCH", id, "DELETE", "Branch soft-deleted: " + e.getCode(), Map.of());
    return Map.of("id", id, "deleted", true);
  }

  public PracticeBranchEntity require(Long id) {
    return branchRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Branch not found"));
  }

  private Map<String, Object> toMap(PracticeBranchEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("code", e.getCode());
    m.put("name", e.getName());
    m.put("city", e.getCity());
    m.put("stateCode", e.getStateCode());
    m.put("phone", e.getPhone());
    m.put("email", e.getEmail());
    m.put("active", e.isActive());
    m.put("sortOrder", e.getSortOrder());
    m.put("notes", e.getNotes());
    return m;
  }

  private static String req(Map<String, Object> body, String key) {
    String v = str(body.get(key));
    if (v == null || v.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " required");
    }
    return v.trim();
  }

  private static String reqUpper(Map<String, Object> body, String key) {
    return req(body, key).toUpperCase(Locale.ROOT);
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static int intOr(Object o, int fallback) {
    if (o == null) {
      return fallback;
    }
    try {
      return Integer.parseInt(String.valueOf(o));
    } catch (NumberFormatException ex) {
      return fallback;
    }
  }
}
