package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeTimesheetEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTaskRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTimesheetRepository;
import com.shopmanagement.crmservice.practice.PracticeMisStatuses;
import com.shopmanagement.crmservice.practice.PracticeTaxMath;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeTimesheetService {

  private final PracticeTimesheetRepository timesheetRepository;
  private final PracticeEmployeeService employeeService;
  private final CrmAccountRepository accountRepository;
  private final PracticeAssignmentRepository assignmentRepository;
  private final PracticeTaskRepository taskRepository;

  public PracticeTimesheetService(
      PracticeTimesheetRepository timesheetRepository,
      PracticeEmployeeService employeeService,
      CrmAccountRepository accountRepository,
      PracticeAssignmentRepository assignmentRepository,
      PracticeTaskRepository taskRepository) {
    this.timesheetRepository = timesheetRepository;
    this.employeeService = employeeService;
    this.accountRepository = accountRepository;
    this.assignmentRepository = assignmentRepository;
    this.taskRepository = taskRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(
      Long employeeId, Long accountId, String status, LocalDate from, LocalDate to) {
    String tenantId = TenantIds.require();
    List<PracticeTimesheetEntity> rows;
    if (employeeId != null) {
      rows =
          timesheetRepository.findByTenantIdAndEmployeeIdAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
              tenantId, employeeId);
    } else if (accountId != null) {
      rows =
          timesheetRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
              tenantId, accountId);
    } else if (status != null && !status.isBlank()) {
      rows =
          timesheetRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
              tenantId, status.trim().toUpperCase(Locale.ROOT));
    } else if (from != null && to != null) {
      rows =
          timesheetRepository
              .findByTenantIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
                  tenantId, from, to);
    } else {
      rows = timesheetRepository.findByTenantIdAndDeletedAtIsNullOrderByWorkDateDescIdDesc(tenantId);
    }
    LocalDate f = from;
    LocalDate t = to;
    return rows.stream()
        .filter(
            r ->
                (f == null || !r.getWorkDate().isBefore(f))
                    && (t == null || !r.getWorkDate().isAfter(t))
                    && (status == null
                        || status.isBlank()
                        || status.equalsIgnoreCase(r.getStatus()))
                    && (employeeId == null || employeeId.equals(r.getEmployeeId()))
                    && (accountId == null || accountId.equals(r.getAccountId())))
        .map(this::toTimesheet)
        .toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toTimesheet(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    Long employeeId = longRequired(body.get("employeeId"), "employeeId");
    Long accountId = longRequired(body.get("accountId"), "accountId");
    employeeService.require(employeeId);
    requireAccount(accountId);
    Long assignmentId = longOrNull(body.get("assignmentId"));
    Long taskId = longOrNull(body.get("taskId"));
    if (assignmentId != null) {
      requireAssignment(assignmentId, accountId);
    }
    if (taskId != null) {
      requireTask(taskId, accountId, assignmentId);
    }
    BigDecimal hours = PracticeTaxMath.money(requireDecimal(body.get("hours")));
    if (hours.compareTo(BigDecimal.ZERO) <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "hours must be positive");
    }
    PracticeTimesheetEntity e = new PracticeTimesheetEntity();
    e.setTenantId(TenantIds.require());
    e.setEmployeeId(employeeId);
    e.setAccountId(accountId);
    e.setAssignmentId(assignmentId);
    e.setTaskId(taskId);
    e.setWorkDate(parseDateOr(body.get("workDate"), LocalDate.now()));
    e.setHours(hours);
    e.setBillable(
        body.get("billable") == null || Boolean.parseBoolean(String.valueOf(body.get("billable"))));
    e.setDescription(str(body.get("description")));
    e.setStatus("DRAFT");
    return toTimesheet(timesheetRepository.save(e));
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeTimesheetEntity e = require(id);
    if (!"DRAFT".equals(e.getStatus()) && !"REJECTED".equals(e.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only DRAFT or REJECTED timesheets can be edited");
    }
    if (body.containsKey("employeeId")) {
      Long employeeId = longRequired(body.get("employeeId"), "employeeId");
      employeeService.require(employeeId);
      e.setEmployeeId(employeeId);
    }
    if (body.containsKey("accountId")) {
      Long accountId = longRequired(body.get("accountId"), "accountId");
      requireAccount(accountId);
      e.setAccountId(accountId);
    }
    if (body.containsKey("assignmentId")) {
      Long assignmentId = longOrNull(body.get("assignmentId"));
      if (assignmentId != null) {
        requireAssignment(assignmentId, e.getAccountId());
      }
      e.setAssignmentId(assignmentId);
    }
    if (body.containsKey("taskId")) {
      Long taskId = longOrNull(body.get("taskId"));
      if (taskId != null) {
        requireTask(taskId, e.getAccountId(), e.getAssignmentId());
      }
      e.setTaskId(taskId);
    }
    if (body.containsKey("workDate")) {
      e.setWorkDate(parseDateOr(body.get("workDate"), e.getWorkDate()));
    }
    if (body.containsKey("hours")) {
      BigDecimal hours = PracticeTaxMath.money(requireDecimal(body.get("hours")));
      if (hours.compareTo(BigDecimal.ZERO) <= 0) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "hours must be positive");
      }
      e.setHours(hours);
    }
    if (body.containsKey("billable")) {
      e.setBillable(Boolean.parseBoolean(String.valueOf(body.get("billable"))));
    }
    if (body.containsKey("description")) {
      e.setDescription(str(body.get("description")));
    }
    if ("REJECTED".equals(e.getStatus())) {
      e.setStatus("DRAFT");
      e.setRejectReason(null);
      e.setApprovedBy(null);
      e.setApprovedAt(null);
    }
    e.touch();
    return toTimesheet(timesheetRepository.save(e));
  }

  @Transactional
  public Map<String, Object> submit(Long id) {
    PracticeTimesheetEntity e = require(id);
    if (!"DRAFT".equals(e.getStatus()) && !"REJECTED".equals(e.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT/REJECTED can be submitted");
    }
    e.setStatus("SUBMITTED");
    e.setRejectReason(null);
    e.touch();
    return toTimesheet(timesheetRepository.save(e));
  }

  @Transactional
  public Map<String, Object> approve(Long id, Map<String, Object> body) {
    PracticeTimesheetEntity e = require(id);
    if (!"SUBMITTED".equals(e.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only SUBMITTED can be approved");
    }
    e.setStatus("APPROVED");
    e.setApprovedBy(str(body == null ? null : body.get("approvedBy")));
    e.setApprovedAt(Instant.now());
    e.setRejectReason(null);
    e.touch();
    return toTimesheet(timesheetRepository.save(e));
  }

  @Transactional
  public Map<String, Object> reject(Long id, Map<String, Object> body) {
    PracticeTimesheetEntity e = require(id);
    if (!"SUBMITTED".equals(e.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only SUBMITTED can be rejected");
    }
    e.setStatus("REJECTED");
    e.setRejectReason(str(body == null ? null : body.get("reason")));
    e.setApprovedBy(null);
    e.setApprovedAt(null);
    e.touch();
    return toTimesheet(timesheetRepository.save(e));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeTimesheetEntity e = require(id);
    if ("APPROVED".equals(e.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete APPROVED timesheet");
    }
    e.softDelete();
    timesheetRepository.save(e);
    return Map.of("id", id, "deleted", true);
  }

  PracticeTimesheetEntity require(Long id) {
    return timesheetRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Timesheet not found"));
  }

  Map<String, Object> toTimesheet(PracticeTimesheetEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("employeeId", e.getEmployeeId());
    m.put("accountId", e.getAccountId());
    m.put("assignmentId", e.getAssignmentId());
    m.put("taskId", e.getTaskId());
    m.put("workDate", e.getWorkDate() == null ? null : e.getWorkDate().toString());
    m.put("hours", e.getHours());
    m.put("billable", e.isBillable());
    m.put("description", e.getDescription());
    m.put("status", e.getStatus());
    m.put("approvedBy", e.getApprovedBy());
    m.put("approvedAt", e.getApprovedAt() == null ? null : e.getApprovedAt().toString());
    m.put("rejectReason", e.getRejectReason());
    try {
      m.put("employee", employeeService.get(e.getEmployeeId()));
    } catch (ResponseStatusException ignored) {
      m.put("employee", null);
    }
    return m;
  }

  private void requireAccount(Long accountId) {
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown accountId"));
  }

  private void requireAssignment(Long assignmentId, Long accountId) {
    var a =
        assignmentRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), assignmentId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown assignmentId"));
    if (!a.getAccountId().equals(accountId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "assignmentId does not belong to accountId");
    }
  }

  private void requireTask(Long taskId, Long accountId, Long assignmentId) {
    var t =
        taskRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), taskId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown taskId"));
    if (!t.getAccountId().equals(accountId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "taskId does not belong to accountId");
    }
    if (assignmentId != null && !assignmentId.equals(t.getAssignmentId())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "taskId does not belong to assignmentId");
    }
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static Long longOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    try {
      return Long.parseLong(String.valueOf(o));
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private static Long longRequired(Object o, String field) {
    Long v = longOrNull(o);
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
    }
    return v;
  }

  private static BigDecimal requireDecimal(Object o) {
    if (o == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "hours required");
    }
    try {
      return new BigDecimal(String.valueOf(o));
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid hours");
    }
  }

  private static LocalDate parseDateOr(Object o, LocalDate def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    try {
      return LocalDate.parse(String.valueOf(o).trim());
    } catch (Exception ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid date: " + o);
    }
  }
}
