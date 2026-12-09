package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeExpenseCategoryEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeExpenseEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeExpenseCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeExpenseRepository;
import com.shopmanagement.crmservice.practice.PracticeTaxMath;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeExpenseService {

  private final PracticeExpenseCategoryRepository categoryRepository;
  private final PracticeExpenseRepository expenseRepository;
  private final PracticeFinanceAuditService financeAuditService;

  public PracticeExpenseService(
      PracticeExpenseCategoryRepository categoryRepository,
      PracticeExpenseRepository expenseRepository,
      PracticeFinanceAuditService financeAuditService) {
    this.categoryRepository = categoryRepository;
    this.expenseRepository = expenseRepository;
    this.financeAuditService = financeAuditService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listCategories() {
    return categoryRepository
        .findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(TenantIds.require())
        .stream()
        .map(PracticeExpenseService::toCategory)
        .toList();
  }

  @Transactional
  public List<Map<String, Object>> seedCategories() {
    String tenantId = TenantIds.require();
    seed(tenantId, "RENT", "Rent & utilities", 10);
    seed(tenantId, "SALARY", "Staff salary", 20);
    seed(tenantId, "TRAVEL", "Travel & conveyance", 30);
    seed(tenantId, "SOFTWARE", "Software & subscriptions", 40);
    seed(tenantId, "PROFESSIONAL", "Professional fees", 50);
    seed(tenantId, "OFFICE", "Office supplies", 60);
    seed(tenantId, "OTHER", "Other", 90);
    return listCategories();
  }

  @Transactional
  public Map<String, Object> createCategory(Map<String, Object> body) {
    String code = str(body.get("code"));
    String name = str(body.get("name"));
    if (code == null || code.isBlank() || name == null || name.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code and name required");
    }
    PracticeExpenseCategoryEntity e = new PracticeExpenseCategoryEntity();
    e.setTenantId(TenantIds.require());
    e.setCode(code.trim().toUpperCase(Locale.ROOT));
    e.setName(name.trim());
    e.setDescription(str(body.get("description")));
    e.setSortOrder(intOr(body.get("sortOrder"), 0));
    e.setActive(body.get("active") == null || Boolean.parseBoolean(String.valueOf(body.get("active"))));
    PracticeExpenseCategoryEntity saved = categoryRepository.save(e);
    financeAuditService.record(
        "EXPENSE_CATEGORY", saved.getId(), "CREATED", saved.getCode(), Map.of("name", saved.getName()));
    return toCategory(saved);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listExpenses() {
    return expenseRepository
        .findByTenantIdAndDeletedAtIsNullOrderByExpenseDateDescIdDesc(TenantIds.require())
        .stream()
        .map(PracticeExpenseService::toExpense)
        .toList();
  }

  @Transactional
  public Map<String, Object> createExpense(Map<String, Object> body) {
    BigDecimal amount = PracticeTaxMath.money(requireDecimal(body.get("amount")));
    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount must be positive");
    }
    String description = str(body.get("description"));
    if (description == null || description.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "description required");
    }
    Long categoryId = longOrNull(body.get("categoryId"));
    if (categoryId != null) {
      categoryRepository
          .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), categoryId)
          .orElseThrow(
              () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown categoryId"));
    }
    PracticeExpenseEntity e = new PracticeExpenseEntity();
    e.setTenantId(TenantIds.require());
    e.setCategoryId(categoryId);
    e.setExpenseDate(parseDateOr(body.get("expenseDate"), LocalDate.now()));
    e.setAmount(amount);
    e.setDescription(description);
    e.setVendorName(str(body.get("vendorName"))); // optional vendor
    e.setPaymentMethod(str(body.get("paymentMethod")));
    e.setReference(str(body.get("reference")));
    PracticeExpenseEntity saved = expenseRepository.save(e);
    financeAuditService.record(
        "EXPENSE",
        saved.getId(),
        "CREATED",
        "Expense ₹" + amount,
        Map.of("vendorName", saved.getVendorName() == null ? "" : saved.getVendorName()));
    return toExpense(saved);
  }

  @Transactional
  public Map<String, Object> softDeleteExpense(Long id) {
    PracticeExpenseEntity e =
        expenseRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));
    e.softDelete();
    expenseRepository.save(e);
    financeAuditService.record("EXPENSE", id, "DELETED", "Expense soft-deleted", Map.of());
    return Map.of("id", id, "deleted", true);
  }

  @Transactional(readOnly = true)
  public BigDecimal expensesMtd() {
    LocalDate today = LocalDate.now();
    return PracticeTaxMath.money(
        expenseRepository.sumInPeriod(TenantIds.require(), today.withDayOfMonth(1), today));
  }

  private void seed(String tenantId, String code, String name, int sort) {
    if (categoryRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
      return;
    }
    PracticeExpenseCategoryEntity e = new PracticeExpenseCategoryEntity();
    e.setTenantId(tenantId);
    e.setCode(code);
    e.setName(name);
    e.setSortOrder(sort);
    e.setActive(true);
    categoryRepository.save(e);
  }

  private static Map<String, Object> toCategory(PracticeExpenseCategoryEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("code", e.getCode());
    m.put("name", e.getName());
    m.put("description", e.getDescription());
    m.put("sortOrder", e.getSortOrder());
    m.put("active", e.isActive());
    return m;
  }

  private static Map<String, Object> toExpense(PracticeExpenseEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("categoryId", e.getCategoryId());
    m.put("expenseDate", e.getExpenseDate() == null ? null : e.getExpenseDate().toString());
    m.put("amount", e.getAmount());
    m.put("description", e.getDescription());
    m.put("vendorName", e.getVendorName());
    m.put("paymentMethod", e.getPaymentMethod());
    m.put("reference", e.getReference());
    return m;
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static Long longOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    try {
      return Long.parseLong(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private static int intOr(Object o, int def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      return def;
    }
  }

  private static BigDecimal requireDecimal(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount required");
    }
    try {
      return new BigDecimal(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount invalid");
    }
  }

  private static LocalDate parseDateOr(Object o, LocalDate def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    String s = String.valueOf(o).trim();
    return LocalDate.parse(s.substring(0, Math.min(10, s.length())));
  }
}
