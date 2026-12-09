package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeAiProposalEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeAiProposalRepository;
import com.shopmanagement.crmservice.practice.PracticePhase7Statuses;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Practice AI assistant stubs. Propose creates drafts only. Confirm is the sole mutation path and
 * never auto-files returns or auto-approves payments.
 */
@Service
public class PracticeAiAssistantService {

  private final PracticeAiProposalRepository proposalRepository;
  private final CrmAccountRepository accountRepository;
  private final AccountContactService accountContactService;
  private final PracticeCommunicationService communicationService;
  private final PracticeTaskService taskService;
  private final PracticeAuditService auditService;

  public PracticeAiAssistantService(
      PracticeAiProposalRepository proposalRepository,
      CrmAccountRepository accountRepository,
      AccountContactService accountContactService,
      PracticeCommunicationService communicationService,
      PracticeTaskService taskService,
      PracticeAuditService auditService) {
    this.proposalRepository = proposalRepository;
    this.accountRepository = accountRepository;
    this.accountContactService = accountContactService;
    this.communicationService = communicationService;
    this.taskService = taskService;
    this.auditService = auditService;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> search(Map<String, Object> body) {
    String q = str(body.get("q"));
    if (q == null || q.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "q required");
    }
    String needle = q.trim().toLowerCase(Locale.ROOT);
    List<Map<String, Object>> hits = new ArrayList<>();
    for (CrmAccountEntity a :
        accountRepository.findByTenantIdAndDeletedAtIsNullOrderByNameAsc(TenantIds.require())) {
      String blob =
          ((a.getName() == null ? "" : a.getName())
                  + " "
                  + (a.getPan() == null ? "" : a.getPan())
                  + " "
                  + (a.getGstin() == null ? "" : a.getGstin())
                  + " "
                  + (a.getTradeName() == null ? "" : a.getTradeName()))
              .toLowerCase(Locale.ROOT);
      if (blob.contains(needle)) {
        Map<String, Object> hit = new LinkedHashMap<>();
        hit.put("entityType", "ACCOUNT");
        hit.put("id", a.getId());
        hit.put("name", a.getName());
        hit.put("clientStatus", a.getClientStatus());
        hit.put("pan", a.getPan());
        hits.add(hit);
      }
      if (hits.size() >= 25) {
        break;
      }
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("mode", PracticePhase7Statuses.MODE_HEURISTIC_STUB);
    out.put("q", q);
    out.put("hits", hits);
    out.put("count", hits.size());
    out.put(
        "stubNote",
        "Heuristic name/PAN/GSTIN contains-search — not a production RAG/search index.");
    out.put("mutates", false);
    auditService.record(
        "AI", null, "SEARCH", "AI search stub: " + q, Map.of("hitCount", hits.size()));
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> summarize(Map<String, Object> body) {
    Long accountId = asLong(body.get("accountId"));
    if (accountId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountId required");
    }
    Map<String, Object> account = accountContactService.getAccount(accountId);
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("accountId", accountId);
    summary.put("name", account.get("name"));
    summary.put("entityType", account.get("entityType"));
    summary.put("clientStatus", account.get("clientStatus"));
    summary.put("pan", account.get("pan"));
    summary.put("gstin", account.get("gstin"));
    summary.put("partnerOwnerUserId", account.get("partnerOwnerUserId"));
    summary.put("branchId", account.get("branchId"));
    summary.put(
        "text",
        "Stub summary for "
            + account.get("name")
            + " ("
            + account.get("entityType")
            + ", "
            + account.get("clientStatus")
            + "). Replace with model-backed briefing later.");
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("mode", PracticePhase7Statuses.MODE_HEURISTIC_STUB);
    out.put("summary", summary);
    out.put("mutates", false);
    out.put("stubNote", "Template summary only — not LLM production output.");
    auditService.record(
        "AI", accountId, "SUMMARIZE", "AI summarize stub for account " + accountId, Map.of());
    return out;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listProposals(String status, Long accountId) {
    String tenantId = TenantIds.require();
    List<PracticeAiProposalEntity> rows;
    if (accountId != null) {
      rows =
          proposalRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, accountId);
    } else if (status != null && !status.isBlank()) {
      rows =
          proposalRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByCreatedAtDesc(
              tenantId, status.trim().toUpperCase(Locale.ROOT));
    } else {
      rows = proposalRepository.findByTenantIdAndDeletedAtIsNullOrderByCreatedAtDesc(tenantId);
    }
    return rows.stream().map(this::toMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> getProposal(Long id) {
    return toMap(require(id));
  }

  /**
   * Creates a draft proposal only. Never files returns, never records payments, never mutates
   * domain state beyond inserting the proposal row + audit.
   */
  @Transactional
  public Map<String, Object> propose(Map<String, Object> body) {
    String type;
    try {
      type = PracticePhase7Statuses.requireAiType(str(body.get("proposalType")));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
    String title = str(body.get("title"));
    if (title == null || title.isBlank()) {
      title = "AI draft: " + type;
    }
    Long accountId = asLong(body.get("accountId"));
    if (accountId != null) {
      accountRepository
          .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), accountId)
          .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }
    PracticeAiProposalEntity e = new PracticeAiProposalEntity();
    e.setTenantId(TenantIds.require());
    e.setAccountId(accountId);
    e.setProposalType(type);
    e.setTitle(title.trim());
    e.setSummary(str(body.get("summary")));
    e.setDraftPayload(asMap(body.get("draftPayload")));
    if (e.getDraftPayload().isEmpty() && body.get("draft") instanceof Map<?, ?>) {
      e.setDraftPayload(asMap(body.get("draft")));
    }
    e.setStatus("PROPOSED");
    e.setMode(PracticePhase7Statuses.MODE_HEURISTIC_STUB);
    e.setCreatedBy(TenantIds.currentUserOrDemo());
    PracticeAiProposalEntity saved = proposalRepository.save(e);
    auditService.record(
        "AI_PROPOSAL",
        saved.getId(),
        "PROPOSE",
        "AI proposal created: " + type + " (no domain mutation)",
        Map.of(
            "proposalType",
            type,
            "accountId",
            accountId,
            "mutates",
            false,
            "autoFile",
            false,
            "autoApprovePayment",
            false));
    return toMap(saved);
  }

  /**
   * Human confirm endpoint. Safe types may create a NOTE / TASK draft. FILING_SUGGESTION and
   * PAYMENT_SUGGESTION are marker-only — confirm records approval but does not file or pay.
   */
  @Transactional
  public Map<String, Object> confirm(Long id, Map<String, Object> body) {
    PracticeAiProposalEntity e = require(id);
    if (!"PROPOSED".equals(e.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only PROPOSED proposals can be confirmed");
    }
    String type = e.getProposalType();
    if (PracticePhase7Statuses.isMarkerOnly(type)) {
      e.setStatus("CONFIRMED");
      e.setConfirmedBy(TenantIds.currentUserOrDemo());
      e.setConfirmedAt(Instant.now());
      e.setResultRef("MARKER_ONLY_NO_MUTATION");
      e.touch();
      proposalRepository.save(e);
      Map<String, Object> payload = new LinkedHashMap<>();
      payload.put("proposalType", type);
      payload.put("applied", false);
      payload.put("reason", "Confirm marks approval only — staff must file/pay via existing desks");
      payload.put("autoFile", false);
      payload.put("autoApprovePayment", false);
      auditService.record(
          "AI_PROPOSAL",
          e.getId(),
          "CONFIRM_MARKER",
          "AI confirm marker-only (no filing/payment mutation): " + type,
          payload);
      Map<String, Object> out = toMap(e);
      out.put("applied", false);
      out.put(
          "confirmPolicy",
          "FILING/PAYMENT suggestions never auto-mutate; use Finance / Compliance desks.");
      return out;
    }

    String resultRef = null;
    boolean applied = false;
    if ("DRAFT_NOTE".equals(type)) {
      if (e.getAccountId() == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountId required on proposal");
      }
      Map<String, Object> noteBody = new LinkedHashMap<>();
      noteBody.put("accountId", e.getAccountId());
      noteBody.put("channel", "NOTE");
      noteBody.put(
          "subject",
          e.getDraftPayload().getOrDefault("subject", e.getTitle()));
      noteBody.put(
          "body",
          e.getDraftPayload()
              .getOrDefault(
                  "body",
                  e.getSummary() == null ? e.getTitle() : e.getSummary()));
      noteBody.put("direction", "OUTBOUND");
      Map<String, Object> created = communicationService.create(noteBody);
      resultRef = "COMM:" + created.get("id");
      applied = true;
    } else if ("DRAFT_TASK".equals(type)) {
      Object assignmentRaw = e.getDraftPayload().get("assignmentId");
      Long assignmentId = asLong(assignmentRaw);
      if (assignmentId == null) {
        e.setStatus("CONFIRMED");
        e.setConfirmedBy(TenantIds.currentUserOrDemo());
        e.setConfirmedAt(Instant.now());
        e.setResultRef("ACK_NEEDS_ASSIGNMENT_ID");
        e.touch();
        proposalRepository.save(e);
        auditService.record(
            "AI_PROPOSAL",
            e.getId(),
            "CONFIRM",
            "AI DRAFT_TASK confirmed without apply — assignmentId required in draftPayload",
            Map.of("applied", false, "autoFile", false, "autoApprovePayment", false));
        Map<String, Object> out = toMap(e);
        out.put("applied", false);
        out.put(
            "confirmPolicy",
            "DRAFT_TASK apply needs draftPayload.assignmentId (practice task is assignment-scoped).");
        return out;
      }
      Map<String, Object> taskBody = new LinkedHashMap<>();
      taskBody.put("assignmentId", assignmentId);
      taskBody.put(
          "title", e.getDraftPayload().getOrDefault("title", e.getTitle()));
      taskBody.put(
          "description",
          e.getDraftPayload()
              .getOrDefault(
                  "description", e.getSummary() == null ? "" : e.getSummary()));
      taskBody.put("status", "NEW");
      Map<String, Object> created = taskService.create(taskBody);
      resultRef = "TASK:" + created.get("id");
      applied = true;
    } else {
      // SEARCH_HITS / CLIENT_SUMMARY / DRAFT_EMAIL / OTHER — confirm records human OK, no apply.
      resultRef = "ACK_ONLY";
      applied = false;
    }

    e.setStatus("CONFIRMED");
    e.setConfirmedBy(TenantIds.currentUserOrDemo());
    e.setConfirmedAt(Instant.now());
    e.setResultRef(resultRef);
    e.touch();
    proposalRepository.save(e);
    auditService.record(
        "AI_PROPOSAL",
        e.getId(),
        "CONFIRM",
        "AI proposal confirmed: " + type + (applied ? " (applied)" : " (ack only)"),
        Map.of(
            "proposalType",
            type,
            "applied",
            applied,
            "resultRef",
            resultRef,
            "autoFile",
            false,
            "autoApprovePayment",
            false));
    Map<String, Object> out = toMap(e);
    out.put("applied", applied);
    out.put("resultRef", resultRef);
    return out;
  }

  @Transactional
  public Map<String, Object> reject(Long id, Map<String, Object> body) {
    PracticeAiProposalEntity e = require(id);
    if (!"PROPOSED".equals(e.getStatus())) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Only PROPOSED proposals can be rejected");
    }
    e.setStatus("REJECTED");
    e.setRejectedBy(TenantIds.currentUserOrDemo());
    e.setRejectedAt(Instant.now());
    e.setRejectReason(str(body.get("reason")));
    e.touch();
    proposalRepository.save(e);
    auditService.record(
        "AI_PROPOSAL",
        e.getId(),
        "REJECT",
        "AI proposal rejected: " + e.getProposalType(),
        Map.of("reason", e.getRejectReason()));
    return toMap(e);
  }

  private PracticeAiProposalEntity require(Long id) {
    return proposalRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(TenantIds.require(), id)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "AI proposal not found"));
  }

  private Map<String, Object> toMap(PracticeAiProposalEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("accountId", e.getAccountId());
    m.put("proposalType", e.getProposalType());
    m.put("title", e.getTitle());
    m.put("summary", e.getSummary());
    m.put("draftPayload", e.getDraftPayload());
    m.put("status", e.getStatus());
    m.put("mode", e.getMode());
    m.put("createdBy", e.getCreatedBy());
    m.put("confirmedBy", e.getConfirmedBy());
    m.put("confirmedAt", e.getConfirmedAt() == null ? null : e.getConfirmedAt().toString());
    m.put("rejectedBy", e.getRejectedBy());
    m.put("rejectedAt", e.getRejectedAt() == null ? null : e.getRejectedAt().toString());
    m.put("rejectReason", e.getRejectReason());
    m.put("resultRef", e.getResultRef());
    m.put("markerOnly", PracticePhase7Statuses.isMarkerOnly(e.getProposalType()));
    m.put(
        "safety",
        Map.of(
            "autoFileReturns",
            false,
            "autoApprovePayments",
            false,
            "requiresHumanConfirm",
            true));
    m.put("createdAt", e.getCreatedAt() == null ? null : e.getCreatedAt().toString());
    return m;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> asMap(Object raw) {
    if (!(raw instanceof Map<?, ?> map)) {
      return new LinkedHashMap<>();
    }
    Map<String, Object> out = new LinkedHashMap<>();
    for (Map.Entry<?, ?> e : map.entrySet()) {
      out.put(String.valueOf(e.getKey()), e.getValue());
    }
    return out;
  }

  private static String str(Object o) {
    if (o == null) {
      return null;
    }
    String s = String.valueOf(o).trim();
    return s.isEmpty() ? null : s;
  }

  private static Long asLong(Object o) {
    if (o == null) {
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
