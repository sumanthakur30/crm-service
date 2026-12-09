package com.shopmanagement.crmservice.persistence.entity;

import java.util.LinkedHashMap;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "crm_vehicle")
@Getter
@Setter
public class CrmVehicleEntity extends TenantAuditableEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  /** Normalized uppercase registration (no spaces/hyphens). */
  @Column(name = "registration_number", nullable = false, length = 32)
  private String registrationNumber;

  @Column(name = "registration_display", length = 32)
  private String registrationDisplay;

  @Column(length = 64)
  private String make;

  @Column(length = 64)
  private String model;

  @Column(length = 64)
  private String variant;

  @Column(name = "manufacturing_year")
  private Integer manufacturingYear;

  /** PETROL, DIESEL, CNG, ELECTRIC, HYBRID, OTHER */
  @Column(name = "fuel_type", length = 32)
  private String fuelType;

  /** TWO_WHEELER, PRIVATE_CAR, COMMERCIAL, GCV, PCV, OTHER */
  @Column(name = "vehicle_class", length = 32)
  private String vehicleClass;

  @Column(name = "chassis_number", length = 64)
  private String chassisNumber;

  @Column(name = "engine_number", length = 64)
  private String engineNumber;

  @Column(name = "seating_capacity")
  private Integer seatingCapacity;

  @Column(name = "cubic_capacity")
  private Integer cubicCapacity;

  @Column(name = "rto_code", length = 16)
  private String rtoCode;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(nullable = false, columnDefinition = "jsonb")
  private Map<String, Object> attributes = new LinkedHashMap<>();
}
