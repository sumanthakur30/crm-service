package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeProposalEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeProposalRepository;
import com.shopmanagement.crmservice.practice.PracticeFeeFrequencies;
import com.shopmanagement.crmservice.support.TenantIds;

/** Practice proposals + engagement letters (Phase 2). Accept creates client subscriptions. */
@Service
public class PracticeProposalService {

  private static final Set<String> STATUSES =
      Set.of("DRAFT", "SENT", "ACCEPTED", "REJECTED", "SUPERSEDED");

  private final PracticeProposalRepository proposalRepository;
  private final CrmAccountRepository accountRepository;
  private final CrmLeadRepository leadRepository;
  private final PracticeSubscriptionService subscriptionService;
  private final AccountContactService accountContactService;
  private final TimelineService timelineService;
  private final PracticeProposalPdfService pdfService;

  public PracticeProposalService(
      PracticeProposalRepository proposalRepository,
      CrmAccountRepository accountRepository,
      CrmLeadRepository leadRepository,
      PracticeSubscriptionService subscriptionService,
      AccountContactService accountContactService,
      TimelineService timelineService,
      PracticeProposalPdfService pdfService) {
    this.proposalRepository = proposalRepository;
    this.accountRepository = accountRepository;
    this.leadRepository = leadRepository;
    this.subscriptionService = subscriptionService;
    this.accountContactService = accountContactService;
    this.timelineService = timelineService;
    this.pdfService = pdfService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId, Long leadId, String status) {
    String tenantId = TenantIds.require();
    String normalized = blankToNull(status) == null ? null : normalizeStatus(status);
    List<PracticeProposalEntity> rows;
    if (accountId != null) {
      rows =
          proposalRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId);
    } else if (leadId != null) {
      rows =
          proposalRepository.findByTenantIdAndLeadIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, leadId);
    } else if (normalized != null) {
      rows =
          proposalRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, normalized);
    } else {
      rows = proposalRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    }
    if (normalized != null && (accountId != null || leadId != null)) {
      rows = rows.stream().filter(r -> normalized.equals(r.getStatus())).toList();
    }
    return rows.stream().map(this::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    PracticeProposalEntity p = new PracticeProposalEntity();
    p.setTenantId(tenantId);
    p.setProposalNumber(nextProposalNumber(tenantId));
    p.setVersionNo(1);
    p.setStatus("DRAFT");
    applyLinks(p, body, true);
    applyContent(p, body, true);
    PracticeProposalEntity saved = proposalRepository.save(p);
    recordTimeline(saved, "PRACTICE_PROPOSAL_CREATED", "Proposal " + saved.getProposalNumber());
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeProposalEntity p = require(id);
    if (!"DRAFT".equals(p.getStatus()) && !"SENT".equals(p.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only DRAFT or SENT proposals can be edited");
    }
    applyLinks(p, body, false);
    applyContent(p, body, false);
    p.touch();
    return toMap(proposalRepository.save(p));
  }

  @Transactional
  public Map<String, Object> revise(Long id) {
    PracticeProposalEntity src = require(id);
    if ("SUPERSEDED".equals(src.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Already superseded");
    }
    String tenantId = TenantIds.require();
    int nextVersion = proposalRepository.maxVersionNo(tenantId, src.getProposalNumber()) + 1;
    PracticeProposalEntity copy = new PracticeProposalEntity();
    copy.setTenantId(tenantId);
    copy.setAccountId(src.getAccountId());
    copy.setLeadId(src.getLeadId());
    copy.setOpportunityId(src.getOpportunityId());
    copy.setProposalNumber(src.getProposalNumber());
    copy.setTitle(src.getTitle());
    copy.setStatus("DRAFT");
    copy.setVersionNo(nextVersion);
    copy.setSupersedesId(src.getId());
    copy.setFeeTotal(src.getFeeTotal());
    copy.setCurrency(src.getCurrency());
    copy.setValidUntil(src.getValidUntil());
    copy.setEngagementLetter(src.getEngagementLetter());
    copy.setTerms(src.getTerms());
    copy.setLinesJson(
        src.getLinesJson() == null ? new ArrayList<>() : new ArrayList<>(src.getLinesJson()));
    copy.setAttributes(
        src.getAttributes() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(src.getAttributes()));
    PracticeProposalEntity saved = proposalRepository.save(copy);
    if (!"ACCEPTED".equals(src.getStatus()) && !"REJECTED".equals(src.getStatus())) {
      src.setStatus("SUPERSEDED");
      src.touch();
      proposalRepository.save(src);
    }
    recordTimeline(
        saved,
        "PRACTICE_PROPOSAL_REVISED",
        "Revised " + saved.getProposalNumber() + " v" + saved.getVersionNo());
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> markSent(Long id) {
    PracticeProposalEntity p = require(id);
    if (!"DRAFT".equals(p.getStatus()) && !"SENT".equals(p.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot send from status " + p.getStatus());
    }
    p.setStatus("SENT");
    p.setSentAt(Instant.now());
    p.touch();
    PracticeProposalEntity saved = proposalRepository.save(p);
    recordTimeline(saved, "PRACTICE_PROPOSAL_SENT", "Sent " + saved.getProposalNumber());
    return toMap(saved);
  }

  @Transactional
  public Map<String, Object> reject(Long id) {
    PracticeProposalEntity p = require(id);
    if ("ACCEPTED".equals(p.getStatus()) || "SUPERSEDED".equals(p.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot reject " + p.getStatus());
    }
    p.setStatus("REJECTED");
    p.touch();
    return toMap(proposalRepository.save(p));
  }

  /**
   * Accept proposal: ensure client account (ACTIVE), create subscriptions from lines, mark ACCEPTED.
   */
  @Transactional
  public Map<String, Object> accept(Long id, Map<String, Object> body) {
    PracticeProposalEntity p = require(id);
    if ("ACCEPTED".equals(p.getStatus())) {
      Map<String, Object> out = toMap(p);
      out.put("alreadyAccepted", true);
      return out;
    }
    if ("SUPERSEDED".equals(p.getStatus()) || "REJECTED".equals(p.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot accept " + p.getStatus());
    }

    Long accountId = p.getAccountId();
    if (accountId == null && body != null) {
      accountId = longOrNull(body.get("accountId"));
    }
    if (accountId == null && p.getLeadId() != null) {
      accountId = ensureAccountFromLead(p.getLeadId(), body);
      p.setAccountId(accountId);
    }
    if (accountId == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "accountId required (link proposal or pass in body)");
    }
    ensureAccount(accountId);
    activateClient(accountId);

    List<Map<String, Object>> lines =
        p.getLinesJson() == null ? List.of() : new ArrayList<>(p.getLinesJson());
    List<Map<String, Object>> subscriptions =
        subscriptionService.createFromProposalLines(accountId, p.getId(), lines);

    p.setStatus("ACCEPTED");
    p.setAcceptedAt(Instant.now());
    p.touch();
    PracticeProposalEntity saved = proposalRepository.save(p);
    recordTimeline(
        saved,
        "PRACTICE_PROPOSAL_ACCEPTED",
        "Accepted " + saved.getProposalNumber() + " · " + subscriptions.size() + " subscription(s)");

    Map<String, Object> out = toMap(saved);
    out.put("subscriptions", subscriptions);
    out.put("accountId", accountId);
    return out;
  }

  @Transactional(readOnly = true)
  public byte[] renderPdf(Long id) {
    return pdfService.renderPdf(require(id));
  }

  @Transactional(readOnly = true)
  public String renderPrintHtml(Long id) {
    return pdfService.renderPrintHtml(require(id));
  }

  private Long ensureAccountFromLead(Long leadId, Map<String, Object> body) {
    var lead =
        leadRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), leadId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lead not found"));
    if (lead.getAccountId() != null) {
      return lead.getAccountId();
    }
    Map<String, Object> payload = new LinkedHashMap<>();
    String name =
        lead.getCompanyName() != null && !lead.getCompanyName().isBlank()
            ? lead.getCompanyName()
            : lead.getTitle();
    payload.put("name", name);
    payload.put("phone", lead.getPhone());
    payload.put("email", lead.getEmail());
    payload.put("clientStatus", "ACTIVE");
    if (body != null) {
      if (body.get("entityType") != null) {
        payload.put("entityType", body.get("entityType"));
      }
      if (body.get("gstin") != null) {
        payload.put("gstin", body.get("gstin"));
      }
      if (body.get("pan") != null) {
        payload.put("pan", body.get("pan"));
      }
    }
    Map<String, Object> created = accountContactService.upsertAccount(payload);
    Long accountId = ((Number) created.get("id")).longValue();
    lead.setAccountId(accountId);
    lead.setStatus("CONVERTED");
    lead.touch();
    leadRepository.save(lead);
    return accountId;
  }

  private void activateClient(Long accountId) {
    Map<String, Object> patch = new LinkedHashMap<>();
    patch.put("id", accountId);
    patch.put("clientStatus", "ACTIVE");
    accountContactService.upsertAccount(patch);
  }

  private void applyLinks(PracticeProposalEntity p, Map<String, Object> body, boolean creating) {
    if (body.containsKey("accountId") || creating) {
      Long accountId = longOrNull(body.get("accountId"));
      if (accountId != null) {
        ensureAccount(accountId);
      }
      if (body.containsKey("accountId") || accountId != null) {
        p.setAccountId(accountId);
      }
    }
    if (body.containsKey("leadId") || creating) {
      Long leadId = longOrNull(body.get("leadId"));
      if (leadId != null) {
        leadRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), leadId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lead not found"));
      }
      if (body.containsKey("leadId") || leadId != null) {
        p.setLeadId(leadId);
      }
    }
    if (body.containsKey("opportunityId")) {
      p.setOpportunityId(longOrNull(body.get("opportunityId")));
    }
  }

  private void applyContent(PracticeProposalEntity p, Map<String, Object> body, boolean creating) {
    if (body.containsKey("title") || creating) {
      String title = str(body.get("title"));
      if (title == null || title.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title is required");
      }
      p.setTitle(title);
    }
    if (body.containsKey("currency")) {
      String currency = str(body.get("currency"));
      p.setCurrency(currency == null || currency.isBlank() ? "INR" : currency.toUpperCase(Locale.ROOT));
    } else if (creating) {
      p.setCurrency("INR");
    }
    if (body.containsKey("validUntil")) {
      p.setValidUntil(dateOrNull(body.get("validUntil")));
    }
    if (body.containsKey("engagementLetter")) {
      p.setEngagementLetter(str(body.get("engagementLetter")));
    } else if (creating && (p.getEngagementLetter() == null || p.getEngagementLetter().isBlank())) {
      p.setEngagementLetter(defaultEngagementLetter(p.getTitle()));
    }
    if (body.containsKey("terms")) {
      p.setTerms(str(body.get("terms")));
    }
    if (body.containsKey("lines") || body.containsKey("linesJson")) {
      Object raw = body.containsKey("lines") ? body.get("lines") : body.get("linesJson");
      List<Map<String, Object>> lines = normalizeLines(raw);
      p.setLinesJson(lines);
      p.setFeeTotal(sumFees(lines));
    } else if (creating) {
      p.setLinesJson(new ArrayList<>());
      p.setFeeTotal(BigDecimal.ZERO);
    }
    if (body.containsKey("feeTotal") && body.get("feeTotal") != null) {
      p.setFeeTotal(decimalOr(body.get("feeTotal"), p.getFeeTotal()));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> map = new LinkedHashMap<>();
      attrs.forEach((k, v) -> map.put(String.valueOf(k), v));
      p.setAttributes(map);
    }
  }

  private List<Map<String, Object>> normalizeLines(Object raw) {
    if (!(raw instanceof List<?> list)) {
      return new ArrayList<>();
    }
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object row : list) {
      if (!(row instanceof Map<?, ?> m)) {
        continue;
      }
      Map<String, Object> line = new LinkedHashMap<>();
      m.forEach((k, v) -> line.put(String.valueOf(k), v));
      if (line.containsKey("feeFrequency")) {
        line.put(
            "feeFrequency", PracticeFeeFrequencies.normalize(String.valueOf(line.get("feeFrequency"))));
      }
      out.add(line);
    }
    return out;
  }

  private static BigDecimal sumFees(List<Map<String, Object>> lines) {
    BigDecimal total = BigDecimal.ZERO;
    for (Map<String, Object> line : lines) {
      total = total.add(decimalOr(line.get("feeAmount"), BigDecimal.ZERO));
    }
    return total;
  }

  private String nextProposalNumber(String tenantId) {
    long seq =
        proposalRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId).stream()
                .map(PracticeProposalEntity::getProposalNumber)
                .distinct()
                .count()
            + 1;
    String slug = tenantId.replaceAll("[^A-Za-z0-9]", "");
    if (slug.length() > 12) {
      slug = slug.substring(0, 12);
    }
    return String.format(Locale.ROOT, "PP-%s-%04d", slug, seq);
  }

  private static String defaultEngagementLetter(String title) {
    return "Engagement letter — "
        + (title == null ? "Professional services" : title)
        + "\n\n"
        + "This letter confirms the scope of professional services to be rendered by the firm "
        + "for the client under applicable Indian laws and professional standards. "
        + "Fees, frequency, and retainership terms are as set out in the attached proposal schedule. "
        + "Work will commence upon acceptance of this engagement.";
  }

  private void recordTimeline(PracticeProposalEntity p, String type, String summary) {
    if (p.getAccountId() != null) {
      timelineService.recordEvent(
          "ACCOUNT", p.getAccountId(), type, summary, Map.of("proposalId", p.getId()));
    }
    if (p.getLeadId() != null) {
      timelineService.recordEvent(
          "LEAD", p.getLeadId(), type, summary, Map.of("proposalId", p.getId()));
    }
  }

  private PracticeProposalEntity require(Long id) {
    return proposalRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposal not found"));
  }

  private void ensureAccount(Long accountId) {
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Account not found"));
  }

  private Map<String, Object> toMap(PracticeProposalEntity p) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.getId());
    m.put("accountId", p.getAccountId());
    m.put("leadId", p.getLeadId());
    m.put("opportunityId", p.getOpportunityId());
    m.put("proposalNumber", p.getProposalNumber());
    m.put("title", p.getTitle());
    m.put("status", p.getStatus());
    m.put("versionNo", p.getVersionNo());
    m.put("supersedesId", p.getSupersedesId());
    m.put("feeTotal", p.getFeeTotal());
    m.put("currency", p.getCurrency());
    m.put("validUntil", p.getValidUntil() == null ? null : p.getValidUntil().toString());
    m.put("engagementLetter", p.getEngagementLetter());
    m.put("terms", p.getTerms());
    m.put("lines", p.getLinesJson() == null ? List.of() : p.getLinesJson());
    m.put("attributes", p.getAttributes() == null ? Map.of() : p.getAttributes());
    m.put("sentAt", p.getSentAt() == null ? null : p.getSentAt().toString());
    m.put("acceptedAt", p.getAcceptedAt() == null ? null : p.getAcceptedAt().toString());
    m.put("printPath", "/api/v1/crm/practice/proposals/" + p.getId() + "/print");
    m.put("pdfPath", "/api/v1/crm/practice/proposals/" + p.getId() + "/pdf");
    return m;
  }

  private static String normalizeStatus(String raw) {
    String v = raw.trim().toUpperCase(Locale.ROOT);
    if (!STATUSES.contains(v)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "status must be one of " + STATUSES);
    }
    return v;
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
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

  private static BigDecimal decimalOr(Object o, BigDecimal fallback) {
    if (o == null || String.valueOf(o).isBlank()) {
      return fallback == null ? BigDecimal.ZERO : fallback;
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

  private static LocalDate dateOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof LocalDate d) {
      return d;
    }
    try {
      return LocalDate.parse(String.valueOf(o).trim());
    } catch (Exception ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date: " + o);
    }
  }
}
