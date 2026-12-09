package com.shopmanagement.crmservice.service;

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

import com.shopmanagement.crmservice.persistence.entity.CrmVehicleEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmVehicleOwnerEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmVehicleOwnerRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmVehicleRepository;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Motor vehicle register + account ownership history (Phase 1). Gated by FEATURE_CRM_INSURANCE.
 */
@Service
public class VehicleService {

  private static final Set<String> FUEL_TYPES =
      Set.of("PETROL", "DIESEL", "CNG", "ELECTRIC", "HYBRID", "OTHER");
  private static final Set<String> VEHICLE_CLASSES =
      Set.of("TWO_WHEELER", "PRIVATE_CAR", "COMMERCIAL", "GCV", "PCV", "OTHER");
  private static final Set<String> OWNER_ROLES = Set.of("REGISTERED_OWNER", "FINANCER", "USER");

  private final CrmVehicleRepository vehicleRepository;
  private final CrmVehicleOwnerRepository ownerRepository;
  private final CrmAccountRepository accountRepository;
  private final TimelineService timelineService;

  public VehicleService(
      CrmVehicleRepository vehicleRepository,
      CrmVehicleOwnerRepository ownerRepository,
      CrmAccountRepository accountRepository,
      TimelineService timelineService) {
    this.vehicleRepository = vehicleRepository;
    this.ownerRepository = ownerRepository;
    this.accountRepository = accountRepository;
    this.timelineService = timelineService;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long accountId, String q) {
    String tenantId = TenantIds.require();
    String query = blankToNull(q);
    List<CrmVehicleEntity> rows;
    if (accountId != null) {
      List<CrmVehicleOwnerEntity> owners =
          ownerRepository
              .findByTenantIdAndAccountIdAndEffectiveToIsNullAndDeletedAtIsNullOrderByUpdatedAtDesc(
                  tenantId, accountId);
      rows = new ArrayList<>();
      for (CrmVehicleOwnerEntity owner : owners) {
        vehicleRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, owner.getVehicleId())
            .ifPresent(rows::add);
      }
    } else {
      rows = vehicleRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    }
    List<Map<String, Object>> out = new ArrayList<>();
    for (CrmVehicleEntity v : rows) {
      if (query != null && !matchesQuery(v, query)) {
        continue;
      }
      out.add(toMap(v, true));
    }
    return out;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id), true);
  }

  /**
   * Soft duplicate check for UI warning before create. Returns exists=true when another vehicle
   * already uses the normalized registration in this tenant.
   */
  @Transactional(readOnly = true)
  public Map<String, Object> checkRegistration(String registration, Long excludeId) {
    String tenantId = TenantIds.require();
    String normalized = normalizeRegistration(registration);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("registrationNumber", normalized);
    out.put("exists", false);
    if (normalized == null) {
      return out;
    }
    vehicleRepository
        .findByTenantIdAndRegistrationNumberAndDeletedAtIsNull(tenantId, normalized)
        .ifPresent(
            existing -> {
              if (excludeId == null || !existing.getId().equals(excludeId)) {
                out.put("exists", true);
                out.put("vehicleId", existing.getId());
                out.put("registrationDisplay", existing.getRegistrationDisplay());
                out.put(
                    "warning",
                    "Registration "
                        + (existing.getRegistrationDisplay() != null
                            ? existing.getRegistrationDisplay()
                            : normalized)
                        + " already exists for this tenant");
              }
            });
    return out;
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    String display = blankToNull(str(body.get("registrationNumber")));
    if (display == null) {
      display = blankToNull(str(body.get("registrationDisplay")));
    }
    String normalized = normalizeRegistration(display);
    if (normalized == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "registrationNumber is required");
    }
    ensureUniqueRegistration(tenantId, normalized, null);

    CrmVehicleEntity v = new CrmVehicleEntity();
    v.setTenantId(tenantId);
    v.setRegistrationNumber(normalized);
    v.setRegistrationDisplay(display.trim().toUpperCase(Locale.ROOT));
    applyMutableFields(v, body, true);
    v = vehicleRepository.save(v);

    Long accountId = longOrNull(body.get("accountId"));
    if (accountId != null) {
      attachOwnerInternal(
          v,
          accountId,
          blankToNull(str(body.get("ownershipRole"))),
          body.get("isPrimary") == null || Boolean.TRUE.equals(body.get("isPrimary")),
          dateOrNull(body.get("effectiveFrom")));
    }

    timelineService.recordEvent(
        "VEHICLE",
        v.getId(),
        "VEHICLE_CREATED",
        "Vehicle registered · " + v.getRegistrationDisplay(),
        Map.of("registrationNumber", v.getRegistrationNumber()));
    if (accountId != null) {
      timelineService.recordEvent(
          "ACCOUNT",
          accountId,
          "VEHICLE_LINKED",
          "Vehicle " + v.getRegistrationDisplay() + " linked",
          Map.of("vehicleId", v.getId()));
    }
    return toMap(v, true);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    CrmVehicleEntity v = require(id);
    if (body.containsKey("registrationNumber") || body.containsKey("registrationDisplay")) {
      String display = blankToNull(str(body.get("registrationNumber")));
      if (display == null) {
        display = blankToNull(str(body.get("registrationDisplay")));
      }
      if (display != null) {
        String normalized = normalizeRegistration(display);
        ensureUniqueRegistration(v.getTenantId(), normalized, v.getId());
        v.setRegistrationNumber(normalized);
        v.setRegistrationDisplay(display.trim().toUpperCase(Locale.ROOT));
      }
    }
    applyMutableFields(v, body, false);
    v.touch();
    v = vehicleRepository.save(v);
    timelineService.recordEvent(
        "VEHICLE", v.getId(), "VEHICLE_UPDATED", "Vehicle updated", Map.of());
    return toMap(v, true);
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    CrmVehicleEntity v = require(id);
    // Close open ownerships so history remains readable but vehicle is gone from registers.
    LocalDate today = LocalDate.now();
    for (CrmVehicleOwnerEntity owner :
        ownerRepository.findByTenantIdAndVehicleIdAndEffectiveToIsNullAndDeletedAtIsNullOrderByIdAsc(
            v.getTenantId(), v.getId())) {
      owner.setEffectiveTo(today);
      owner.touch();
      ownerRepository.save(owner);
    }
    v.softDelete();
    vehicleRepository.save(v);
    timelineService.recordEvent(
        "VEHICLE", v.getId(), "VEHICLE_DELETED", "Vehicle soft-deleted", Map.of());
    Map<String, Object> m = toMap(v, false);
    m.put("deleted", true);
    return m;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listOwners(Long vehicleId) {
    require(vehicleId);
    String tenantId = TenantIds.require();
    List<Map<String, Object>> out = new ArrayList<>();
    for (CrmVehicleOwnerEntity o :
        ownerRepository.findByTenantIdAndVehicleIdAndDeletedAtIsNullOrderByEffectiveFromDesc(
            tenantId, vehicleId)) {
      out.add(ownerToMap(o));
    }
    return out;
  }

  @Transactional
  public Map<String, Object> addOwner(Long vehicleId, Map<String, Object> body) {
    CrmVehicleEntity v = require(vehicleId);
    Long accountId = longReq(body, "accountId");
    boolean primary =
        body.get("isPrimary") == null || Boolean.TRUE.equals(body.get("isPrimary"));
    CrmVehicleOwnerEntity owner =
        attachOwnerInternal(
            v,
            accountId,
            blankToNull(str(body.get("ownershipRole"))),
            primary,
            dateOrNull(body.get("effectiveFrom")));
    timelineService.recordEvent(
        "VEHICLE",
        vehicleId,
        "VEHICLE_OWNER_ADDED",
        "Owner account #" + accountId + " linked",
        Map.of("accountId", accountId, "ownershipId", owner.getId()));
    timelineService.recordEvent(
        "ACCOUNT",
        accountId,
        "VEHICLE_LINKED",
        "Vehicle " + v.getRegistrationDisplay() + " linked",
        Map.of("vehicleId", vehicleId));
    return ownerToMap(owner);
  }

  @Transactional
  public Map<String, Object> endOwner(Long vehicleId, Long ownershipId, Map<String, Object> body) {
    require(vehicleId);
    String tenantId = TenantIds.require();
    CrmVehicleOwnerEntity owner =
        ownerRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, ownershipId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ownership not found"));
    if (!owner.getVehicleId().equals(vehicleId)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ownership does not match vehicle");
    }
    if (owner.getEffectiveTo() != null) {
      return ownerToMap(owner);
    }
    LocalDate end = dateOrNull(body.get("effectiveTo"));
    if (end == null) {
      end = LocalDate.now();
    }
    if (end.isBefore(owner.getEffectiveFrom())) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "effectiveTo must be on/after effectiveFrom");
    }
    owner.setEffectiveTo(end);
    owner.touch();
    ownerRepository.save(owner);
    timelineService.recordEvent(
        "VEHICLE",
        vehicleId,
        "VEHICLE_OWNER_ENDED",
        "Ownership ended for account #" + owner.getAccountId(),
        Map.of("ownershipId", ownershipId, "effectiveTo", end.toString()));
    return ownerToMap(owner);
  }

  private CrmVehicleOwnerEntity attachOwnerInternal(
      CrmVehicleEntity v,
      Long accountId,
      String role,
      boolean primary,
      LocalDate effectiveFrom) {
    requireAccount(v.getTenantId(), accountId);
    LocalDate from = effectiveFrom == null ? LocalDate.now() : effectiveFrom;
    if (primary) {
      ownerRepository
          .findFirstByTenantIdAndVehicleIdAndPrimaryTrueAndEffectiveToIsNullAndDeletedAtIsNull(
              v.getTenantId(), v.getId())
          .ifPresent(
              existing -> {
                LocalDate close = from.minusDays(1);
                if (close.isBefore(existing.getEffectiveFrom())) {
                  close = existing.getEffectiveFrom();
                }
                existing.setEffectiveTo(close);
                existing.touch();
                ownerRepository.save(existing);
              });
    }
    CrmVehicleOwnerEntity owner = new CrmVehicleOwnerEntity();
    owner.setTenantId(v.getTenantId());
    owner.setVehicleId(v.getId());
    owner.setAccountId(accountId);
    owner.setOwnershipRole(role == null ? "REGISTERED_OWNER" : normalizeRole(role));
    owner.setPrimary(primary);
    owner.setEffectiveFrom(from);
    return ownerRepository.save(owner);
  }

  private void applyMutableFields(CrmVehicleEntity v, Map<String, Object> body, boolean creating) {
    if (body.containsKey("make") || creating) {
      v.setMake(blankToNull(str(body.get("make"))));
    }
    if (body.containsKey("model") || creating) {
      v.setModel(blankToNull(str(body.get("model"))));
    }
    if (body.containsKey("variant") || creating) {
      v.setVariant(blankToNull(str(body.get("variant"))));
    }
    if (body.containsKey("manufacturingYear")) {
      v.setManufacturingYear(intOrNull(body.get("manufacturingYear")));
    }
    if (body.containsKey("fuelType") || creating) {
      String fuel = blankToNull(str(body.get("fuelType")));
      v.setFuelType(fuel == null ? null : normalizeFuel(fuel));
    }
    if (body.containsKey("vehicleClass") || creating) {
      String cls = blankToNull(str(body.get("vehicleClass")));
      v.setVehicleClass(cls == null ? null : normalizeClass(cls));
    }
    if (body.containsKey("chassisNumber") || creating) {
      v.setChassisNumber(blankToNull(str(body.get("chassisNumber"))));
    }
    if (body.containsKey("engineNumber") || creating) {
      v.setEngineNumber(blankToNull(str(body.get("engineNumber"))));
    }
    if (body.containsKey("seatingCapacity")) {
      v.setSeatingCapacity(intOrNull(body.get("seatingCapacity")));
    }
    if (body.containsKey("cubicCapacity")) {
      v.setCubicCapacity(intOrNull(body.get("cubicCapacity")));
    }
    if (body.containsKey("rtoCode") || creating) {
      String rto = blankToNull(str(body.get("rtoCode")));
      v.setRtoCode(rto == null ? null : rto.toUpperCase(Locale.ROOT));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, val) -> copy.put(String.valueOf(k), val));
      v.setAttributes(copy);
    }
  }

  private void ensureUniqueRegistration(String tenantId, String normalized, Long excludeId) {
    vehicleRepository
        .findByTenantIdAndRegistrationNumberAndDeletedAtIsNull(tenantId, normalized)
        .ifPresent(
            existing -> {
              if (excludeId == null || !existing.getId().equals(excludeId)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Registration "
                        + (existing.getRegistrationDisplay() != null
                            ? existing.getRegistrationDisplay()
                            : normalized)
                        + " already exists for this tenant");
              }
            });
  }

  private void requireAccount(String tenantId, Long accountId) {
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Account not found"));
  }

  private CrmVehicleEntity require(Long id) {
    String tenantId = TenantIds.require();
    return vehicleRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
  }

  private Map<String, Object> toMap(CrmVehicleEntity v, boolean includeOwners) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", v.getId());
    m.put("registrationNumber", v.getRegistrationNumber());
    m.put("registrationDisplay", v.getRegistrationDisplay());
    m.put("make", v.getMake());
    m.put("model", v.getModel());
    m.put("variant", v.getVariant());
    m.put("manufacturingYear", v.getManufacturingYear());
    m.put("fuelType", v.getFuelType());
    m.put("vehicleClass", v.getVehicleClass());
    m.put("chassisNumber", v.getChassisNumber());
    m.put("engineNumber", v.getEngineNumber());
    m.put("seatingCapacity", v.getSeatingCapacity());
    m.put("cubicCapacity", v.getCubicCapacity());
    m.put("rtoCode", v.getRtoCode());
    m.put("attributes", v.getAttributes() == null ? Map.of() : v.getAttributes());
    m.put("createdAt", v.getCreatedAt() == null ? null : v.getCreatedAt().toString());
    m.put("updatedAt", v.getUpdatedAt() == null ? null : v.getUpdatedAt().toString());
    if (includeOwners) {
      List<Map<String, Object>> current = new ArrayList<>();
      List<Map<String, Object>> history = new ArrayList<>();
      for (CrmVehicleOwnerEntity o :
          ownerRepository.findByTenantIdAndVehicleIdAndDeletedAtIsNullOrderByEffectiveFromDesc(
              v.getTenantId(), v.getId())) {
        Map<String, Object> row = ownerToMap(o);
        if (o.getEffectiveTo() == null) {
          current.add(row);
        } else {
          history.add(row);
        }
      }
      m.put("currentOwners", current);
      m.put("ownerHistory", history);
      Long primaryAccountId =
          current.stream()
              .filter(r -> Boolean.TRUE.equals(r.get("isPrimary")))
              .map(r -> (Long) r.get("accountId"))
              .findFirst()
              .orElse(
                  current.isEmpty() ? null : (Long) current.get(0).get("accountId"));
      m.put("primaryAccountId", primaryAccountId);
    }
    return m;
  }

  private static Map<String, Object> ownerToMap(CrmVehicleOwnerEntity o) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", o.getId());
    m.put("vehicleId", o.getVehicleId());
    m.put("accountId", o.getAccountId());
    m.put("ownershipRole", o.getOwnershipRole());
    m.put("isPrimary", o.isPrimary());
    m.put("effectiveFrom", o.getEffectiveFrom() == null ? null : o.getEffectiveFrom().toString());
    m.put("effectiveTo", o.getEffectiveTo() == null ? null : o.getEffectiveTo().toString());
    m.put("attributes", o.getAttributes() == null ? Map.of() : o.getAttributes());
    m.put("createdAt", o.getCreatedAt() == null ? null : o.getCreatedAt().toString());
    m.put("updatedAt", o.getUpdatedAt() == null ? null : o.getUpdatedAt().toString());
    return m;
  }

  static String normalizeRegistration(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return raw.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
  }

  private static boolean matchesQuery(CrmVehicleEntity v, String q) {
    String needle = q.toLowerCase(Locale.ROOT);
    String normalizedNeedle = normalizeRegistration(q);
    return contains(v.getRegistrationNumber(), needle)
        || contains(v.getRegistrationDisplay(), needle)
        || (normalizedNeedle != null
            && v.getRegistrationNumber() != null
            && v.getRegistrationNumber().contains(normalizedNeedle))
        || contains(v.getMake(), needle)
        || contains(v.getModel(), needle)
        || contains(v.getChassisNumber(), needle)
        || contains(v.getEngineNumber(), needle);
  }

  private static boolean contains(String value, String needle) {
    return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
  }

  private static String normalizeFuel(String fuel) {
    String f = fuel.trim().toUpperCase(Locale.ROOT);
    if (!FUEL_TYPES.contains(f)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "fuelType must be one of PETROL, DIESEL, CNG, ELECTRIC, HYBRID, OTHER");
    }
    return f;
  }

  private static String normalizeClass(String vehicleClass) {
    String c = vehicleClass.trim().toUpperCase(Locale.ROOT);
    if (!VEHICLE_CLASSES.contains(c)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "vehicleClass must be one of TWO_WHEELER, PRIVATE_CAR, COMMERCIAL, GCV, PCV, OTHER");
    }
    return c;
  }

  private static String normalizeRole(String role) {
    String r = role.trim().toUpperCase(Locale.ROOT);
    if (!OWNER_ROLES.contains(r)) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST,
          "ownershipRole must be one of REGISTERED_OWNER, FINANCER, USER");
    }
    return r;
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

  private static LocalDate dateOrNull(Object raw) {
    if (raw == null || String.valueOf(raw).isBlank()) {
      return null;
    }
    if (raw instanceof LocalDate d) {
      return d;
    }
    try {
      return LocalDate.parse(String.valueOf(raw).trim());
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date (use YYYY-MM-DD)");
    }
  }

  private static String str(Object v) {
    return v == null ? null : String.valueOf(v);
  }

  private static String blankToNull(String v) {
    return v == null || v.isBlank() ? null : v.trim();
  }
}
