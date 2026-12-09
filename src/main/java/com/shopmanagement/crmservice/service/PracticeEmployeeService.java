package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeEmployeeEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeTaskEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeEmployeeRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTaskRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTimesheetRepository;
import com.shopmanagement.crmservice.practice.PracticeMisStatuses;
import com.shopmanagement.crmservice.practice.PracticeTaxMath;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeEmployeeService {

  private static final List<String> OPEN_ASSIGNMENT =
      List.of("OPEN", "IN_PROGRESS", "PENDING_REVIEW", "ON_HOLD");
  private static final List<String> OPEN_TASK =
      List.of("NEW", "IN_PROGRESS", "PENDING_REVIEW", "ON_HOLD", "REWORK");

  private final PracticeEmployeeRepository employeeRepository;
  private final PracticeAssignmentRepository assignmentRepository;
  private final PracticeTaskRepository taskRepository;
  private final PracticeTimesheetRepository timesheetRepository;

  public PracticeEmployeeService(
      PracticeEmployeeRepository employeeRepository,
      PracticeAssignmentRepository assignmentRepository,
      PracticeTaskRepository taskRepository,
      PracticeTimesheetRepository timesheetRepository) {
    this.employeeRepository = employeeRepository;
    this.assignmentRepository = assignmentRepository;
    this.taskRepository = taskRepository;
    this.timesheetRepository = timesheetRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Boolean activeOnly) {
    return list(activeOnly, null);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Boolean activeOnly, Long branchId) {
    String tenantId = TenantIds.require();
    List<PracticeEmployeeEntity> rows;
    if (branchId != null) {
      rows =
          Boolean.TRUE.equals(activeOnly)
              ? employeeRepository
                  .findByTenantIdAndBranchIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
                      tenantId, branchId)
              : employeeRepository
                  .findByTenantIdAndBranchIdAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
                      tenantId, branchId);
    } else {
      rows =
          Boolean.TRUE.equals(activeOnly)
              ? employeeRepository
                  .findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
                      tenantId)
              : employeeRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
                  tenantId);
    }
    return rows.stream().map(this::toEmployee).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toEmployee(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String name = str(body.get("displayName"));
    if (name == null || name.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "displayName required");
    }
    String role;
    try {
      role = PracticeMisStatuses.requireRole(str(body.get("roleCode")));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
    String userId = str(body.get("userId"));
    if (userId != null && !userId.isBlank()) {
      employeeRepository
          .findByTenantIdAndUserIdAndDeletedAtIsNull(TenantIds.require(), userId.trim())
          .ifPresent(
              e -> {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Employee already linked to userId " + userId);
              });
    }
    PracticeEmployeeEntity e = new PracticeEmployeeEntity();
    e.setTenantId(TenantIds.require());
    e.setDisplayName(name.trim());
    e.setEmail(str(body.get("email")));
    e.setUserId(blankToNull(userId));
    e.setBranchId(asLong(body.get("branchId")));
    e.setRoleCode(role);
    e.setSkillsJson(skillsFrom(body.get("skills")));
    e.setCostRatePerHour(moneyOr(body.get("costRatePerHour"), new BigDecimal("500.00")));
    e.setBillRatePerHour(moneyOrNull(body.get("billRatePerHour")));
    e.setCapacityHoursWeek(moneyOr(body.get("capacityHoursWeek"), new BigDecimal("40.00")));
    e.setActive(body.get("active") == null || Boolean.parseBoolean(String.valueOf(body.get("active"))));
    e.setSortOrder(intOr(body.get("sortOrder"), 0));
    e.setNotes(str(body.get("notes")));
    return toEmployee(employeeRepository.save(e));
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeEmployeeEntity e = require(id);
    if (body.containsKey("displayName")) {
      String name = str(body.get("displayName"));
      if (name == null || name.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "displayName required");
      }
      e.setDisplayName(name.trim());
    }
    if (body.containsKey("email")) {
      e.setEmail(str(body.get("email")));
    }
    if (body.containsKey("userId")) {
      String userId = blankToNull(str(body.get("userId")));
      if (userId != null) {
        employeeRepository
            .findByTenantIdAndUserIdAndDeletedAtIsNull(TenantIds.require(), userId)
            .ifPresent(
                other -> {
                  if (!other.getId().equals(e.getId())) {
                    throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "Employee already linked to userId " + userId);
                  }
                });
      }
      e.setUserId(userId);
    }
    if (body.containsKey("branchId")) {
      e.setBranchId(asLong(body.get("branchId")));
    }
    if (body.containsKey("roleCode")) {
      try {
        e.setRoleCode(PracticeMisStatuses.requireRole(str(body.get("roleCode"))));
      } catch (IllegalArgumentException ex) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
      }
    }
    if (body.containsKey("skills")) {
      e.setSkillsJson(skillsFrom(body.get("skills")));
    }
    if (body.containsKey("costRatePerHour")) {
      e.setCostRatePerHour(moneyOr(body.get("costRatePerHour"), e.getCostRatePerHour()));
    }
    if (body.containsKey("billRatePerHour")) {
      e.setBillRatePerHour(moneyOrNull(body.get("billRatePerHour")));
    }
    if (body.containsKey("capacityHoursWeek")) {
      e.setCapacityHoursWeek(moneyOr(body.get("capacityHoursWeek"), e.getCapacityHoursWeek()));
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
    return toEmployee(employeeRepository.save(e));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeEmployeeEntity e = require(id);
    e.softDelete();
    employeeRepository.save(e);
    return Map.of("id", id, "deleted", true);
  }

  /** Workload from open assignments/tasks + timesheet hours this week. */
  @Transactional(readOnly = true)
  public List<Map<String, Object>> workload() {
    String tenantId = TenantIds.require();
    LocalDate today = LocalDate.now();
    LocalDate weekStart = today.with(DayOfWeek.MONDAY);
    LocalDate weekEnd = weekStart.plusDays(6);

    List<PracticeEmployeeEntity> employees =
        employeeRepository
            .findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(
                tenantId);
    List<PracticeAssignmentEntity> assignments =
        assignmentRepository.findByTenantIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
            tenantId);
    List<PracticeTaskEntity> tasks =
        taskRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);

    Map<String, Long> openAssignmentsByUser = new LinkedHashMap<>();
    Map<String, Long> overdueAssignmentsByUser = new LinkedHashMap<>();
    for (PracticeAssignmentEntity a : assignments) {
      if (a.getAssigneeUserId() == null || a.getAssigneeUserId().isBlank()) {
        continue;
      }
      if (!OPEN_ASSIGNMENT.contains(a.getStatus())) {
        continue;
      }
      openAssignmentsByUser.merge(a.getAssigneeUserId(), 1L, Long::sum);
      if (a.getDueDate() != null && a.getDueDate().isBefore(today)) {
        overdueAssignmentsByUser.merge(a.getAssigneeUserId(), 1L, Long::sum);
      }
    }
    Map<String, Long> openTasksByUser = new LinkedHashMap<>();
    for (PracticeTaskEntity t : tasks) {
      if (t.getAssigneeUserId() == null || t.getAssigneeUserId().isBlank()) {
        continue;
      }
      if (!OPEN_TASK.contains(t.getStatus())) {
        continue;
      }
      openTasksByUser.merge(t.getAssigneeUserId(), 1L, Long::sum);
    }

    List<Map<String, Object>> out = new ArrayList<>();
    for (PracticeEmployeeEntity e : employees) {
      String userKey = e.getUserId();
      long openA =
          userKey == null ? 0L : openAssignmentsByUser.getOrDefault(userKey, 0L);
      long overdueA =
          userKey == null ? 0L : overdueAssignmentsByUser.getOrDefault(userKey, 0L);
      long openT = userKey == null ? 0L : openTasksByUser.getOrDefault(userKey, 0L);
      BigDecimal hoursWeek =
          timesheetRepository.sumHoursForEmployee(
              tenantId,
              e.getId(),
              PracticeMisStatuses.CAPACITY_COUNTED,
              weekStart,
              weekEnd);
      if (hoursWeek == null) {
        hoursWeek = BigDecimal.ZERO;
      }
      BigDecimal capacity =
          e.getCapacityHoursWeek() == null ? BigDecimal.valueOf(40) : e.getCapacityHoursWeek();
      BigDecimal utilPct =
          capacity.compareTo(BigDecimal.ZERO) <= 0
              ? BigDecimal.ZERO
              : hoursWeek
                  .multiply(BigDecimal.valueOf(100))
                  .divide(capacity, 1, RoundingMode.HALF_UP);
      boolean overloaded =
          utilPct.compareTo(BigDecimal.valueOf(100)) > 0 || openA + openT >= 12;

      Map<String, Object> row = toEmployee(e);
      row.put("openAssignments", openA);
      row.put("overdueAssignments", overdueA);
      row.put("openTasks", openT);
      row.put("hoursThisWeek", hoursWeek);
      row.put("capacityHoursWeek", capacity);
      row.put("utilizationPct", utilPct);
      row.put("overloaded", overloaded);
      row.put("weekStart", weekStart.toString());
      row.put("weekEnd", weekEnd.toString());
      out.add(row);
    }
    return out;
  }

  /**
   * Smart stub: score active employees by skill overlap + inverse workload. Full ML later.
   */
  @Transactional(readOnly = true)
  public Map<String, Object> suggestAssignee(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Set<String> requiredSkills =
        skillsFrom(body.get("skills")).stream()
            .map(s -> s.toLowerCase(Locale.ROOT))
            .collect(Collectors.toSet());
    String preferredRole = str(body.get("roleCode"));
    List<Map<String, Object>> workload = workload();
    List<Map<String, Object>> ranked = new ArrayList<>();
    for (Map<String, Object> row : workload) {
      if (!Boolean.TRUE.equals(row.get("active"))) {
        continue;
      }
      @SuppressWarnings("unchecked")
      List<String> skills =
          row.get("skills") instanceof List<?> list
              ? list.stream().map(String::valueOf).toList()
              : List.of();
      long skillHits =
          skills.stream()
              .map(s -> s.toLowerCase(Locale.ROOT))
              .filter(requiredSkills::contains)
              .count();
      double skillScore =
          requiredSkills.isEmpty()
              ? 20.0
              : (skillHits * 40.0 / Math.max(1, requiredSkills.size()));
      double util =
          row.get("utilizationPct") instanceof Number n ? n.doubleValue() : 0.0;
      double loadScore = Math.max(0, 40.0 - util * 0.35);
      double openLoad =
          ((Number) row.getOrDefault("openAssignments", 0)).doubleValue()
              + ((Number) row.getOrDefault("openTasks", 0)).doubleValue();
      double openScore = Math.max(0, 20.0 - openLoad);
      double roleBonus = 0;
      if (preferredRole != null
          && preferredRole.equalsIgnoreCase(String.valueOf(row.get("roleCode")))) {
        roleBonus = 10;
      }
      if (Boolean.TRUE.equals(row.get("overloaded"))) {
        loadScore -= 15;
      }
      double score = skillScore + loadScore + openScore + roleBonus;
      Map<String, Object> suggestion = new LinkedHashMap<>(row);
      suggestion.put("score", BigDecimal.valueOf(score).setScale(1, RoundingMode.HALF_UP));
      suggestion.put("skillHits", skillHits);
      suggestion.put(
          "rationale",
          String.format(
              Locale.ROOT,
              "skills %d/%d · util %.0f%% · open %.0f",
              skillHits,
              requiredSkills.size(),
              util,
              openLoad));
      ranked.add(suggestion);
    }
    ranked.sort(
        (a, b) ->
            Double.compare(
                ((Number) b.get("score")).doubleValue(),
                ((Number) a.get("score")).doubleValue()));
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("mode", "HEURISTIC_STUB");
    out.put("requiredSkills", requiredSkills);
    out.put("suggestions", ranked.stream().limit(5).toList());
    out.put(
        "top",
        ranked.isEmpty() ? null : ranked.get(0));
    out.put("tenantId", tenantId);
    return out;
  }

  PracticeEmployeeEntity require(Long id) {
    return employeeRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
  }

  Map<String, Object> toEmployee(PracticeEmployeeEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("userId", e.getUserId());
    m.put("branchId", e.getBranchId());
    m.put("displayName", e.getDisplayName());
    m.put("email", e.getEmail());
    m.put("roleCode", e.getRoleCode());
    m.put("skills", e.getSkillsJson() == null ? List.of() : e.getSkillsJson());
    m.put("costRatePerHour", e.getCostRatePerHour());
    m.put("billRatePerHour", e.getBillRatePerHour());
    m.put("capacityHoursWeek", e.getCapacityHoursWeek());
    m.put("active", e.isActive());
    m.put("sortOrder", e.getSortOrder());
    m.put("notes", e.getNotes());
    return m;
  }

  @SuppressWarnings("unchecked")
  private static List<String> skillsFrom(Object raw) {
    if (raw == null) {
      return new ArrayList<>();
    }
    if (raw instanceof List<?> list) {
      return list.stream()
          .map(String::valueOf)
          .map(String::trim)
          .filter(s -> !s.isEmpty())
          .distinct()
          .collect(Collectors.toCollection(ArrayList::new));
    }
    String s = String.valueOf(raw).trim();
    if (s.isEmpty()) {
      return new ArrayList<>();
    }
    List<String> out = new ArrayList<>();
    for (String part : s.split("[,;|]")) {
      String p = part.trim();
      if (!p.isEmpty()) {
        out.add(p);
      }
    }
    return out;
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static int intOr(Object o, int def) {
    if (o == null) {
      return def;
    }
    try {
      return Integer.parseInt(String.valueOf(o));
    } catch (NumberFormatException ex) {
      return def;
    }
  }

  private static BigDecimal moneyOr(Object o, BigDecimal def) {
    if (o == null) {
      return def;
    }
    try {
      return PracticeTaxMath.money(new BigDecimal(String.valueOf(o)));
    } catch (Exception ex) {
      return def;
    }
  }

  private static BigDecimal moneyOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return PracticeTaxMath.money(new BigDecimal(String.valueOf(o)));
  }

  private static Long asLong(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
