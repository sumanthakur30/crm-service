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

import com.shopmanagement.crmservice.persistence.entity.PracticeTaxRateEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeTaxRateRepository;
import com.shopmanagement.crmservice.practice.PracticeTaxMath;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Effective-dated SAC GST rates stored in CRM.
 *
 * <p>Documented choice: practice invoices use these rates (not live gst-service calculate). Gateway
 * still exposes {@code /api/v1/gst/tax/calculate} for retail; CRM has no existing gst client and
 * practice billing must work with firm state + SAC alone.
 */
@Service
public class PracticeTaxRateService {

  private static final BigDecimal DEFAULT_SAC_RATE = new BigDecimal("18.000");

  private final PracticeTaxRateRepository taxRateRepository;
  private final PracticeFinanceAuditService financeAuditService;

  public PracticeTaxRateService(
      PracticeTaxRateRepository taxRateRepository,
      PracticeFinanceAuditService financeAuditService) {
    this.taxRateRepository = taxRateRepository;
    this.financeAuditService = financeAuditService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list() {
    return taxRateRepository
        .findByTenantIdAndDeletedAtIsNullOrderBySacCodeAscEffectiveFromDesc(TenantIds.require())
        .stream()
        .map(PracticeTaxRateService::toMap)
        .toList();
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    PracticeTaxRateEntity e = new PracticeTaxRateEntity();
    e.setTenantId(tenantId);
    apply(e, body, true);
    PracticeTaxRateEntity saved = taxRateRepository.save(e);
    financeAuditService.record(
        "TAX_RATE",
        saved.getId(),
        "CREATED",
        "Tax rate " + saved.getSacCode() + " @ " + saved.getRatePercent() + "%",
        Map.of("sacCode", saved.getSacCode(), "ratePercent", saved.getRatePercent()));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeTaxRateEntity e = require(id);
    apply(e, body, false);
    e.touch();
    PracticeTaxRateEntity saved = taxRateRepository.save(e);
    financeAuditService.record(
        "TAX_RATE", saved.getId(), "UPDATED", "Tax rate updated", Map.of("id", id));
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeTaxRateEntity e = require(id);
    e.softDelete();
    taxRateRepository.save(e);
    financeAuditService.record("TAX_RATE", id, "DELETED", "Tax rate soft-deleted", Map.of());
    return Map.of("id", id, "deleted", true);
  }

  @Transactional
  public List<Map<String, Object>> seedDefaults() {
    String tenantId = TenantIds.require();
    LocalDate from = LocalDate.of(2017, 7, 1);
    seedIfMissing(tenantId, "9982", "Legal and accounting services", DEFAULT_SAC_RATE, from);
    seedIfMissing(tenantId, "99821", "Accounting and bookkeeping", DEFAULT_SAC_RATE, from);
    seedIfMissing(tenantId, "99822", "Auditing services", DEFAULT_SAC_RATE, from);
    seedIfMissing(tenantId, "99823", "Tax consultancy / compliance", DEFAULT_SAC_RATE, from);
    seedIfMissing(tenantId, "99824", "Company secretary / ROC services", DEFAULT_SAC_RATE, from);
    return list();
  }

  /** Resolve GST % for SAC on a date; falls back to 18% professional services. */
  @Transactional(readOnly = true)
  public BigDecimal resolveRatePercent(String sacCode, LocalDate onDate) {
    String sac = sacCode == null || sacCode.isBlank() ? "9982" : sacCode.trim();
    LocalDate d = onDate == null ? LocalDate.now() : onDate;
    List<PracticeTaxRateEntity> hits =
        taxRateRepository.findEffectiveRates(TenantIds.require(), sac, d);
    if (!hits.isEmpty()) {
      return PracticeTaxMath.rate(hits.get(0).getRatePercent());
    }
    // prefix match e.g. 998231 → 99823 → 9982
    for (int len = Math.min(sac.length(), 6); len >= 4; len--) {
      String prefix = sac.substring(0, len);
      hits = taxRateRepository.findEffectiveRates(TenantIds.require(), prefix, d);
      if (!hits.isEmpty()) {
        return PracticeTaxMath.rate(hits.get(0).getRatePercent());
      }
    }
    return PracticeTaxMath.rate(DEFAULT_SAC_RATE);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> previewTax(Map<String, Object> body) {
    BigDecimal qty = decimal(body.get("quantity"), BigDecimal.ONE);
    BigDecimal unit = decimal(body.get("unitRate"), BigDecimal.ZERO);
    LocalDate on = parseDate(body.get("onDate"));
    String sac = str(body.get("sacCode"));
    BigDecimal rate =
        body.get("gstRatePercent") != null
            ? PracticeTaxMath.rate(decimal(body.get("gstRatePercent"), DEFAULT_SAC_RATE))
            : resolveRatePercent(sac, on);
    boolean inter =
        PracticeTaxMath.isInterState(str(body.get("firmStateCode")), str(body.get("clientStateCode")));
    PracticeTaxMath.LineTax line = PracticeTaxMath.calcLine(qty, unit, rate, inter);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("taxEngine", "CRM_PRACTICE_TAX_RATE");
    out.put("gstServiceRouted", false);
    out.put("note", "Practice invoices use CRM effective-dated rates; gst-service remains for retail via gateway");
    out.put("sacCode", sac);
    out.put("gstRatePercent", line.gstRatePercent());
    out.put("interState", inter);
    out.put("supplyType", line.supplyType());
    out.put("taxableAmount", line.taxable());
    out.put("cgstAmount", line.cgst());
    out.put("sgstAmount", line.sgst());
    out.put("igstAmount", line.igst());
    out.put("lineTotal", line.lineTotal());
    return out;
  }

  private void seedIfMissing(
      String tenantId, String sac, String desc, BigDecimal rate, LocalDate from) {
    if (!taxRateRepository.findEffectiveRates(tenantId, sac, LocalDate.now()).isEmpty()) {
      return;
    }
    PracticeTaxRateEntity e = new PracticeTaxRateEntity();
    e.setTenantId(tenantId);
    e.setSacCode(sac);
    e.setDescription(desc);
    e.setRatePercent(PracticeTaxMath.rate(rate));
    e.setEffectiveFrom(from);
    e.setActive(true);
    taxRateRepository.save(e);
  }

  private void apply(PracticeTaxRateEntity e, Map<String, Object> body, boolean creating) {
    if (creating || body.containsKey("sacCode")) {
      String sac = str(body.get("sacCode"));
      if (sac == null || sac.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sacCode required");
      }
      e.setSacCode(sac.trim().toUpperCase(Locale.ROOT));
    }
    if (body.containsKey("description")) {
      e.setDescription(str(body.get("description")));
    }
    if (creating || body.containsKey("ratePercent")) {
      e.setRatePercent(PracticeTaxMath.rate(decimal(body.get("ratePercent"), DEFAULT_SAC_RATE)));
    }
    if (creating || body.containsKey("effectiveFrom")) {
      LocalDate from = parseDate(body.get("effectiveFrom"));
      if (from == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "effectiveFrom required");
      }
      e.setEffectiveFrom(from);
    }
    if (body.containsKey("effectiveTo")) {
      e.setEffectiveTo(parseDate(body.get("effectiveTo")));
    }
    if (body.containsKey("active")) {
      e.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
    }
  }

  private PracticeTaxRateEntity require(Long id) {
    return taxRateRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tax rate not found"));
  }

  static Map<String, Object> toMap(PracticeTaxRateEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("sacCode", e.getSacCode());
    m.put("description", e.getDescription());
    m.put("ratePercent", e.getRatePercent());
    m.put("effectiveFrom", e.getEffectiveFrom() == null ? null : e.getEffectiveFrom().toString());
    m.put("effectiveTo", e.getEffectiveTo() == null ? null : e.getEffectiveTo().toString());
    m.put("active", e.isActive());
    return m;
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static BigDecimal decimal(Object o, BigDecimal def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    try {
      return new BigDecimal(String.valueOf(o));
    } catch (NumberFormatException ex) {
      return def;
    }
  }

  private static LocalDate parseDate(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return LocalDate.parse(String.valueOf(o).trim().substring(0, Math.min(10, String.valueOf(o).trim().length())));
  }
}
