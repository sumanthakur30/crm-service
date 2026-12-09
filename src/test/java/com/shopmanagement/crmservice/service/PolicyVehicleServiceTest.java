package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmPolicyVehicleEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmVehicleEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmPolicyVehicleRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmVehicleRepository;

@ExtendWith(MockitoExtension.class)
class PolicyVehicleServiceTest {

  @Mock private CrmPolicyVehicleRepository policyVehicleRepository;
  @Mock private CrmPolicyRepository policyRepository;
  @Mock private CrmVehicleRepository vehicleRepository;
  @Mock private TimelineService timelineService;

  private PolicyVehicleService service;

  @BeforeEach
  void setUp() {
    service =
        new PolicyVehicleService(
            policyVehicleRepository, policyRepository, vehicleRepository, timelineService);
    TenantContextFilter.bindTenantForTests("demo-crm");
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void attachAddsScheduleLineAndSetsMotorProductType() {
    CrmPolicyEntity policy = new CrmPolicyEntity();
    policy.setId(10L);
    policy.setTenantId("demo-crm");
    policy.setStatus("DRAFT");
    CrmVehicleEntity vehicle = new CrmVehicleEntity();
    vehicle.setId(20L);
    vehicle.setTenantId("demo-crm");
    vehicle.setRegistrationNumber("MH12AB1234");
    vehicle.setRegistrationDisplay("MH12AB1234");
    vehicle.setMake("Honda");
    vehicle.setModel("City");

    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 10L))
        .thenReturn(Optional.of(policy));
    when(vehicleRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 20L))
        .thenReturn(Optional.of(vehicle));
    when(policyVehicleRepository.findByTenantIdAndPolicyIdAndVehicleIdAndDeletedAtIsNull(
            "demo-crm", 10L, 20L))
        .thenReturn(Optional.empty());
    when(policyVehicleRepository
            .findFirstByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoDesc("demo-crm", 10L))
        .thenReturn(Optional.empty());
    when(policyVehicleRepository.save(any(CrmPolicyVehicleEntity.class)))
        .thenAnswer(
            inv -> {
              CrmPolicyVehicleEntity e = inv.getArgument(0);
              e.setId(501L);
              return e;
            });
    when(policyRepository.save(any(CrmPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

    Map<String, Object> result =
        service.attach(10L, Map.of("vehicleId", 20, "coverType", "COMPREHENSIVE"));

    assertThat(result.get("id")).isEqualTo(501L);
    assertThat(result.get("scheduleNo")).isEqualTo(1);
    assertThat(result.get("coverType")).isEqualTo("COMPREHENSIVE");
    assertThat(policy.getProductType()).isEqualTo("MOTOR");
    verify(timelineService)
        .recordEvent(eq("POLICY"), eq(10L), eq("POLICY_VEHICLE_ATTACHED"), any(), any());
  }

  @Test
  void attachRejectsDuplicateVehicleOnPolicy() {
    CrmPolicyEntity policy = new CrmPolicyEntity();
    policy.setId(10L);
    policy.setTenantId("demo-crm");
    CrmVehicleEntity vehicle = new CrmVehicleEntity();
    vehicle.setId(20L);
    vehicle.setTenantId("demo-crm");
    CrmPolicyVehicleEntity existing = new CrmPolicyVehicleEntity();
    existing.setId(1L);

    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 10L))
        .thenReturn(Optional.of(policy));
    when(vehicleRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 20L))
        .thenReturn(Optional.of(vehicle));
    when(policyVehicleRepository.findByTenantIdAndPolicyIdAndVehicleIdAndDeletedAtIsNull(
            "demo-crm", 10L, 20L))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(() -> service.attach(10L, Map.of("vehicleId", 20)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("already on this policy");
  }

  @Test
  void copySchedulePreservesSourceAndCreatesSuccessorRows() {
    CrmPolicyEntity from = new CrmPolicyEntity();
    from.setId(1L);
    from.setTenantId("demo-crm");
    CrmPolicyEntity to = new CrmPolicyEntity();
    to.setId(2L);
    to.setTenantId("demo-crm");
    CrmPolicyVehicleEntity src = new CrmPolicyVehicleEntity();
    src.setId(100L);
    src.setTenantId("demo-crm");
    src.setPolicyId(1L);
    src.setVehicleId(20L);
    src.setScheduleNo(1);
    src.setCoverType("THIRD_PARTY");

    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 1L))
        .thenReturn(Optional.of(from));
    when(policyRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 2L))
        .thenReturn(Optional.of(to));
    when(policyVehicleRepository.findByTenantIdAndPolicyIdAndDeletedAtIsNullOrderByScheduleNoAsc(
            "demo-crm", 1L))
        .thenReturn(List.of(src));
    when(policyVehicleRepository.findByTenantIdAndPolicyIdAndVehicleIdAndDeletedAtIsNull(
            "demo-crm", 2L, 20L))
        .thenReturn(Optional.empty());
    when(policyVehicleRepository.save(any(CrmPolicyVehicleEntity.class)))
        .thenAnswer(
            inv -> {
              CrmPolicyVehicleEntity e = inv.getArgument(0);
              e.setId(200L);
              return e;
            });

    List<Map<String, Object>> copied = service.copySchedule(1L, 2L);
    assertThat(copied).hasSize(1);
    assertThat(copied.get(0).get("policyId")).isEqualTo(2L);
    assertThat(copied.get(0).get("vehicleId")).isEqualTo(20L);
    assertThat(copied.get(0).get("coverType")).isEqualTo("THIRD_PARTY");
    assertThat(src.getDeletedAt()).isNull();
  }
}
