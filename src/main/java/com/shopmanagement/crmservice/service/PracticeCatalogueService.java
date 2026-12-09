package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeServiceCategoryEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeServiceItemEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeServiceItemRepository;
import com.shopmanagement.crmservice.practice.PracticeFeeFrequencies;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * CA/CS practice service catalogue (Phase 2) — categories A–F + catalogue items. Real DB CRUD.
 */
@Service
public class PracticeCatalogueService {

  /** Architecture categories A–F. */
  private static final List<String[]> DEFAULT_CATEGORIES =
      List.of(
          new String[] {"A", "GST", "GST", "GST returns, reconciliations, notices"},
          new String[] {"B", "IT", "Income tax", "ITR, advance tax, assessments"},
          new String[] {"C", "ROC_MCA", "ROC / MCA", "Company and LLP filings"},
          new String[] {"D", "AUDIT", "Audit & assurance", "Statutory, tax, internal audit"},
          new String[] {"E", "ACCOUNTING", "Accounting", "Books, MIS, payroll accounting"},
          new String[] {"F", "OTHER", "Other", "Advisory and miscellaneous services"});

  private static final List<String[]> DEFAULT_ITEMS =
      List.of(
          new String[] {"GST", "GST_GSTR1", "GSTR-1 filing", "Monthly/quarterly GSTR-1", "5000", "MONTHLY"},
          new String[] {"GST", "GST_GSTR3B", "GSTR-3B filing", "Monthly GSTR-3B", "4000", "MONTHLY"},
          new String[] {"IT", "IT_ITR", "Income tax return", "Individual/entity ITR", "7500", "YEARLY"},
          new String[] {"IT", "IT_ADVANCE", "Advance tax compliance", "Advance tax calendar support", "3000", "QUARTERLY"},
          new String[] {"ROC_MCA", "ROC_AOC4", "AOC-4 filing", "Financial statements filing", "12000", "YEARLY"},
          new String[] {"ROC_MCA", "ROC_MGT7", "MGT-7 filing", "Annual return", "8000", "YEARLY"},
          new String[] {"AUDIT", "AUDIT_STAT", "Statutory audit", "Companies Act statutory audit", "50000", "YEARLY"},
          new String[] {"AUDIT", "AUDIT_TAX", "Tax audit", "Income-tax tax audit", "35000", "YEARLY"},
          new String[] {"ACCOUNTING", "ACC_BOOKS", "Bookkeeping retainership", "Monthly books and bank recon", "15000", "MONTHLY"},
          new String[] {"ACCOUNTING", "ACC_PAYROLL", "Payroll processing", "Salary, TDS, payslips", "8000", "MONTHLY"},
          new String[] {"OTHER", "ADV_CONSULT", "Advisory consulting", "One-time consulting engagement", "10000", "ONE_TIME"});

  private final PracticeServiceCategoryRepository categoryRepository;
  private final PracticeServiceItemRepository itemRepository;

  public PracticeCatalogueService(
      PracticeServiceCategoryRepository categoryRepository,
      PracticeServiceItemRepository itemRepository) {
    this.categoryRepository = categoryRepository;
    this.itemRepository = itemRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listCategories() {
    return categoryRepository
        .findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(TenantIds.require())
        .stream()
        .map(PracticeCatalogueService::toCategory)
        .toList();
  }

  @Transactional
  public Map<String, Object> createCategory(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    String code = requireCode(body.get("code"));
    if (categoryRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Category code already exists");
    }
    PracticeServiceCategoryEntity cat = new PracticeServiceCategoryEntity();
    cat.setTenantId(tenantId);
    cat.setCode(code);
    cat.setName(requireName(body.get("name")));
    cat.setDescription(str(body.get("description")));
    cat.setLetter(normalizeLetter(str(body.get("letter"))));
    cat.setActive(body.get("active") == null || bool(body.get("active")));
    cat.setSortOrder(intOr(body.get("sortOrder"), nextCategorySort(tenantId)));
    return toCategory(categoryRepository.save(cat));
  }

  @Transactional
  public Map<String, Object> updateCategory(Long id, Map<String, Object> body) {
    PracticeServiceCategoryEntity cat = requireCategory(id);
    if (body.containsKey("name") && str(body.get("name")) != null) {
      cat.setName(requireName(body.get("name")));
    }
    if (body.containsKey("description")) {
      cat.setDescription(str(body.get("description")));
    }
    if (body.containsKey("letter")) {
      cat.setLetter(normalizeLetter(str(body.get("letter"))));
    }
    if (body.containsKey("active")) {
      cat.setActive(bool(body.get("active")));
    }
    if (body.containsKey("sortOrder")) {
      cat.setSortOrder(intOr(body.get("sortOrder"), cat.getSortOrder()));
    }
    cat.touch();
    return toCategory(categoryRepository.save(cat));
  }

  @Transactional
  public Map<String, Object> softDeleteCategory(Long id) {
    PracticeServiceCategoryEntity cat = requireCategory(id);
    cat.softDelete();
    categoryRepository.save(cat);
    return Map.of("id", id, "deleted", true);
  }

  @Transactional
  public List<Map<String, Object>> seedDefaultCategories() {
    seedDefaultCategories(TenantIds.require());
    return listCategories();
  }

  public void seedDefaultCategories(String tenantId) {
    int sort = 10;
    for (String[] row : DEFAULT_CATEGORIES) {
      var existing = categoryRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, row[1]);
      if (existing.isPresent()) {
        PracticeServiceCategoryEntity cat = existing.get();
        if (cat.getLetter() == null) {
          cat.setLetter(row[0]);
          cat.touch();
          categoryRepository.save(cat);
        }
        continue;
      }
      PracticeServiceCategoryEntity cat = new PracticeServiceCategoryEntity();
      cat.setTenantId(tenantId);
      cat.setLetter(row[0]);
      cat.setCode(row[1]);
      cat.setName(row[2]);
      cat.setDescription(row[3]);
      cat.setActive(true);
      cat.setSortOrder(sort);
      categoryRepository.save(cat);
      sort += 10;
    }
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listItems(Long categoryId) {
    String tenantId = TenantIds.require();
    List<PracticeServiceItemEntity> rows =
        categoryId == null
            ? itemRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId)
            : itemRepository.findByTenantIdAndCategoryIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
                tenantId, categoryId);
    return rows.stream().map(this::toItem).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> getItem(Long id) {
    return toItem(requireItem(id));
  }

  @Transactional
  public Map<String, Object> createItem(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long categoryId = longOrNull(body.get("categoryId"));
    if (categoryId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "categoryId is required");
    }
    requireCategory(categoryId);
    String code = requireCode(body.get("code"));
    if (itemRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Service code already exists");
    }
    PracticeServiceItemEntity item = new PracticeServiceItemEntity();
    item.setTenantId(tenantId);
    item.setCategoryId(categoryId);
    item.setCode(code);
    item.setName(requireName(body.get("name")));
    item.setDescription(str(body.get("description")));
    item.setDefaultFee(decimalOrNull(body.get("defaultFee")));
    item.setFeeFrequency(PracticeFeeFrequencies.normalize(str(body.get("feeFrequency"))));
    item.setSacCode(str(body.get("sacCode")));
    item.setActive(body.get("active") == null || bool(body.get("active")));
    item.setSortOrder(intOr(body.get("sortOrder"), 0));
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      item.setAttributes(castMap(attrs));
    }
    return toItem(itemRepository.save(item));
  }

  @Transactional
  public Map<String, Object> updateItem(Long id, Map<String, Object> body) {
    PracticeServiceItemEntity item = requireItem(id);
    if (body.containsKey("categoryId") && body.get("categoryId") != null) {
      Long categoryId = longOrNull(body.get("categoryId"));
      requireCategory(categoryId);
      item.setCategoryId(categoryId);
    }
    if (body.containsKey("name") && str(body.get("name")) != null) {
      item.setName(requireName(body.get("name")));
    }
    if (body.containsKey("description")) {
      item.setDescription(str(body.get("description")));
    }
    if (body.containsKey("defaultFee")) {
      item.setDefaultFee(decimalOrNull(body.get("defaultFee")));
    }
    if (body.containsKey("feeFrequency")) {
      item.setFeeFrequency(PracticeFeeFrequencies.normalize(str(body.get("feeFrequency"))));
    }
    if (body.containsKey("sacCode")) {
      item.setSacCode(str(body.get("sacCode")));
    }
    if (body.containsKey("active")) {
      item.setActive(bool(body.get("active")));
    }
    if (body.containsKey("sortOrder")) {
      item.setSortOrder(intOr(body.get("sortOrder"), item.getSortOrder()));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      item.setAttributes(castMap(attrs));
    }
    item.touch();
    return toItem(itemRepository.save(item));
  }

  @Transactional
  public Map<String, Object> softDeleteItem(Long id) {
    PracticeServiceItemEntity item = requireItem(id);
    item.softDelete();
    itemRepository.save(item);
    return Map.of("id", id, "deleted", true);
  }

  @Transactional
  public List<Map<String, Object>> seedDefaultCatalogue() {
    String tenantId = TenantIds.require();
    seedDefaultCategories(tenantId);
    for (String[] row : DEFAULT_ITEMS) {
      if (itemRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, row[1]).isPresent()) {
        continue;
      }
      PracticeServiceCategoryEntity cat =
          categoryRepository
              .findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, row[0])
              .orElseThrow(
                  () ->
                      new ResponseStatusException(
                          HttpStatus.INTERNAL_SERVER_ERROR, "Missing category " + row[0]));
      PracticeServiceItemEntity item = new PracticeServiceItemEntity();
      item.setTenantId(tenantId);
      item.setCategoryId(cat.getId());
      item.setCode(row[1]);
      item.setName(row[2]);
      item.setDescription(row[3]);
      item.setDefaultFee(new BigDecimal(row[4]));
      item.setFeeFrequency(PracticeFeeFrequencies.normalize(row[5]));
      item.setActive(true);
      item.setSortOrder(0);
      itemRepository.save(item);
    }
    return listItems(null);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> catalogueSnapshot() {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("categories", listCategories());
    out.put("services", listItems(null));
    return out;
  }

  private PracticeServiceCategoryEntity requireCategory(Long id) {
    return categoryRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category not found"));
  }

  private PracticeServiceItemEntity requireItem(Long id) {
    return itemRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service item not found"));
  }

  private int nextCategorySort(String tenantId) {
    return (int) (categoryRepository.countByTenantIdAndDeletedAtIsNull(tenantId) + 1) * 10;
  }

  static Map<String, Object> toCategory(PracticeServiceCategoryEntity c) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", c.getId());
    m.put("code", c.getCode());
    m.put("name", c.getName());
    m.put("description", c.getDescription());
    m.put("letter", c.getLetter());
    m.put("active", c.isActive());
    m.put("sortOrder", c.getSortOrder());
    return m;
  }

  private Map<String, Object> toItem(PracticeServiceItemEntity i) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", i.getId());
    m.put("categoryId", i.getCategoryId());
    m.put("code", i.getCode());
    m.put("name", i.getName());
    m.put("description", i.getDescription());
    m.put("defaultFee", i.getDefaultFee());
    m.put("feeFrequency", i.getFeeFrequency());
    m.put("sacCode", i.getSacCode());
    m.put("active", i.isActive());
    m.put("sortOrder", i.getSortOrder());
    m.put("attributes", i.getAttributes() == null ? Map.of() : i.getAttributes());
    return m;
  }

  private static String normalizeLetter(String letter) {
    if (letter == null || letter.isBlank()) {
      return null;
    }
    String v = letter.trim().toUpperCase(Locale.ROOT);
    if (v.length() != 1 || v.charAt(0) < 'A' || v.charAt(0) > 'F') {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "letter must be A–F");
    }
    return v;
  }

  private static String requireCode(Object raw) {
    String code = str(raw);
    if (code == null || code.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "code is required");
    }
    return code.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
  }

  private static String requireName(Object raw) {
    String name = str(raw);
    if (name == null || name.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name is required");
    }
    return name.trim();
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static boolean bool(Object o) {
    if (o instanceof Boolean b) {
      return b;
    }
    return o != null && Boolean.parseBoolean(String.valueOf(o));
  }

  private static int intOr(Object o, int fallback) {
    if (o instanceof Number n) {
      return n.intValue();
    }
    if (o == null || String.valueOf(o).isBlank()) {
      return fallback;
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      return fallback;
    }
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

  private static BigDecimal decimalOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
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

  @SuppressWarnings("unchecked")
  private static Map<String, Object> castMap(Map<?, ?> raw) {
    Map<String, Object> out = new LinkedHashMap<>();
    raw.forEach((k, v) -> out.put(String.valueOf(k), v));
    return out;
  }
}
