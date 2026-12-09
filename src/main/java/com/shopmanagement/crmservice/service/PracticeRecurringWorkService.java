package com.shopmanagement.crmservice.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeClientSubscriptionEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeComplianceItemEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeClientSubscriptionRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeComplianceItemRepository;
import com.shopmanagement.crmservice.practice.PracticePeriodKeys;
import com.shopmanagement.crmservice.practice.PracticeWorkflowStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Generates period assignments/tasks from active client subscriptions (+ optional compliance
 * masters). Idempotent via unique period keys.
 */
@Service
public class PracticeRecurringWorkService {

  private final PracticeClientSubscriptionRepository subscriptionRepository;
  private final PracticeComplianceItemRepository complianceItemRepository;
  private final CrmAccountRepository accountRepository;
  private final PracticeAssignmentService assignmentService;
  private final PracticeTaskService taskService;

  public PracticeRecurringWorkService(
      PracticeClientSubscriptionRepository subscriptionRepository,
      PracticeComplianceItemRepository complianceItemRepository,
      CrmAccountRepository accountRepository,
      PracticeAssignmentService assignmentService,
      PracticeTaskService taskService) {
    this.subscriptionRepository = subscriptionRepository;
    this.complianceItemRepository = complianceItemRepository;
    this.accountRepository = accountRepository;
    this.assignmentService = assignmentService;
    this.taskService = taskService;
  }

  @Transactional
  public Map<String, Object> generate(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    LocalDate anchor = dateOr(body.get("anchorDate"), LocalDate.now());
    Long accountIdFilter = longOrNull(body.get("accountId"));
    boolean includeCompliance = !Boolean.FALSE.equals(boolObj(body.get("includeCompliance")));
    boolean createTask = !Boolean.FALSE.equals(boolObj(body.get("createDefaultTask")));

    List<Map<String, Object>> created = new ArrayList<>();
    List<Map<String, Object>> skipped = new ArrayList<>();

    List<PracticeClientSubscriptionEntity> subs =
        subscriptionRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
            tenantId, "ACTIVE");
    for (PracticeClientSubscriptionEntity sub : subs) {
      if (accountIdFilter != null && !accountIdFilter.equals(sub.getAccountId())) {
        continue;
      }
      if ("ONE_TIME".equalsIgnoreCase(sub.getFeeFrequency())) {
        continue;
      }
      String periodKey = PracticePeriodKeys.forFrequency(sub.getFeeFrequency(), anchor);
      PracticeAssignmentEntity draft = new PracticeAssignmentEntity();
      draft.setTenantId(tenantId);
      draft.setAccountId(sub.getAccountId());
      draft.setSubscriptionId(sub.getId());
      draft.setServiceItemId(sub.getServiceItemId());
      draft.setPeriodKey(periodKey);
      draft.setTitle(sub.getServiceName() + " (" + periodKey + ")");
      draft.setStatus("OPEN");
      int day = sub.getBillingDay() == null ? 11 : sub.getBillingDay();
      draft.setDueDate(PracticePeriodKeys.dueDateFor(sub.getFeeFrequency(), day, null, anchor));

      PracticeAssignmentService.RecurringResult result = assignmentService.findOrCreateRecurring(draft);
      Map<String, Object> map = PracticeAssignmentService.toMap(result.assignment());
      map.put("source", "SUBSCRIPTION");
      if (result.created()) {
        if (createTask) {
          taskService.createDefaultForAssignment(result.assignment());
        }
        created.add(map);
      } else {
        map.put("reason", "DUPLICATE_PERIOD");
        skipped.add(map);
      }
    }

    if (includeCompliance) {
      List<PracticeComplianceItemEntity> items =
          complianceItemRepository
              .findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
      List<Long> accountIds = resolveAccountIds(tenantId, accountIdFilter);
      for (PracticeComplianceItemEntity item : items) {
        if (!isEffective(item, anchor) || "ONE_TIME".equalsIgnoreCase(item.getFrequency())) {
          continue;
        }
        String periodKey = PracticePeriodKeys.forFrequency(item.getFrequency(), anchor);
        LocalDate due =
            PracticePeriodKeys.dueDateFor(
                item.getFrequency(), item.getDueDayOfMonth(), item.getDueMonthOfYear(), anchor);
        for (Long accountId : accountIds) {
          PracticeAssignmentEntity draft = new PracticeAssignmentEntity();
          draft.setTenantId(tenantId);
          draft.setAccountId(accountId);
          draft.setComplianceItemId(item.getId());
          draft.setPeriodKey(periodKey);
          draft.setTitle(item.getName() + " (" + periodKey + ")");
          draft.setStatus("OPEN");
          draft.setComplianceStatus(PracticeWorkflowStatuses.normalizeCompliance("PENDING"));
          draft.setDueDate(due);
          draft.setStatutoryDueDate(due);

          PracticeAssignmentService.RecurringResult result =
              assignmentService.findOrCreateRecurring(draft);
          Map<String, Object> map = PracticeAssignmentService.toMap(result.assignment());
          map.put("source", "COMPLIANCE");
          if (result.created()) {
            if (createTask) {
              taskService.createDefaultForAssignment(result.assignment());
            }
            created.add(map);
          } else {
            map.put("reason", "DUPLICATE_PERIOD");
            skipped.add(map);
          }
        }
      }
    }

    Map<String, Object> out = new LinkedHashMap<>();
    out.put("anchorDate", anchor.toString());
    out.put("createdCount", created.size());
    out.put("skippedCount", skipped.size());
    out.put("created", created);
    out.put("skipped", skipped);
    return out;
  }

  private List<Long> resolveAccountIds(String tenantId, Long accountIdFilter) {
    List<Long> accountIds = new ArrayList<>();
    if (accountIdFilter != null) {
      accountIds.add(accountIdFilter);
      return accountIds;
    }
    accountRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(tenantId).stream()
        .filter(a -> "ACTIVE".equalsIgnoreCase(a.getClientStatus()))
        .forEach(a -> accountIds.add(a.getId()));
    return accountIds;
  }

  private static boolean isEffective(PracticeComplianceItemEntity item, LocalDate anchor) {
    if (item.getEffectiveFrom() != null && anchor.isBefore(item.getEffectiveFrom())) {
      return false;
    }
    if (item.getEffectiveTo() != null && anchor.isAfter(item.getEffectiveTo())) {
      return false;
    }
    return true;
  }

  private static LocalDate dateOr(Object o, LocalDate def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    return LocalDate.parse(String.valueOf(o).trim());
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
    } catch (Exception e) {
      return null;
    }
  }

  private static Boolean boolObj(Object o) {
    if (o == null) {
      return null;
    }
    if (o instanceof Boolean b) {
      return b;
    }
    return Boolean.parseBoolean(String.valueOf(o));
  }
}
