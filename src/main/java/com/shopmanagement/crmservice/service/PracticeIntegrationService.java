package com.shopmanagement.crmservice.service;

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

import com.shopmanagement.crmservice.persistence.entity.PracticeIntegrationConfigEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeIntegrationConfigRepository;
import com.shopmanagement.crmservice.practice.PracticePhase7Statuses;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Integration config stubs for WhatsApp / email / payment gateway / GST-MCA. Secrets are stored
 * server-side as opaque {@code secretRef} only — API responses never return secret values.
 */
@Service
public class PracticeIntegrationService {

  private static final Map<String, String> DEFAULT_NAMES =
      Map.of(
          "WHATSAPP", "WhatsApp Business",
          "EMAIL", "Transactional email",
          "PAYMENT_GATEWAY", "Payment gateway",
          "GST_MCA", "GST / MCA filing bridge");

  private static final Set<String> SECRET_KEYS =
      Set.of("apiKey", "apiSecret", "token", "password", "secret", "webhookSecret", "accessToken");

  private final PracticeIntegrationConfigRepository repository;
  private final PracticeAuditService auditService;

  public PracticeIntegrationService(
      PracticeIntegrationConfigRepository repository, PracticeAuditService auditService) {
    this.repository = repository;
    this.auditService = auditService;
  }

  @Transactional
  public List<Map<String, Object>> listOrSeed() {
    ensureDefaults();
    return repository
        .findByTenantIdAndDeletedAtIsNullOrderByIntegrationCodeAsc(TenantIds.require())
        .stream()
        .map(this::toPublic)
        .toList();
  }

  @Transactional
  public Map<String, Object> upsert(Map<String, Object> body) {
    String code;
    try {
      code = PracticePhase7Statuses.requireIntegrationCode(str(body.get("integrationCode")));
    } catch (IllegalArgumentException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
    }
    String tenantId = TenantIds.require();
    PracticeIntegrationConfigEntity e =
        repository
            .findByTenantIdAndIntegrationCodeAndDeletedAtIsNull(tenantId, code)
            .orElseGet(
                () -> {
                  PracticeIntegrationConfigEntity n = new PracticeIntegrationConfigEntity();
                  n.setTenantId(tenantId);
                  n.setIntegrationCode(code);
                  n.setDisplayName(DEFAULT_NAMES.getOrDefault(code, code));
                  return n;
                });
    if (body.containsKey("displayName") && str(body.get("displayName")) != null) {
      e.setDisplayName(str(body.get("displayName")));
    }
    if (body.containsKey("enabled")) {
      e.setEnabled(Boolean.parseBoolean(String.valueOf(body.get("enabled"))));
    }
    if (body.containsKey("notes")) {
      e.setNotes(str(body.get("notes")));
    }
    Map<String, Object> publicConfig = sanitizeConfig(body.get("config"));
    if (body.containsKey("config")) {
      e.setConfigJson(publicConfig);
    }
    // Accept secretRef as opaque pointer only — never store raw secret blobs from FE.
    if (body.containsKey("secretRef")) {
      String ref = str(body.get("secretRef"));
      e.setSecretRef(ref);
      e.setConfigured(ref != null && !ref.isBlank());
    } else if (body.containsKey("configured")) {
      e.setConfigured(Boolean.parseBoolean(String.valueOf(body.get("configured"))));
    }
    e.touch();
    PracticeIntegrationConfigEntity saved = repository.save(e);
    auditService.record(
        "INTEGRATION",
        saved.getId(),
        "UPSERT",
        "Integration config updated: " + code,
        Map.of(
            "integrationCode",
            code,
            "enabled",
            saved.isEnabled(),
            "configured",
            saved.isConfigured(),
            "secretPresent",
            saved.getSecretRef() != null && !saved.getSecretRef().isBlank()));
    return toPublic(saved);
  }

  @Transactional
  public Map<String, Object> summary() {
    List<Map<String, Object>> items = listOrSeed();
    long enabled = items.stream().filter(i -> Boolean.TRUE.equals(i.get("enabled"))).count();
    long configured = items.stream().filter(i -> Boolean.TRUE.equals(i.get("configured"))).count();
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("integrations", items);
    out.put("enabledCount", enabled);
    out.put("configuredCount", configured);
    out.put(
        "stubNote",
        "Placeholders only — no live WhatsApp/email/payment/GST-MCA calls. Secrets never returned to frontend.");
    out.put("live", false);
    out.put("phase", 7);
    return out;
  }

  private void ensureDefaults() {
    String tenantId = TenantIds.require();
    for (String code : PracticePhase7Statuses.INTEGRATION_CODES) {
      if (repository.findByTenantIdAndIntegrationCodeAndDeletedAtIsNull(tenantId, code).isEmpty()) {
        PracticeIntegrationConfigEntity e = new PracticeIntegrationConfigEntity();
        e.setTenantId(tenantId);
        e.setIntegrationCode(code);
        e.setDisplayName(DEFAULT_NAMES.getOrDefault(code, code));
        e.setEnabled(false);
        e.setConfigured(false);
        e.setConfigJson(defaultPublicConfig(code));
        repository.save(e);
      }
    }
  }

  private Map<String, Object> toPublic(PracticeIntegrationConfigEntity e) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", e.getId());
    m.put("integrationCode", e.getIntegrationCode());
    m.put("displayName", e.getDisplayName());
    m.put("enabled", e.isEnabled());
    m.put("configured", e.isConfigured());
    m.put("secretPresent", e.getSecretRef() != null && !e.getSecretRef().isBlank());
    // Never expose secretRef or raw secrets to clients.
    m.put("config", sanitizeConfig(e.getConfigJson()));
    m.put("notes", e.getNotes());
    m.put("live", false);
    m.put("stub", true);
    return m;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> sanitizeConfig(Object raw) {
    Map<String, Object> out = new LinkedHashMap<>();
    if (!(raw instanceof Map<?, ?> map)) {
      return out;
    }
    for (Map.Entry<?, ?> entry : map.entrySet()) {
      String key = String.valueOf(entry.getKey());
      if (SECRET_KEYS.contains(key) || key.toLowerCase(Locale.ROOT).contains("secret")) {
        out.put(key, "***");
        continue;
      }
      Object val = entry.getValue();
      if (val instanceof Map<?, ?> nested) {
        out.put(key, sanitizeConfig(nested));
      } else if (val instanceof List<?> list) {
        List<Object> copy = new ArrayList<>();
        for (Object item : list) {
          copy.add(item instanceof Map<?, ?> ? sanitizeConfig(item) : item);
        }
        out.put(key, copy);
      } else {
        out.put(key, val);
      }
    }
    return out;
  }

  private static Map<String, Object> defaultPublicConfig(String code) {
    Map<String, Object> c = new LinkedHashMap<>();
    c.put("provider", "UNSET");
    c.put("endpoint", "");
    switch (code) {
      case "WHATSAPP" -> c.put("fromNumber", "");
      case "EMAIL" -> c.put("fromAddress", "");
      case "PAYMENT_GATEWAY" -> c.put("merchantId", "");
      case "GST_MCA" -> c.put("gstin", "");
      default -> {
        /* no-op */
      }
    }
    return c;
  }

  private static String str(Object o) {
    if (o == null) {
      return null;
    }
    String s = String.valueOf(o).trim();
    return s.isEmpty() ? null : s;
  }
}
