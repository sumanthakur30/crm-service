package com.shopmanagement.crmservice.service;

import java.math.BigDecimal;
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

import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyVehicleEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmVehicleEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyVehicleRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmVehicleRepository;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Policy↔vehicle M:N schedule (individual + fleet). History preserved on prior policy after renewal.
 */
@Service
public class PolicyVehicleService {

  private static final Set<String> COVER_TYPES =
      Set.of("COMPREHENSIVE", "THIRD_PARTY", "OWN_DAMAGE");

  private final CrmPolicyVehicleRepository policyVehicleRepository;
  private final CrmPolicyRepository policyRepository;
  private final CrmVehicleRepository vehicleRepository;
  private final TimelineService timelineService;

  public PolicyVehicleService(
      CrmPolicyVehicleRepository policyVehicleRepository,
      CrmPolicyRepository policyRepository,
      CrmVehicleRepository vehicleRepository,
      TimelineService timelineService) {
    this.policyVehicleRepository = policyVehicleRepository;
    this.policyRepository = policyRepository;
    this.vehicleRepository = vehicleRepository;
    this.timelineService = timelineService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listForPolicy(Long policyId) {
    String tenantId = TenantIds.require();
    requirePolicy(tenantId, policyId);
    List<Map<String, Object>> out = new ArrayList<>();
    for (CrmPolicyVehicleEntity row :
        policyVehicleRepository.findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoAsc(
            tenantId, policyId)) {
      out.add(toMap(row, true));
    }
    return out;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listForVehicle(Long vehicleId) {
    String tenantId = TenantIds.require();
    requireVehicle(tenantId, vehicleId);
    List<Map<String, Object>> out = new ArrayList<>();
    for (CrmPolicyVehicleEntity row :
        policyVehicleRepository.findByTenantIdAndVehicleIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
            tenantId, vehicleId)) {
      out.add(toMap(row, false));
    }
    return out;
  }

  @Transactional
  public Map<String, Object> attach(Long policyId, Map<String, Object> body) {
    String tenantId = TenantIds.require();
    CrmPolicyEntity policy = requirePolicy(tenantId, policyId);
    Long vehicleId = longReq(body, "vehicleId");
    requireVehicle(tenantId, vehicleId);

    policyVehicleRepository
        .findByTenantIdAndPolicyIdAndVehicleIdAndDeletedAtIsNull(tenantId, policyId, vehicleId)
        .ifPresent(
            existing -> {
              throw new ResponseStatusException(
                  HttpStatus.CONFLICT, "Vehicle already on this policy schedule");
            });

    Integer scheduleNo = intOrNull(body.get("scheduleNo"));
    if (scheduleNo == null) {
      scheduleNo =
          policyVehicleRepository
              .findFirstByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoDesc(
                  tenantId, policyId)
              .map(r -> r.getScheduleNo() + 1)
              .orElse(1);
    }
    if (scheduleNo < 1) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scheduleNo must be >= 1");
    }

    CrmPolicyVehicleEntity row = new CrmPolicyVehicleEntity();
    row.setTenantId(tenantId);
    row.setPolicyId(policyId);
    row.setVehicleId(vehicleId);
    row.setScheduleNo(scheduleNo);
    applyMutable(row, body);
    row = policyVehicleRepository.save(row);

    // Hint product type for motor when first vehicle is attached.
    if (blankToNull(policy.getProductType()) == null) {
      policy.setProductType(scheduleNo > 1 ? "MOTOR_FLEET" : "MOTOR");
      policy.touch();
      policyRepository.save(policy);
    } else if ("MOTOR".equalsIgnoreCase(policy.getProductType()) && scheduleNo > 1) {
      policy.setProductType("MOTOR_FLEET");
      policy.touch();
      policyRepository.save(policy);
    }

    timelineService.recordEvent(
        "POLICY",
        policyId,
        "POLICY_VEHICLE_ATTACHED",
        "Vehicle #" + vehicleId + " added to schedule #" + scheduleNo,
        Map.of("vehicleId", vehicleId, "scheduleNo", scheduleNo, "policyVehicleId", row.getId()));
    timelineService.recordEvent(
        "VEHICLE",
        vehicleId,
        "VEHICLE_POLICY_ATTACHED",
        "Linked to policy #" + policyId,
        Map.of("policyId", policyId, "scheduleNo", scheduleNo));
    return toMap(row, true);
  }

  @Transactional
  public Map<String, Object> update(Long policyId, Long linkId, Map<String, Object> body) {
    String tenantId = TenantIds.require();
    requirePolicy(tenantId, policyId);
    CrmPolicyVehicleEntity row =
        policyVehicleRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, linkId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Policy vehicle link not found"));
    if (!row.getPolicyId().equals(policyId)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link does not belong to policy");
    }
    if (body.containsKey("scheduleNo")) {
      Integer scheduleNo = intOrNull(body.get("scheduleNo"));
      if (scheduleNo == null || scheduleNo < 1) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "scheduleNo must be >= 1");
      }
      row.setScheduleNo(scheduleNo);
    }
    applyMutable(row, body);
    row.touch();
    row = policyVehicleRepository.save(row);
    return toMap(row, true);
  }

  @Transactional
  public Map<String, Object> detach(Long policyId, Long linkId) {
    String tenantId = TenantIds.require();
    requirePolicy(tenantId, policyId);
    CrmPolicyVehicleEntity row =
        policyVehicleRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, linkId)
            .orElseThrow(
                () ->
                    new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Policy vehicle link not found"));
    if (!row.getPolicyId().equals(policyId)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link does not belong to policy");
    }
    row.softDelete();
    policyVehicleRepository.save(row);
    timelineService.recordEvent(
        "POLICY",
        policyId,
        "POLICY_VEHICLE_DETACHED",
        "Vehicle #" + row.getVehicleId() + " removed from schedule",
        Map.of("vehicleId", row.getVehicleId(), "policyVehicleId", linkId));
    Map<String, Object> m = toMap(row, false);
    m.put("deleted", true);
    return m;
  }

  /**
   * Copy schedule lines from an expired/renewed policy onto its successor. Prior rows stay on the
   * source policy so history is preserved.
   */
  @Transactional
  public List<Map<String, Object>> copySchedule(Long fromPolicyId, Long toPolicyId) {
    String tenantId = TenantIds.require();
    if (fromPolicyId.equals(toPolicyId)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "fromPolicyId and toPolicyId must differ");
    }
    requirePolicy(tenantId, fromPolicyId);
    requirePolicy(tenantId, toPolicyId);
    List<CrmPolicyVehicleEntity> source =
        policyVehicleRepository.findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoAsc(
            tenantId, fromPolicyId);
    List<Map<String, Object>> copied = new ArrayList<>();
    for (CrmPolicyVehicleEntity src : source) {
      if (policyVehicleRepository
          .findByTenantIdAndPolicyIdAndVehicleIdAndDeletedAtIsNull(
              tenantId, toPolicyId, src.getVehicleId())
          .isPresent()) {
        continue;
      }
      CrmPolicyVehicleEntity row = new CrmPolicyVehicleEntity();
      row.setTenantId(tenantId);
      row.setPolicyId(toPolicyId);
      row.setVehicleId(src.getVehicleId());
      row.setScheduleNo(src.getScheduleNo());
      row.setCoverType(src.getCoverType());
      row.setIdvAmount(src.getIdvAmount());
      row.setPremiumAmount(src.getPremiumAmount());
      if (src.getAttributes() != null) {
        row.setAttributes(new LinkedHashMap<>(src.getAttributes()));
      }
      row = policyVehicleRepository.save(row);
      copied.add(toMap(row, false));
    }
    if (!copied.isEmpty()) {
      timelineService.recordEvent(
          "POLICY",
          toPolicyId,
          "POLICY_VEHICLE_SCHEDULE_COPIED",
          "Copied " + copied.size() + " vehicle(s) from policy #" + fromPolicyId,
          Map.of("fromPolicyId", fromPolicyId, "count", copied.size()));
    }
    return copied;
  }

  private void applyMutable(CrmPolicyVehicleEntity row, Map<String, Object> body) {
    if (body.containsKey("coverType")) {
      String cover = blankToNull(str(body.get("coverType")));
      row.setCoverType(cover == null ? null : normalizeCover(cover));
    }
    if (body.containsKey("idvAmount")) {
      row.setIdvAmount(decimalOrNull(body.get("idvAmount")));
    }
    if (body.containsKey("premiumAmount")) {
      row.setPremiumAmount(decimalOrNull(body.get("premiumAmount")));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      row.setAttributes(copy);
    }
  }

  private Map<String, Object> toMap(CrmPolicyVehicleEntity row, boolean includeVehicle) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", row.getId());
    m.put("policyId", row.getPolicyId());
    m.put("vehicleId", row.getVehicleId());
    m.put("scheduleNo", row.getScheduleNo());
    m.put("coverType", row.getCoverType());
    m.put("idvAmount", row.getIdvAmount());
    m.put("premiumAmount", row.getPremiumAmount());
    m.put("attributes", row.getAttributes() == null ? Map.of() : row.getAttributes());
    m.put("createdAt", row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
    m.put("updatedAt", row.getUpdatedAt() == null ? null : row.getUpdatedAt().toString());
    if (includeVehicle) {
      vehicleRepository
          .findByTenantIdAndIdAndDeletedAtIsNull(row.getTenantId(), row.getVehicleId())
          .ifPresent(
              v -> {
                Map<String, Object> vehicle = new LinkedHashMap<>();
                vehicle.put("id", v.getId());
                vehicle.put("registrationNumber", v.getRegistrationNumber());
                vehicle.put("registrationDisplay", v.getRegistrationDisplay());
                vehicle.put("make", v.getMake());
                vehicle.put("model", v.getModel());
                vehicle.put("variant", v.getVariant());
                vehicle.put("vehicleClass", v.getVehicleClass());
                m.put("vehicle", vehicle);
              });
    }
    return m;
  }

  private CrmPolicyEntity requirePolicy(String tenantId, Long policyId) {
    return policyRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, policyId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Policy not found"));
  }

  private CrmVehicleEntity requireVehicle(String tenantId, Long vehicleId) {
    return vehicleRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, vehicleId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
  }

  private static String normalizeCover(String cover) {
    String c = cover.trim().toUpperCase(Locale.ROOT);
    if (!COVER_TYPES.contains(c)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "coverType must be one of COMPREHENSIVE, THIRD_PARTY, OWN_DAMAGE");
    }
    return c;
  }

  private static Long longReq(Map<String, Object> body, String key) {
    Long v = longOrNull(body.get(key));
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " is required");
    }
    return v;
  }

  private static Long longOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid id value");
    }
  }

  private static Integer intOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid integer value");
    }
  }

  private static BigDecimal decimalOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof BigDecimal bd) {
      return bd;
    }
    if (raw instanceof Number n) {
      return BigDecimal.valueOf(n.doubleValue());
    }
    try {
      return new BigDecimal(String.valueOf(raw).trim());
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid decimal value");
    }
  }

  private static String str(Object v) {
    return v == null ? null : String.valueOf(v);
  }

  private static String blankToNull(String v) {
    return v == null || v.isBlank() ? null : v.trim();
  }
}
