package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmWorkspaceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentRequestEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeEmployeeEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeTaskEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeTimesheetEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmWorkspaceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentRequestRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeEmployeeRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeInvoiceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTaskRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTimesheetRepository;
import com.shopmanagement.crmservice.practice.PracticeMisStatuses;
import com.shopmanagement.crmservice.practice.PracticeTaxMath;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Phase 6 MIS: client profitability, exception dashboard, partner daily briefing, CSV export.
 *
 * <p><b>Cost assumption:</b> labour cost = sum of APPROVED timesheet hours × employee
 * {@code costRatePerHour}. If an employee has no rate, firm setting {@code defaultCostRatePerHour}
 * applies (default ₹500). Revenue = sum of invoice {@code totalAmount} for statuses ISSUED /
 * PARTIAL / PAID with {@code invoiceDate} in the period (credit notes already reduce outstanding
 * but revenue uses invoice total as billed). Profit = revenue − labour cost. Firm overhead /
 * expenses are <em>not</em> allocated to clients in this phase.
 */
@Service
public class PracticeMisService {

  private static final Set<String> REVENUE_STATUSES = Set.of("ISSUED", "PARTIAL", "PAID");
  private static final Set<String> UNPAID_STATUSES = Set.of("ISSUED", "PARTIAL");
  private static final List<String> OPEN_ASSIGNMENT =
      List.of("OPEN", "IN_PROGRESS", "PENDING_REVIEW", "ON_HOLD");
  private static final List<String> OPEN_TASK =
      List.of("NEW", "IN_PROGRESS", "PENDING_REVIEW", "ON_HOLD", "REWORK");
  private static final Set<String> OPEN_DOC_REQUEST =
      Set.of("REQUESTED", "PARTIALLY_RECEIVED", "REJECTED");

  private final CrmWorkspaceRepository workspaceRepository;
  private final CrmAccountRepository accountRepository;
  private final PracticeInvoiceRepository invoiceRepository;
  private final PracticeTimesheetRepository timesheetRepository;
  private final PracticeEmployeeRepository employeeRepository;
  private final PracticeAssignmentRepository assignmentRepository;
  private final PracticeTaskRepository taskRepository;
  private final PracticeDocumentRequestRepository documentRequestRepository;
  private final PracticeEmployeeService employeeService;

  public PracticeMisService(
      CrmWorkspaceRepository workspaceRepository,
      CrmAccountRepository accountRepository,
      PracticeInvoiceRepository invoiceRepository,
      PracticeTimesheetRepository timesheetRepository,
      PracticeEmployeeRepository employeeRepository,
      PracticeAssignmentRepository assignmentRepository,
      PracticeTaskRepository taskRepository,
      PracticeDocumentRequestRepository documentRequestRepository,
      PracticeEmployeeService employeeService) {
    this.workspaceRepository = workspaceRepository;
    this.accountRepository = accountRepository;
    this.invoiceRepository = invoiceRepository;
    this.timesheetRepository = timesheetRepository;
    this.employeeRepository = employeeRepository;
    this.assignmentRepository = assignmentRepository;
    this.taskRepository = taskRepository;
    this.documentRequestRepository = documentRequestRepository;
    this.employeeService = employeeService;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> profitability(LocalDate from, LocalDate to, Long accountId) {
    String tenantId = TenantIds.require();
    LocalDate[] range = normalizeRange(from, to);
    LocalDate start = range[0];
    LocalDate end = range[1];
    BigDecimal defaultCost = defaultCostRate();

    Map<Long, String> accountNames =
        accountRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId).stream()
            .collect(
                Collectors.toMap(CrmAccountEntity::getId, CrmAccountEntity::getName, (a, b) -> a));

    Map<Long, PracticeEmployeeEntity> employees =
        employeeRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscDisplayNameAsc(tenantId)
            .stream()
            .collect(Collectors.toMap(PracticeEmployeeEntity::getId, e -> e, (a, b) -> a));

    Map<Long, Agg> byAccount = new LinkedHashMap<>();

    for (PracticeInvoiceEntity inv :
        invoiceRepository.findByTenantIdAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(tenantId)) {
      if (accountId != null && !accountId.equals(inv.getAccountId())) {
        continue;
      }
      if (!REVENUE_STATUSES.contains(inv.getStatus())) {
        continue;
      }
      if (inv.getInvoiceDate().isBefore(start) || inv.getInvoiceDate().isAfter(end)) {
        continue;
      }
      Agg agg = byAccount.computeIfAbsent(inv.getAccountId(), id -> new Agg());
      agg.revenue = agg.revenue.add(nz(inv.getTotalAmount()));
      agg.invoiceCount++;
      agg.outstanding = agg.outstanding.add(nz(inv.getOutstandingAmount()));
    }

    for (PracticeTimesheetEntity ts :
        timesheetRepository
            .findByTenantIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
                tenantId, start, end)) {
      if (accountId != null && !accountId.equals(ts.getAccountId())) {
        continue;
      }
      if (!PracticeMisStatuses.COST_COUNTED.contains(ts.getStatus())) {
        continue;
      }
      if (!ts.isBillable()) {
        continue;
      }
      PracticeEmployeeEntity emp = employees.get(ts.getEmployeeId());
      BigDecimal rate =
          emp != null && emp.getCostRatePerHour() != null
              ? emp.getCostRatePerHour()
              : defaultCost;
      BigDecimal cost = PracticeTaxMath.money(ts.getHours().multiply(rate));
      Agg agg = byAccount.computeIfAbsent(ts.getAccountId(), id -> new Agg());
      agg.hours = agg.hours.add(ts.getHours());
      agg.cost = agg.cost.add(cost);
      agg.timesheetCount++;
    }

    List<Map<String, Object>> rows = new ArrayList<>();
    BigDecimal totRev = BigDecimal.ZERO;
    BigDecimal totCost = BigDecimal.ZERO;
    BigDecimal totHours = BigDecimal.ZERO;
    for (Map.Entry<Long, Agg> e : byAccount.entrySet()) {
      Agg a = e.getValue();
      BigDecimal profit = a.revenue.subtract(a.cost);
      BigDecimal marginPct =
          a.revenue.compareTo(BigDecimal.ZERO) <= 0
              ? BigDecimal.ZERO
              : profit
                  .multiply(BigDecimal.valueOf(100))
                  .divide(a.revenue, 1, RoundingMode.HALF_UP);
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("accountId", e.getKey());
      row.put("accountName", accountNames.getOrDefault(e.getKey(), "#" + e.getKey()));
      row.put("revenue", a.revenue);
      row.put("labourCost", a.cost);
      row.put("profit", profit);
      row.put("marginPct", marginPct);
      row.put("hours", a.hours);
      row.put("invoiceCount", a.invoiceCount);
      row.put("timesheetCount", a.timesheetCount);
      row.put("outstanding", a.outstanding);
      rows.add(row);
      totRev = totRev.add(a.revenue);
      totCost = totCost.add(a.cost);
      totHours = totHours.add(a.hours);
    }
    rows.sort(
        (a, b) ->
            ((BigDecimal) b.get("profit")).compareTo((BigDecimal) a.get("profit")));

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("from", start.toString());
    out.put("to", end.toString());
    out.put("currency", "INR");
    out.put(
        "costAssumption",
        Map.of(
            "formula",
            "APPROVED billable hours × employee.costRatePerHour",
            "defaultCostRatePerHour",
            defaultCost,
            "revenueBasis",
            "invoice.totalAmount for ISSUED/PARTIAL/PAID in period",
            "excludes",
            "firm overhead / expenses not allocated to clients",
            "note",
            "Heuristic MIS — not statutory P&L"));
    out.put("clients", rows);
    out.put(
        "totals",
        Map.of(
            "revenue",
            totRev,
            "labourCost",
            totCost,
            "profit",
            totRev.subtract(totCost),
            "hours",
            totHours,
            "clientCount",
            rows.size()));
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> exceptions() {
    String tenantId = TenantIds.require();
    LocalDate today = LocalDate.now();
    Map<Long, String> accountNames =
        accountRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId).stream()
            .collect(
                Collectors.toMap(CrmAccountEntity::getId, CrmAccountEntity::getName, (a, b) -> a));

    List<Map<String, Object>> overdueTasks = new ArrayList<>();
    for (PracticeTaskEntity t :
        taskRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId)) {
      if (!OPEN_TASK.contains(t.getStatus())) {
        continue;
      }
      if (t.getDueDate() == null || !t.getDueDate().isBefore(today)) {
        continue;
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("type", "OVERDUE_TASK");
      row.put("id", t.getId());
      row.put("title", t.getTitle());
      row.put("status", t.getStatus());
      row.put("dueDate", t.getDueDate().toString());
      row.put("accountId", t.getAccountId());
      row.put("accountName", accountNames.get(t.getAccountId()));
      row.put("assigneeUserId", t.getAssigneeUserId());
      row.put("assignmentId", t.getAssignmentId());
      overdueTasks.add(row);
    }

    List<Map<String, Object>> overdueAssignments = new ArrayList<>();
    List<Map<String, Object>> complianceRisks = new ArrayList<>();
    for (PracticeAssignmentEntity a :
        assignmentRepository.findByTenantIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
            tenantId)) {
      if (!OPEN_ASSIGNMENT.contains(a.getStatus())) {
        continue;
      }
      boolean overdueDue = a.getDueDate() != null && a.getDueDate().isBefore(today);
      boolean overdueStatutory =
          a.getStatutoryDueDate() != null && a.getStatutoryDueDate().isBefore(today);
      if (overdueDue || overdueStatutory) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("type", "OVERDUE_ASSIGNMENT");
        row.put("id", a.getId());
        row.put("title", a.getTitle());
        row.put("status", a.getStatus());
        row.put("dueDate", a.getDueDate() == null ? null : a.getDueDate().toString());
        row.put(
            "statutoryDueDate",
            a.getStatutoryDueDate() == null ? null : a.getStatutoryDueDate().toString());
        row.put("accountId", a.getAccountId());
        row.put("accountName", accountNames.get(a.getAccountId()));
        row.put("assigneeUserId", a.getAssigneeUserId());
        row.put("complianceStatus", a.getComplianceStatus());
        overdueAssignments.add(row);
      }
      if (a.getComplianceItemId() != null
          && (overdueStatutory
              || "OVERDUE".equalsIgnoreCase(a.getComplianceStatus())
              || (overdueDue && !"FILED".equalsIgnoreCase(a.getComplianceStatus())))) {
        Map<String, Object> risk = new LinkedHashMap<>();
        risk.put("type", "COMPLIANCE_RISK");
        risk.put("id", a.getId());
        risk.put("title", a.getTitle());
        risk.put("complianceStatus", a.getComplianceStatus());
        risk.put(
            "statutoryDueDate",
            a.getStatutoryDueDate() == null ? null : a.getStatutoryDueDate().toString());
        risk.put("dueDate", a.getDueDate() == null ? null : a.getDueDate().toString());
        risk.put("accountId", a.getAccountId());
        risk.put("accountName", accountNames.get(a.getAccountId()));
        risk.put("filedConfirmed", a.isFiledConfirmed());
        complianceRisks.add(risk);
      }
    }

    List<Map<String, Object>> missingDocs = new ArrayList<>();
    for (PracticeDocumentRequestEntity d :
        documentRequestRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId)) {
      if (!OPEN_DOC_REQUEST.contains(d.getStatus())) {
        continue;
      }
      boolean overdue = d.getDueDate() != null && d.getDueDate().isBefore(today);
      // Open requests and rejects always surface; partials only when overdue.
      if ("PARTIALLY_RECEIVED".equals(d.getStatus()) && !overdue) {
        continue;
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("type", "MISSING_DOC");
      row.put("id", d.getId());
      row.put("title", d.getTitle());
      row.put("status", d.getStatus());
      row.put("dueDate", d.getDueDate() == null ? null : d.getDueDate().toString());
      row.put("overdue", overdue);
      row.put("accountId", d.getAccountId());
      row.put("accountName", accountNames.get(d.getAccountId()));
      missingDocs.add(row);
    }

    List<Map<String, Object>> unpaidInvoices = new ArrayList<>();
    for (PracticeInvoiceEntity inv :
        invoiceRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAscIdAsc(
            tenantId, UNPAID_STATUSES)) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("type", "UNPAID_INVOICE");
      row.put("id", inv.getId());
      row.put("invoiceNumber", inv.getInvoiceNumber());
      row.put("status", inv.getStatus());
      row.put("dueDate", inv.getDueDate() == null ? null : inv.getDueDate().toString());
      row.put("outstanding", inv.getOutstandingAmount());
      row.put("totalAmount", inv.getTotalAmount());
      row.put("accountId", inv.getAccountId());
      row.put("accountName", accountNames.get(inv.getAccountId()));
      row.put(
          "overdue",
          inv.getDueDate() != null && inv.getDueDate().isBefore(today));
      unpaidInvoices.add(row);
    }

    long exceptionTotal =
        overdueTasks.size()
            + overdueAssignments.size()
            + missingDocs.size()
            + unpaidInvoices.size()
            + complianceRisks.size();

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("asOf", Instant.now().toString());
    out.put(
        "counts",
        Map.of(
            "overdueTasks",
            overdueTasks.size(),
            "overdueAssignments",
            overdueAssignments.size(),
            "missingDocs",
            missingDocs.size(),
            "unpaidInvoices",
            unpaidInvoices.size(),
            "complianceRisks",
            complianceRisks.size(),
            "total",
            exceptionTotal));
    out.put("overdueTasks", overdueTasks);
    out.put("overdueAssignments", overdueAssignments);
    out.put("missingDocs", missingDocs);
    out.put("unpaidInvoices", unpaidInvoices);
    out.put("complianceRisks", complianceRisks);
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> partnerBriefing() {
    String tenantId = TenantIds.require();
    LocalDate today = LocalDate.now();
    Map<Long, String> accountNames =
        accountRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId).stream()
            .collect(
                Collectors.toMap(CrmAccountEntity::getId, CrmAccountEntity::getName, (a, b) -> a));

    List<Map<String, Object>> todaysDeadlines = new ArrayList<>();
    for (PracticeAssignmentEntity a :
        assignmentRepository.findByTenantIdAndDueDateBetweenAndDeletedAtIsNullOrderByDueDateAsc(
            tenantId, today, today)) {
      if (!OPEN_ASSIGNMENT.contains(a.getStatus())) {
        continue;
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("kind", "ASSIGNMENT");
      row.put("id", a.getId());
      row.put("title", a.getTitle());
      row.put("accountId", a.getAccountId());
      row.put("accountName", accountNames.get(a.getAccountId()));
      row.put("assigneeUserId", a.getAssigneeUserId());
      row.put("dueDate", a.getDueDate().toString());
      todaysDeadlines.add(row);
    }
    for (PracticeTaskEntity t :
        taskRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId)) {
      if (!OPEN_TASK.contains(t.getStatus())) {
        continue;
      }
      if (t.getDueDate() == null || !t.getDueDate().equals(today)) {
        continue;
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("kind", "TASK");
      row.put("id", t.getId());
      row.put("title", t.getTitle());
      row.put("accountId", t.getAccountId());
      row.put("accountName", accountNames.get(t.getAccountId()));
      row.put("assigneeUserId", t.getAssigneeUserId());
      row.put("dueDate", t.getDueDate().toString());
      todaysDeadlines.add(row);
    }

    List<Map<String, Object>> approvals = new ArrayList<>();
    for (PracticeTaskEntity t :
        taskRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
            tenantId, "PENDING_REVIEW")) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("kind", "TASK_REVIEW");
      row.put("id", t.getId());
      row.put("title", t.getTitle());
      row.put("accountId", t.getAccountId());
      row.put("accountName", accountNames.get(t.getAccountId()));
      row.put("reviewerUserId", t.getReviewerUserId());
      approvals.add(row);
    }
    for (PracticeAssignmentEntity a :
        assignmentRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
            tenantId, "PENDING_REVIEW")) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("kind", "ASSIGNMENT_REVIEW");
      row.put("id", a.getId());
      row.put("title", a.getTitle());
      row.put("accountId", a.getAccountId());
      row.put("accountName", accountNames.get(a.getAccountId()));
      row.put("reviewerUserId", a.getReviewerUserId());
      approvals.add(row);
    }
    long timesheetsPending =
        timesheetRepository.countByTenantIdAndStatusAndDeletedAtIsNull(tenantId, "SUBMITTED");
    if (timesheetsPending > 0) {
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("kind", "TIMESHEET_APPROVAL");
      row.put("count", timesheetsPending);
      row.put("title", timesheetsPending + " timesheet(s) awaiting approval");
      approvals.add(row);
    }

    List<Map<String, Object>> overload =
        employeeService.workload().stream()
            .filter(r -> Boolean.TRUE.equals(r.get("overloaded")))
            .map(
                r -> {
                  Map<String, Object> m = new LinkedHashMap<>();
                  m.put("employeeId", r.get("id"));
                  m.put("displayName", r.get("displayName"));
                  m.put("utilizationPct", r.get("utilizationPct"));
                  m.put("openAssignments", r.get("openAssignments"));
                  m.put("openTasks", r.get("openTasks"));
                  m.put("hoursThisWeek", r.get("hoursThisWeek"));
                  return m;
                })
            .toList();

    List<Map<String, Object>> collectionsDue = new ArrayList<>();
    BigDecimal collectionsDueTotal = BigDecimal.ZERO;
    for (PracticeInvoiceEntity inv :
        invoiceRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAscIdAsc(
            tenantId, UNPAID_STATUSES)) {
      boolean dueTodayOrOverdue =
          inv.getDueDate() != null && !inv.getDueDate().isAfter(today);
      if (!dueTodayOrOverdue) {
        continue;
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", inv.getId());
      row.put("invoiceNumber", inv.getInvoiceNumber());
      row.put("dueDate", inv.getDueDate().toString());
      row.put("outstanding", inv.getOutstandingAmount());
      row.put("accountId", inv.getAccountId());
      row.put("accountName", accountNames.get(inv.getAccountId()));
      row.put("overdue", inv.getDueDate().isBefore(today));
      collectionsDue.add(row);
      collectionsDueTotal = collectionsDueTotal.add(nz(inv.getOutstandingAmount()));
    }

    Map<String, Object> exceptions = exceptions();
    @SuppressWarnings("unchecked")
    Map<String, Object> exceptionCounts =
        exceptions.get("counts") instanceof Map<?, ?> m
            ? (Map<String, Object>) m
            : Map.of();

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("asOf", Instant.now().toString());
    out.put("date", today.toString());
    out.put("todaysDeadlines", todaysDeadlines);
    out.put("approvals", approvals);
    out.put("overload", overload);
    out.put("collectionsDue", collectionsDue);
    out.put("collectionsDueTotal", collectionsDueTotal);
    out.put(
        "summary",
        Map.of(
            "deadlinesToday",
            todaysDeadlines.size(),
            "approvalsPending",
            approvals.size(),
            "teamOverloaded",
            overload.size(),
            "collectionsDueCount",
            collectionsDue.size(),
            "collectionsDueTotal",
            collectionsDueTotal,
            "exceptionsTotal",
            exceptionCounts.getOrDefault("total", 0)));
    return out;
  }

  @Transactional(readOnly = true)
  public String exportCsv(String report, LocalDate from, LocalDate to) {
    String kind = report == null ? "" : report.trim().toLowerCase(Locale.ROOT);
    return switch (kind) {
      case "profitability" -> exportProfitabilityCsv(from, to);
      case "timesheets" -> exportTimesheetsCsv(from, to);
      case "exceptions" -> exportExceptionsCsv();
      case "workload" -> exportWorkloadCsv();
      case "briefing" -> exportBriefingCsv();
      default -> throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "report must be one of: profitability, timesheets, exceptions, workload, briefing");
    };
  }

  private String exportProfitabilityCsv(LocalDate from, LocalDate to) {
    Map<String, Object> data = profitability(from, to, null);
    StringBuilder sb = new StringBuilder();
    sb.append("accountId,accountName,revenue,labourCost,profit,marginPct,hours,invoiceCount,timesheetCount,outstanding\n");
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> clients =
        data.get("clients") instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
    for (Map<String, Object> c : clients) {
      sb.append(csv(c.get("accountId")))
          .append(',')
          .append(csv(c.get("accountName")))
          .append(',')
          .append(csv(c.get("revenue")))
          .append(',')
          .append(csv(c.get("labourCost")))
          .append(',')
          .append(csv(c.get("profit")))
          .append(',')
          .append(csv(c.get("marginPct")))
          .append(',')
          .append(csv(c.get("hours")))
          .append(',')
          .append(csv(c.get("invoiceCount")))
          .append(',')
          .append(csv(c.get("timesheetCount")))
          .append(',')
          .append(csv(c.get("outstanding")))
          .append('\n');
    }
    return sb.toString();
  }

  private String exportTimesheetsCsv(LocalDate from, LocalDate to) {
    LocalDate[] range = normalizeRange(from, to);
    List<PracticeTimesheetEntity> rows =
        timesheetRepository
            .findByTenantIdAndWorkDateBetweenAndDeletedAtIsNullOrderByWorkDateDescIdDesc(
                TenantIds.require(), range[0], range[1]);
    StringBuilder sb = new StringBuilder();
    sb.append("id,employeeId,accountId,assignmentId,taskId,workDate,hours,billable,status,description\n");
    for (PracticeTimesheetEntity t : rows) {
      sb.append(csv(t.getId()))
          .append(',')
          .append(csv(t.getEmployeeId()))
          .append(',')
          .append(csv(t.getAccountId()))
          .append(',')
          .append(csv(t.getAssignmentId()))
          .append(',')
          .append(csv(t.getTaskId()))
          .append(',')
          .append(csv(t.getWorkDate()))
          .append(',')
          .append(csv(t.getHours()))
          .append(',')
          .append(csv(t.isBillable()))
          .append(',')
          .append(csv(t.getStatus()))
          .append(',')
          .append(csv(t.getDescription()))
          .append('\n');
    }
    return sb.toString();
  }

  private String exportExceptionsCsv() {
    Map<String, Object> data = exceptions();
    StringBuilder sb = new StringBuilder();
    sb.append("section,type,id,title,status,dueDate,accountId,accountName,extra\n");
    appendExceptionSection(sb, "overdueTasks", data);
    appendExceptionSection(sb, "overdueAssignments", data);
    appendExceptionSection(sb, "missingDocs", data);
    appendExceptionSection(sb, "unpaidInvoices", data);
    appendExceptionSection(sb, "complianceRisks", data);
    return sb.toString();
  }

  @SuppressWarnings("unchecked")
  private void appendExceptionSection(StringBuilder sb, String section, Map<String, Object> data) {
    List<Map<String, Object>> rows =
        data.get(section) instanceof List<?> l ? (List<Map<String, Object>>) l : List.of();
    for (Map<String, Object> r : rows) {
      Object extra =
          r.getOrDefault(
              "outstanding",
              r.getOrDefault("assigneeUserId", r.getOrDefault("complianceStatus", "")));
      sb.append(csv(section))
          .append(',')
          .append(csv(r.get("type")))
          .append(',')
          .append(csv(r.get("id")))
          .append(',')
          .append(csv(Objects.toString(r.get("title"), Objects.toString(r.get("invoiceNumber"), ""))))
          .append(',')
          .append(csv(r.get("status")))
          .append(',')
          .append(csv(r.get("dueDate")))
          .append(',')
          .append(csv(r.get("accountId")))
          .append(',')
          .append(csv(r.get("accountName")))
          .append(',')
          .append(csv(extra))
          .append('\n');
    }
  }

  private String exportWorkloadCsv() {
    StringBuilder sb = new StringBuilder();
    sb.append(
        "employeeId,displayName,roleCode,openAssignments,openTasks,overdueAssignments,hoursThisWeek,capacityHoursWeek,utilizationPct,overloaded\n");
    for (Map<String, Object> r : employeeService.workload()) {
      sb.append(csv(r.get("id")))
          .append(',')
          .append(csv(r.get("displayName")))
          .append(',')
          .append(csv(r.get("roleCode")))
          .append(',')
          .append(csv(r.get("openAssignments")))
          .append(',')
          .append(csv(r.get("openTasks")))
          .append(',')
          .append(csv(r.get("overdueAssignments")))
          .append(',')
          .append(csv(r.get("hoursThisWeek")))
          .append(',')
          .append(csv(r.get("capacityHoursWeek")))
          .append(',')
          .append(csv(r.get("utilizationPct")))
          .append(',')
          .append(csv(r.get("overloaded")))
          .append('\n');
    }
    return sb.toString();
  }

  private String exportBriefingCsv() {
    Map<String, Object> b = partnerBriefing();
    StringBuilder sb = new StringBuilder();
    sb.append("section,key,value\n");
    @SuppressWarnings("unchecked")
    Map<String, Object> summary =
        b.get("summary") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    for (Map.Entry<String, Object> e : summary.entrySet()) {
      sb.append("summary,").append(csv(e.getKey())).append(',').append(csv(e.getValue())).append('\n');
    }
    return sb.toString();
  }

  private BigDecimal defaultCostRate() {
    String tenantId = TenantIds.require();
    CrmWorkspaceEntity ws =
        workspaceRepository.findByTenantIdAndDeletedAtIsNull(tenantId).orElse(null);
    if (ws != null && ws.getSettingsJson() != null) {
      Object v = ws.getSettingsJson().get("defaultCostRatePerHour");
      if (v != null) {
        try {
          return PracticeTaxMath.money(new BigDecimal(String.valueOf(v)));
        } catch (Exception ignored) {
          // fall through
        }
      }
    }
    return new BigDecimal("500.00");
  }

  private static LocalDate[] normalizeRange(LocalDate from, LocalDate to) {
    LocalDate end = to == null ? LocalDate.now() : to;
    LocalDate start = from == null ? YearMonth.from(end).atDay(1) : from;
    if (start.isAfter(end)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "from must be on or before to");
    }
    return new LocalDate[] {start, end};
  }

  private static BigDecimal nz(BigDecimal v) {
    return v == null ? BigDecimal.ZERO : v;
  }

  private static String csv(Object value) {
    if (value == null) {
      return "";
    }
    String s = String.valueOf(value);
    if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
      return "\"" + s.replace("\"", "\"\"") + "\"";
    }
    return s;
  }

  private static final class Agg {
    BigDecimal revenue = BigDecimal.ZERO;
    BigDecimal cost = BigDecimal.ZERO;
    BigDecimal hours = BigDecimal.ZERO;
    BigDecimal outstanding = BigDecimal.ZERO;
    int invoiceCount;
    int timesheetCount;
  }
}
