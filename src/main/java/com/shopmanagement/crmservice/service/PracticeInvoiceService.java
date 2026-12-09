package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmWorkspaceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeCreditNoteEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeDebitNoteEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceLineEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeInvoiceSequenceEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticePaymentEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmWorkspaceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeCreditNoteRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDebitNoteRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeInvoiceLineRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeInvoiceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeInvoiceSequenceRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticePaymentRepository;
import com.shopmanagement.crmservice.practice.PracticeFinanceStatuses;
import com.shopmanagement.crmservice.practice.PracticeTaxMath;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeInvoiceService {

  private final PracticeInvoiceRepository invoiceRepository;
  private final PracticeInvoiceLineRepository lineRepository;
  private final PracticeInvoiceSequenceRepository sequenceRepository;
  private final PracticePaymentRepository paymentRepository;
  private final PracticeCreditNoteRepository creditNoteRepository;
  private final PracticeDebitNoteRepository debitNoteRepository;
  private final CrmAccountRepository accountRepository;
  private final CrmWorkspaceRepository workspaceRepository;
  private final PracticeTaxRateService taxRateService;
  private final PracticeFinanceAuditService financeAuditService;
  private final PracticeInvoicePdfService pdfService;
  private final TimelineService timelineService;

  public PracticeInvoiceService(
      PracticeInvoiceRepository invoiceRepository,
      PracticeInvoiceLineRepository lineRepository,
      PracticeInvoiceSequenceRepository sequenceRepository,
      PracticePaymentRepository paymentRepository,
      PracticeCreditNoteRepository creditNoteRepository,
      PracticeDebitNoteRepository debitNoteRepository,
      CrmAccountRepository accountRepository,
      CrmWorkspaceRepository workspaceRepository,
      PracticeTaxRateService taxRateService,
      PracticeFinanceAuditService financeAuditService,
      PracticeInvoicePdfService pdfService,
      TimelineService timelineService) {
    this.invoiceRepository = invoiceRepository;
    this.lineRepository = lineRepository;
    this.sequenceRepository = sequenceRepository;
    this.paymentRepository = paymentRepository;
    this.creditNoteRepository = creditNoteRepository;
    this.debitNoteRepository = debitNoteRepository;
    this.accountRepository = accountRepository;
    this.workspaceRepository = workspaceRepository;
    this.taxRateService = taxRateService;
    this.financeAuditService = financeAuditService;
    this.pdfService = pdfService;
    this.timelineService = timelineService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId, String status) {
    String tenantId = TenantIds.require();
    List<PracticeInvoiceEntity> rows;
    if (accountId != null) {
      rows =
          invoiceRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(
              tenantId, accountId);
    } else if (status != null && !status.isBlank()) {
      rows =
          invoiceRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(
              tenantId, PracticeFinanceStatuses.normalizeInvoice(status));
    } else {
      rows = invoiceRepository.findByTenantIdAndDeletedAtIsNullOrderByInvoiceDateDescIdDesc(tenantId);
    }
    return rows.stream().map(this::toSummary).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    PracticeInvoiceEntity inv = requireInvoice(id);
    Map<String, Object> out = toSummary(inv);
    out.put("lines", listLines(inv.getId()));
    out.put("payments", listPayments(inv.getId()));
    out.put("creditNotes", listCreditNotes(inv.getId()));
    out.put("audit", financeAuditService.list("INVOICE", inv.getId()));
    return out;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = requireLong(body.get("accountId"), "accountId");
    CrmAccountEntity account = requireAccount(accountId);
    LocalDate invoiceDate = parseDateOr(body.get("invoiceDate"), LocalDate.now());
    String fy = fiscalYear(invoiceDate, firmFiscalStartMonth());

    PracticeInvoiceEntity inv = new PracticeInvoiceEntity();
    inv.setTenantId(tenantId);
    inv.setAccountId(accountId);
    inv.setFiscalYear(fy);
    inv.setInvoiceNumber(allocateNumber(tenantId, fy));
    inv.setStatus("DRAFT");
    inv.setInvoiceDate(invoiceDate);
    inv.setDueDate(parseDateOr(body.get("dueDate"), invoiceDate.plusDays(30)));
    applyParty(inv, account, body);
    inv.setNotes(str(body.get("notes")));
    inv.setCurrency(firstNonBlank(str(body.get("currency")), "INR"));
    PracticeInvoiceEntity saved = invoiceRepository.save(inv);

    List<Map<String, Object>> lineBodies = asListOfMaps(body.get("lines"));
    if (lineBodies.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one invoice line required");
    }
    recomputeFromLines(saved, lineBodies, true);
    saved = invoiceRepository.save(saved);

    financeAuditService.record(
        "INVOICE",
        saved.getId(),
        "CREATED",
        "Draft invoice " + saved.getInvoiceNumber(),
        Map.of("totalAmount", saved.getTotalAmount(), "taxEngine", "CRM_PRACTICE_TAX_RATE"));
    timelineService.recordEvent(
        "ACCOUNT",
        accountId,
        "PRACTICE_INVOICE_CREATED",
        "Invoice " + saved.getInvoiceNumber(),
        Map.of("invoiceId", saved.getId(), "status", saved.getStatus()));
    return get(saved.getId());
  }

  @Transactional
  public Map<String, Object> updateDraft(Long id, Map<String, Object> body) {
    PracticeInvoiceEntity inv = requireInvoice(id);
    if (!"DRAFT".equals(inv.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT invoices can be edited");
    }
    if (body.containsKey("invoiceDate")) {
      inv.setInvoiceDate(parseDateOr(body.get("invoiceDate"), inv.getInvoiceDate()));
    }
    if (body.containsKey("dueDate")) {
      inv.setDueDate(parseDate(body.get("dueDate")));
    }
    if (body.containsKey("notes")) {
      inv.setNotes(str(body.get("notes")));
    }
    CrmAccountEntity account = requireAccount(inv.getAccountId());
    applyParty(inv, account, body);
    if (body.containsKey("lines")) {
      softDeleteLines(inv.getId());
      recomputeFromLines(inv, asListOfMaps(body.get("lines")), true);
    }
    inv.touch();
    invoiceRepository.save(inv);
    financeAuditService.record("INVOICE", id, "UPDATED", "Draft updated", Map.of());
    return get(id);
  }

  @Transactional
  public Map<String, Object> issue(Long id) {
    PracticeInvoiceEntity inv = requireInvoice(id);
    if (!"DRAFT".equals(inv.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Only DRAFT can be issued");
    }
    if (inv.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot issue zero-total invoice");
    }
    inv.setStatus("ISSUED");
    inv.setIssuedAt(Instant.now());
    inv.setOutstandingAmount(
        PracticeTaxMath.outstanding(inv.getTotalAmount(), inv.getPaidAmount(), inv.getCreditNoteAmount()));
    inv.touch();
    invoiceRepository.save(inv);
    financeAuditService.record(
        "INVOICE",
        id,
        "ISSUED",
        "Issued " + inv.getInvoiceNumber(),
        Map.of("totalAmount", inv.getTotalAmount(), "invoiceNumber", inv.getInvoiceNumber()));
    timelineService.recordEvent(
        "ACCOUNT",
        inv.getAccountId(),
        "PRACTICE_INVOICE_ISSUED",
        "Issued " + inv.getInvoiceNumber(),
        Map.of("invoiceId", id));
    return get(id);
  }

  @Transactional
  public Map<String, Object> cancel(Long id, Map<String, Object> body) {
    PracticeInvoiceEntity inv = requireInvoice(id);
    if ("CANCELLED".equals(inv.getStatus())) {
      return get(id);
    }
    if ("PAID".equals(inv.getStatus())
        && inv.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Paid invoices cannot be cancelled — use credit note");
    }
    String reason = firstNonBlank(str(body.get("reason")), "Cancelled");
    inv.setStatus("CANCELLED");
    inv.setCancelledAt(Instant.now());
    inv.setCancelReason(reason);
    inv.setCancelledBy(TenantIds.currentUserOrNull());
    inv.setOutstandingAmount(BigDecimal.ZERO);
    inv.touch();
    invoiceRepository.save(inv);
    financeAuditService.record(
        "INVOICE",
        id,
        "CANCELLED",
        "Cancelled " + inv.getInvoiceNumber(),
        Map.of("reason", reason, "invoiceNumber", inv.getInvoiceNumber()));
    timelineService.recordEvent(
        "ACCOUNT",
        inv.getAccountId(),
        "PRACTICE_INVOICE_CANCELLED",
        "Cancelled " + inv.getInvoiceNumber(),
        Map.of("invoiceId", id, "reason", reason));
    return get(id);
  }

  @Transactional
  public Map<String, Object> recordPayment(Long invoiceId, Map<String, Object> body) {
    PracticeInvoiceEntity inv = requireInvoice(invoiceId);
    if (!PracticeFinanceStatuses.isOpenReceivable(inv.getStatus())
        && !"PAID".equals(inv.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Payments only on ISSUED/PARTIAL invoices");
    }
    BigDecimal amount = PracticeTaxMath.money(requireDecimal(body.get("amount"), "amount"));
    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount must be positive");
    }
    BigDecimal outstanding =
        PracticeTaxMath.outstanding(inv.getTotalAmount(), inv.getPaidAmount(), inv.getCreditNoteAmount());
    if (amount.compareTo(outstanding) > 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Payment exceeds outstanding " + outstanding);
    }
    String tenantId = TenantIds.require();
    PracticePaymentEntity pay = new PracticePaymentEntity();
    pay.setTenantId(tenantId);
    pay.setInvoiceId(invoiceId);
    pay.setAccountId(inv.getAccountId());
    pay.setReceiptNumber(allocateReceipt(tenantId, inv.getFiscalYear()));
    pay.setAmount(amount);
    pay.setPaymentDate(parseDateOr(body.get("paymentDate"), LocalDate.now()));
    try {
      pay.setMethod(PracticeFinanceStatuses.normalizePaymentMethod(str(body.get("method"))));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
    pay.setReference(str(body.get("reference")));
    pay.setNotes(str(body.get("notes")));
    paymentRepository.save(pay);

    inv.setPaidAmount(PracticeTaxMath.money(inv.getPaidAmount().add(amount)));
    refreshPaymentStatus(inv);
    inv.touch();
    invoiceRepository.save(inv);

    financeAuditService.record(
        "INVOICE",
        invoiceId,
        "PAYMENT",
        "Receipt " + pay.getReceiptNumber() + " ₹" + amount,
        Map.of(
            "paymentId",
            pay.getId(),
            "receiptNumber",
            pay.getReceiptNumber(),
            "amount",
            amount,
            "outstanding",
            inv.getOutstandingAmount()));
    timelineService.recordEvent(
        "ACCOUNT",
        inv.getAccountId(),
        "PRACTICE_PAYMENT_RECORDED",
        "Receipt " + pay.getReceiptNumber(),
        Map.of("invoiceId", invoiceId, "amount", amount));
    return get(invoiceId);
  }

  @Transactional
  public Map<String, Object> createCreditNote(Long invoiceId, Map<String, Object> body) {
    PracticeInvoiceEntity inv = requireInvoice(invoiceId);
    if ("DRAFT".equals(inv.getStatus()) || "CANCELLED".equals(inv.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Credit notes require an issued invoice");
    }
    BigDecimal amount = PracticeTaxMath.money(requireDecimal(body.get("amount"), "amount"));
    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount must be positive");
    }
    BigDecimal max =
        PracticeTaxMath.outstanding(inv.getTotalAmount(), inv.getPaidAmount(), inv.getCreditNoteAmount());
    // credit may also reduce paid side — allow up to remaining invoice total - credits
    BigDecimal remainingBill =
        PracticeTaxMath.money(inv.getTotalAmount().subtract(inv.getCreditNoteAmount()));
    if (amount.compareTo(remainingBill) > 0) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Credit exceeds invoice remainder " + remainingBill);
    }
    String tenantId = TenantIds.require();
    PracticeCreditNoteEntity cn = new PracticeCreditNoteEntity();
    cn.setTenantId(tenantId);
    cn.setInvoiceId(invoiceId);
    cn.setAccountId(inv.getAccountId());
    cn.setCreditNoteNumber(allocateCreditNote(tenantId, inv.getFiscalYear()));
    cn.setStatus("ISSUED");
    cn.setNoteDate(parseDateOr(body.get("noteDate"), LocalDate.now()));
    cn.setAmount(amount);
    cn.setReason(str(body.get("reason")));
    creditNoteRepository.save(cn);

    inv.setCreditNoteAmount(PracticeTaxMath.money(inv.getCreditNoteAmount().add(amount)));
    refreshPaymentStatus(inv);
    inv.touch();
    invoiceRepository.save(inv);

    financeAuditService.record(
        "INVOICE",
        invoiceId,
        "CREDIT_NOTE",
        cn.getCreditNoteNumber() + " ₹" + amount,
        Map.of("creditNoteId", cn.getId(), "amount", amount, "maxWas", max));
    return get(invoiceId);
  }

  @Transactional
  public Map<String, Object> createDebitNote(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = requireLong(body.get("accountId"), "accountId");
    requireAccount(accountId);
    BigDecimal amount = PracticeTaxMath.money(requireDecimal(body.get("amount"), "amount"));
    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "amount must be positive");
    }
    Long invoiceId = longOrNull(body.get("invoiceId"));
    String fy = fiscalYear(LocalDate.now(), firmFiscalStartMonth());
    if (invoiceId != null) {
      PracticeInvoiceEntity inv = requireInvoice(invoiceId);
      fy = inv.getFiscalYear();
    }
    PracticeDebitNoteEntity dn = new PracticeDebitNoteEntity();
    dn.setTenantId(tenantId);
    dn.setAccountId(accountId);
    dn.setInvoiceId(invoiceId);
    dn.setDebitNoteNumber(allocateDebitNote(tenantId, fy));
    dn.setStatus("ISSUED");
    dn.setNoteDate(parseDateOr(body.get("noteDate"), LocalDate.now()));
    dn.setAmount(amount);
    dn.setReason(str(body.get("reason")));
    debitNoteRepository.save(dn);
    financeAuditService.record(
        "DEBIT_NOTE",
        dn.getId(),
        "CREATED",
        dn.getDebitNoteNumber() + " ₹" + amount,
        Map.of("accountId", accountId, "invoiceId", invoiceId));
    return toDebitMap(dn);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listDebitNotes(Long accountId) {
    String tenantId = TenantIds.require();
    List<PracticeDebitNoteEntity> rows =
        accountId == null
            ? debitNoteRepository.findByTenantIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(tenantId)
            : debitNoteRepository
                .findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(
                    tenantId, accountId);
    return rows.stream().map(PracticeInvoiceService::toDebitMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> ageing() {
    String tenantId = TenantIds.require();
    LocalDate today = LocalDate.now();
    BigDecimal b0 = BigDecimal.ZERO;
    BigDecimal b30 = BigDecimal.ZERO;
    BigDecimal b60 = BigDecimal.ZERO;
    BigDecimal b90p = BigDecimal.ZERO;
    int c0 = 0, c30 = 0, c60 = 0, c90p = 0;
    List<Map<String, Object>> rows = new ArrayList<>();
    List<PracticeInvoiceEntity> open =
        invoiceRepository.findByTenantIdAndStatusInAndDeletedAtIsNullOrderByDueDateAscIdAsc(
            tenantId, PracticeFinanceStatuses.OPEN_RECEIVABLE);
    for (PracticeInvoiceEntity inv : open) {
      BigDecimal out =
          PracticeTaxMath.outstanding(
              inv.getTotalAmount(), inv.getPaidAmount(), inv.getCreditNoteAmount());
      if (out.compareTo(BigDecimal.ZERO) <= 0) {
        continue;
      }
      LocalDate anchor = inv.getDueDate() != null ? inv.getDueDate() : inv.getInvoiceDate();
      long days = ChronoUnit.DAYS.between(anchor, today);
      String bucket;
      if (days <= 30) {
        bucket = "0-30";
        b0 = b0.add(out);
        c0++;
      } else if (days <= 60) {
        bucket = "31-60";
        b30 = b30.add(out);
        c30++;
      } else if (days <= 90) {
        bucket = "61-90";
        b60 = b60.add(out);
        c60++;
      } else {
        bucket = "90+";
        b90p = b90p.add(out);
        c90p++;
      }
      Map<String, Object> row = toSummary(inv);
      row.put("ageingBucket", bucket);
      row.put("daysPastDue", days);
      rows.add(row);
    }
    Map<String, Object> buckets = new LinkedHashMap<>();
    buckets.put("0-30", Map.of("amount", PracticeTaxMath.money(b0), "count", c0));
    buckets.put("31-60", Map.of("amount", PracticeTaxMath.money(b30), "count", c30));
    buckets.put("61-90", Map.of("amount", PracticeTaxMath.money(b60), "count", c60));
    buckets.put("90+", Map.of("amount", PracticeTaxMath.money(b90p), "count", c90p));
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("asOf", today.toString());
    out.put("totalOutstanding", PracticeTaxMath.money(b0.add(b30).add(b60).add(b90p)));
    out.put("buckets", buckets);
    out.put("invoices", rows);
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> receivablesSummary() {
    String tenantId = TenantIds.require();
    LocalDate today = LocalDate.now();
    LocalDate monthStart = today.withDayOfMonth(1);
    BigDecimal outstanding =
        PracticeTaxMath.money(
            invoiceRepository.sumOutstanding(tenantId, PracticeFinanceStatuses.OPEN_RECEIVABLE));
    BigDecimal collectionsMtd =
        PracticeTaxMath.money(paymentRepository.sumCollected(tenantId, monthStart, today));
    long openCount =
        invoiceRepository.countByTenantIdAndStatusInAndDeletedAtIsNull(
            tenantId, PracticeFinanceStatuses.OPEN_RECEIVABLE);
    Map<String, Object> ageing = ageing();
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("invoicesDue", openCount);
    out.put("outstandingTotal", outstanding);
    out.put("collectionsMtd", collectionsMtd);
    out.put("ageing", ageing.get("buckets"));
    out.put("live", true);
    out.put("phase", 5);
    out.put("taxEngine", "CRM_PRACTICE_TAX_RATE");
    return out;
  }

  @Transactional(readOnly = true)
  public byte[] pdf(Long id) {
    return pdfService.renderPdf(buildPrintModel(id));
  }

  @Transactional(readOnly = true)
  public String printHtml(Long id) {
    return pdfService.renderPrintHtml(buildPrintModel(id));
  }

  private PracticeInvoicePdfService.PrintModel buildPrintModel(Long id) {
    PracticeInvoiceEntity inv = requireInvoice(id);
    List<PracticeInvoiceLineEntity> lines =
        lineRepository.findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByLineNoAsc(
            TenantIds.require(), id);
    Map<String, Object> firm = firmLetterhead();
    Map<String, Object> billTo = billToMap(inv.getAccountId());
    List<Map<String, Object>> payments = listPayments(id);
    return PracticeInvoicePdfService.PrintModel.from(inv, lines, firm, billTo, payments);
  }

  private Map<String, Object> firmLetterhead() {
    Map<String, Object> out = new LinkedHashMap<>();
    workspaceRepository
        .findByTenantIdAndDeletedAtIsNull(TenantIds.require())
        .ifPresent(
            ws -> {
              out.put("name", ws.getName());
              Map<String, Object> settings =
                  ws.getSettingsJson() == null
                      ? Map.of()
                      : new LinkedHashMap<>(ws.getSettingsJson());
              out.putAll(settings);
              if (!out.containsKey("legalName") && settings.get("legalName") == null) {
                out.put("legalName", ws.getName());
              }
            });
    return out;
  }

  private Map<String, Object> billToMap(Long accountId) {
    Map<String, Object> out = new LinkedHashMap<>();
    if (accountId == null) {
      return out;
    }
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), accountId)
        .ifPresent(
            a -> {
              out.put("name", a.getName());
              out.put("tradeName", a.getTradeName());
              out.put("displayName", firstNonBlank(a.getTradeName(), a.getName()));
              out.put("pan", a.getPan());
              out.put("gstin", a.getGstin());
              out.put("phone", a.getPhone());
              out.put("email", a.getEmail());
              out.put("stateCode", a.getStateCode());
              out.put("pincode", a.getPincode());
              if (a.getAttributes() != null) {
                out.put("attributes", a.getAttributes());
                Object addr = a.getAttributes().get("billingAddress");
                if (addr == null) {
                  addr = a.getAttributes().get("address");
                }
                if (addr != null) {
                  out.put("billingAddress", String.valueOf(addr));
                }
                for (String key :
                    List.of("addressLine1", "addressLine2", "city", "state", "address")) {
                  Object v = a.getAttributes().get(key);
                  if (v != null && !String.valueOf(v).isBlank()) {
                    out.put(key, String.valueOf(v).trim());
                  }
                }
              }
            });
    return out;
  }

  private void recomputeFromLines(
      PracticeInvoiceEntity inv, List<Map<String, Object>> lineBodies, boolean persistLines) {
    boolean inter =
        PracticeTaxMath.isInterState(inv.getFirmStateCode(), inv.getClientStateCode());
    inv.setSupplyType(inter ? "INTER" : "INTRA");
    BigDecimal taxable = BigDecimal.ZERO;
    BigDecimal cgst = BigDecimal.ZERO;
    BigDecimal sgst = BigDecimal.ZERO;
    BigDecimal igst = BigDecimal.ZERO;
    BigDecimal total = BigDecimal.ZERO;
    int lineNo = 1;
    for (Map<String, Object> lb : lineBodies) {
      String desc = firstNonBlank(str(lb.get("description")), str(lb.get("serviceName")), "Service");
      String sac = firstNonBlank(str(lb.get("sacCode")), "9982");
      String lineType;
      try {
        lineType = PracticeFinanceStatuses.normalizeLineType(str(lb.get("lineType")));
      } catch (IllegalArgumentException ex) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
      }
      BigDecimal qty = decimal(lb.get("quantity"), BigDecimal.ONE);
      if ("HOURLY".equals(lineType) && lb.get("hours") != null) {
        qty = decimal(lb.get("hours"), qty);
      }
      BigDecimal unit = decimal(lb.get("unitRate"), decimal(lb.get("feeAmount"), BigDecimal.ZERO));
      BigDecimal gstRate =
          lb.get("gstRatePercent") != null
              ? PracticeTaxMath.rate(decimal(lb.get("gstRatePercent"), BigDecimal.ZERO))
              : taxRateService.resolveRatePercent(sac, inv.getInvoiceDate());
      // Ignore client-supplied taxable/total — always recompute
      PracticeTaxMath.LineTax calc = PracticeTaxMath.calcLine(qty, unit, gstRate, inter);
      if (persistLines) {
        PracticeInvoiceLineEntity line = new PracticeInvoiceLineEntity();
        line.setTenantId(inv.getTenantId());
        line.setInvoiceId(inv.getId());
        line.setLineNo(lineNo);
        line.setLineType(lineType);
        line.setDescription(desc);
        line.setSacCode(sac);
        line.setQuantity(qty);
        line.setUnitRate(PracticeTaxMath.money(unit));
        line.setTaxableAmount(calc.taxable());
        line.setGstRatePercent(calc.gstRatePercent());
        line.setCgstAmount(calc.cgst());
        line.setSgstAmount(calc.sgst());
        line.setIgstAmount(calc.igst());
        line.setLineTotal(calc.lineTotal());
        line.setSubscriptionId(longOrNull(lb.get("subscriptionId")));
        line.setAssignmentId(longOrNull(lb.get("assignmentId")));
        line.setHours(lb.get("hours") == null ? null : decimal(lb.get("hours"), null));
        lineRepository.save(line);
      }
      taxable = taxable.add(calc.taxable());
      cgst = cgst.add(calc.cgst());
      sgst = sgst.add(calc.sgst());
      igst = igst.add(calc.igst());
      total = total.add(calc.lineTotal());
      lineNo++;
    }
    inv.setTaxableAmount(PracticeTaxMath.money(taxable));
    inv.setCgstAmount(PracticeTaxMath.money(cgst));
    inv.setSgstAmount(PracticeTaxMath.money(sgst));
    inv.setIgstAmount(PracticeTaxMath.money(igst));
    inv.setTotalAmount(PracticeTaxMath.money(total));
    inv.setOutstandingAmount(
        PracticeTaxMath.outstanding(inv.getTotalAmount(), inv.getPaidAmount(), inv.getCreditNoteAmount()));
  }

  private void softDeleteLines(Long invoiceId) {
    for (PracticeInvoiceLineEntity line :
        lineRepository.findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByLineNoAsc(
            TenantIds.require(), invoiceId)) {
      line.softDelete();
      lineRepository.save(line);
    }
  }

  private void refreshPaymentStatus(PracticeInvoiceEntity inv) {
    BigDecimal outstanding =
        PracticeTaxMath.outstanding(
            inv.getTotalAmount(), inv.getPaidAmount(), inv.getCreditNoteAmount());
    inv.setOutstandingAmount(outstanding);
    if ("CANCELLED".equals(inv.getStatus()) || "DRAFT".equals(inv.getStatus())) {
      return;
    }
    if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
      inv.setStatus("PAID");
    } else if (inv.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
      inv.setStatus("PARTIAL");
    } else {
      inv.setStatus("ISSUED");
    }
  }

  private void applyParty(
      PracticeInvoiceEntity inv, CrmAccountEntity account, Map<String, Object> body) {
    Map<String, Object> settings = firmSettings();
    String firmState =
        firstNonBlank(
            str(body.get("firmStateCode")),
            str(settings.get("firmStateCode")),
            str(settings.get("stateCode")));
    String clientState =
        firstNonBlank(str(body.get("clientStateCode")), account.getStateCode());
    inv.setFirmStateCode(PracticeTaxMath.normalizeState(firmState));
    inv.setClientStateCode(PracticeTaxMath.normalizeState(clientState));
    inv.setPlaceOfSupply(
        firstNonBlank(
            PracticeTaxMath.normalizeState(str(body.get("placeOfSupply"))),
            inv.getClientStateCode(),
            inv.getFirmStateCode()));
    inv.setFirmGstin(
        firstNonBlank(str(body.get("firmGstin")), str(settings.get("firmGstin")), str(settings.get("gstin"))));
    inv.setClientGstin(firstNonBlank(str(body.get("clientGstin")), account.getGstin()));
    inv.setSupplyType(
        PracticeTaxMath.isInterState(inv.getFirmStateCode(), inv.getClientStateCode())
            ? "INTER"
            : "INTRA");
    // Snapshot display party fields so historical prints stay meaningful if the client is renamed.
    Map<String, Object> attrs =
        inv.getAttributes() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(inv.getAttributes());
    attrs.put(
        "clientName",
        firstNonBlank(str(body.get("clientName")), account.getTradeName(), account.getName()));
    if (account.getPan() != null && !account.getPan().isBlank()) {
      attrs.put("clientPan", account.getPan());
    }
    if (account.getPhone() != null && !account.getPhone().isBlank()) {
      attrs.put("clientPhone", account.getPhone());
    }
    if (account.getEmail() != null && !account.getEmail().isBlank()) {
      attrs.put("clientEmail", account.getEmail());
    }
    String firmName =
        firstNonBlank(
            str(body.get("firmName")),
            str(settings.get("legalName")),
            str(settings.get("firmName")),
            workspaceRepository
                .findByTenantIdAndDeletedAtIsNull(TenantIds.require())
                .map(CrmWorkspaceEntity::getName)
                .orElse(null));
    if (firmName != null) {
      attrs.put("firmName", firmName);
    }
    String firmPan = firstNonBlank(str(settings.get("firmPan")), str(settings.get("pan")));
    if (firmPan != null) {
      attrs.put("firmPan", firmPan);
    }
    inv.setAttributes(attrs);
  }

  private synchronized String allocateNumber(String tenantId, String fy) {
    PracticeInvoiceSequenceEntity seq =
        sequenceRepository
            .findForUpdate(tenantId, fy)
            .orElseGet(
                () -> {
                  PracticeInvoiceSequenceEntity s = new PracticeInvoiceSequenceEntity();
                  s.setTenantId(tenantId);
                  s.setFiscalYear(fy);
                  s.setNextNumber(1);
                  return sequenceRepository.save(s);
                });
    int n = seq.getNextNumber();
    seq.setNextNumber(n + 1);
    seq.touch();
    sequenceRepository.save(seq);
    return "INV/" + fy + "/" + String.format(Locale.ROOT, "%04d", n);
  }

  private String allocateReceipt(String tenantId, String fy) {
    long count = paymentRepository.countByTenantIdAndDeletedAtIsNull(tenantId) + 1;
    return "RCPT/" + fy + "/" + String.format(Locale.ROOT, "%04d", count);
  }

  private String allocateCreditNote(String tenantId, String fy) {
    long count =
        creditNoteRepository.findByTenantIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(tenantId)
                .size()
            + 1;
    return "CN/" + fy + "/" + String.format(Locale.ROOT, "%04d", count);
  }

  private String allocateDebitNote(String tenantId, String fy) {
    long count =
        debitNoteRepository.findByTenantIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(tenantId)
                .size()
            + 1;
    return "DN/" + fy + "/" + String.format(Locale.ROOT, "%04d", count);
  }

  private List<Map<String, Object>> listLines(Long invoiceId) {
    return lineRepository
        .findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByLineNoAsc(
            TenantIds.require(), invoiceId)
        .stream()
        .map(PracticeInvoiceService::toLineMap)
        .toList();
  }

  private List<Map<String, Object>> listPayments(Long invoiceId) {
    return paymentRepository
        .findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByPaymentDateDescIdDesc(
            TenantIds.require(), invoiceId)
        .stream()
        .map(PracticeInvoiceService::toPaymentMap)
        .toList();
  }

  private List<Map<String, Object>> listCreditNotes(Long invoiceId) {
    return creditNoteRepository
        .findByTenantIdAndInvoiceIdAndDeletedAtIsNullOrderByNoteDateDescIdDesc(
            TenantIds.require(), invoiceId)
        .stream()
        .map(PracticeInvoiceService::toCreditMap)
        .toList();
  }

  private Map<String, Object> toSummary(PracticeInvoiceEntity inv) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", inv.getId());
    m.put("accountId", inv.getAccountId());
    m.put("invoiceNumber", inv.getInvoiceNumber());
    m.put("fiscalYear", inv.getFiscalYear());
    m.put("status", inv.getStatus());
    m.put("invoiceDate", inv.getInvoiceDate() == null ? null : inv.getInvoiceDate().toString());
    m.put("dueDate", inv.getDueDate() == null ? null : inv.getDueDate().toString());
    m.put("placeOfSupply", inv.getPlaceOfSupply());
    m.put("firmStateCode", inv.getFirmStateCode());
    m.put("clientStateCode", inv.getClientStateCode());
    m.put("firmGstin", inv.getFirmGstin());
    m.put("clientGstin", inv.getClientGstin());
    m.put("supplyType", inv.getSupplyType());
    m.put("currency", inv.getCurrency());
    m.put("taxableAmount", inv.getTaxableAmount());
    m.put("cgstAmount", inv.getCgstAmount());
    m.put("sgstAmount", inv.getSgstAmount());
    m.put("igstAmount", inv.getIgstAmount());
    m.put("totalAmount", inv.getTotalAmount());
    m.put("paidAmount", inv.getPaidAmount());
    m.put("creditNoteAmount", inv.getCreditNoteAmount());
    m.put("outstandingAmount", inv.getOutstandingAmount());
    m.put("notes", inv.getNotes());
    m.put("issuedAt", inv.getIssuedAt() == null ? null : inv.getIssuedAt().toString());
    m.put("cancelledAt", inv.getCancelledAt() == null ? null : inv.getCancelledAt().toString());
    m.put("cancelReason", inv.getCancelReason());
    m.put("taxEngine", "CRM_PRACTICE_TAX_RATE");
    return m;
  }

  private static Map<String, Object> toLineMap(PracticeInvoiceLineEntity l) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", l.getId());
    m.put("lineNo", l.getLineNo());
    m.put("lineType", l.getLineType());
    m.put("description", l.getDescription());
    m.put("sacCode", l.getSacCode());
    m.put("quantity", l.getQuantity());
    m.put("unitRate", l.getUnitRate());
    m.put("taxableAmount", l.getTaxableAmount());
    m.put("gstRatePercent", l.getGstRatePercent());
    m.put("cgstAmount", l.getCgstAmount());
    m.put("sgstAmount", l.getSgstAmount());
    m.put("igstAmount", l.getIgstAmount());
    m.put("lineTotal", l.getLineTotal());
    m.put("subscriptionId", l.getSubscriptionId());
    m.put("assignmentId", l.getAssignmentId());
    m.put("hours", l.getHours());
    return m;
  }

  private static Map<String, Object> toPaymentMap(PracticePaymentEntity p) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.getId());
    m.put("invoiceId", p.getInvoiceId());
    m.put("accountId", p.getAccountId());
    m.put("receiptNumber", p.getReceiptNumber());
    m.put("amount", p.getAmount());
    m.put("paymentDate", p.getPaymentDate() == null ? null : p.getPaymentDate().toString());
    m.put("method", p.getMethod());
    m.put("reference", p.getReference());
    m.put("notes", p.getNotes());
    return m;
  }

  private static Map<String, Object> toCreditMap(PracticeCreditNoteEntity c) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", c.getId());
    m.put("invoiceId", c.getInvoiceId());
    m.put("accountId", c.getAccountId());
    m.put("creditNoteNumber", c.getCreditNoteNumber());
    m.put("status", c.getStatus());
    m.put("noteDate", c.getNoteDate() == null ? null : c.getNoteDate().toString());
    m.put("amount", c.getAmount());
    m.put("reason", c.getReason());
    return m;
  }

  private static Map<String, Object> toDebitMap(PracticeDebitNoteEntity d) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", d.getId());
    m.put("invoiceId", d.getInvoiceId());
    m.put("accountId", d.getAccountId());
    m.put("debitNoteNumber", d.getDebitNoteNumber());
    m.put("status", d.getStatus());
    m.put("noteDate", d.getNoteDate() == null ? null : d.getNoteDate().toString());
    m.put("amount", d.getAmount());
    m.put("reason", d.getReason());
    return m;
  }

  private PracticeInvoiceEntity requireInvoice(Long id) {
    return invoiceRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found"));
  }

  private CrmAccountEntity requireAccount(Long accountId) {
    return accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
  }

  private int firmFiscalStartMonth() {
    Object v = firmSettings().getOrDefault("fiscalYearStartMonth", 4);
    try {
      return Integer.parseInt(String.valueOf(v));
    } catch (NumberFormatException ex) {
      return 4;
    }
  }

  private Map<String, Object> firmSettings() {
    return workspaceRepository
        .findByTenantIdAndDeletedAtIsNull(TenantIds.require())
        .map(CrmWorkspaceEntity::getSettingsJson)
        .filter(Objects::nonNull)
        .orElseGet(LinkedHashMap::new);
  }

  public static String fiscalYear(LocalDate date, int startMonth) {
    int m = Math.max(1, Math.min(12, startMonth));
    int year = date.getYear();
    if (date.getMonthValue() < m) {
      year = year - 1;
    }
    int end = (year + 1) % 100;
    return year + "-" + String.format(Locale.ROOT, "%02d", end);
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> asListOfMaps(Object raw) {
    if (!(raw instanceof List<?> list)) {
      return List.of();
    }
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object o : list) {
      if (o instanceof Map<?, ?> map) {
        out.add((Map<String, Object>) map);
      }
    }
    return out;
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o).trim();
  }

  private static String firstNonBlank(String... vals) {
    if (vals == null) {
      return null;
    }
    for (String v : vals) {
      if (v != null && !v.isBlank()) {
        return v;
      }
    }
    return null;
  }

  private static Long requireLong(Object o, String field) {
    Long v = longOrNull(o);
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
    }
    return v;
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

  private static BigDecimal requireDecimal(Object o, String field) {
    if (o == null || String.valueOf(o).isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
    }
    try {
      return new BigDecimal(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " invalid");
    }
  }

  private static BigDecimal decimal(Object o, BigDecimal def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    try {
      return new BigDecimal(String.valueOf(o).trim());
    } catch (NumberFormatException ex) {
      return def;
    }
  }

  private static LocalDate parseDate(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    String s = String.valueOf(o).trim();
    return LocalDate.parse(s.substring(0, Math.min(10, s.length())));
  }

  private static LocalDate parseDateOr(Object o, LocalDate def) {
    LocalDate d = parseDate(o);
    return d == null ? def : d;
  }
}
