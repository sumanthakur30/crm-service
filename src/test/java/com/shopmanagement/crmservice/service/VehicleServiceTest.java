package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmVehicleEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmVehicleOwnerEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmVehicleOwnerRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmVehicleRepository;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

  @Mock private CrmVehicleRepository vehicleRepository;
  @Mock private CrmVehicleOwnerRepository ownerRepository;
  @Mock private CrmAccountRepository accountRepository;
  @Mock private TimelineService timelineService;

  private VehicleService service;

  @BeforeEach
  void setUp() {
    service =
        new VehicleService(vehicleRepository, ownerRepository, accountRepository, timelineService);
    TenantContextFilter.bindTenantForTests("demo-crm");
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void createNormalizesRegistrationAndLinksAccount() {
    CrmAccountEntity account = new CrmAccountEntity();
    account.setId(11L);
    account.setTenantId("demo-crm");
    when(accountRepository.findByTenantIdAndIdAndDeletedAtIsNull("demo-crm", 11L))
        .thenReturn(Optional.of(account));
    when(vehicleRepository.findByTenantIdAndRegistrationNumberAndDeletedAtIsNull(
            "demo-crm", "MH12AB1234"))
        .thenReturn(Optional.empty());
    when(vehicleRepository.save(any(CrmVehicleEntity.class)))
        .thenAnswer(
            inv -> {
              CrmVehicleEntity e = inv.getArgument(0);
              e.setId(201L);
              return e;
            });
    when(ownerRepository
            .findFirstByTenantIdAndVehicleIdAndPrimaryTrueAndEffectiveToIsNullAndDeletedAtIsNull(
                "demo-crm", 201L))
        .thenReturn(Optional.empty());
    when(ownerRepository.save(any(CrmVehicleOwnerEntity.class)))
        .thenAnswer(
            inv -> {
              CrmVehicleOwnerEntity e = inv.getArgument(0);
              e.setId(301L);
              return e;
            });
    when(ownerRepository.findByTenantIdAndVehicleIdAndDeletedAtIsNullOrderByEffectiveFromDesc(
            "demo-crm", 201L))
        .thenReturn(List.of());

    Map<String, Object> result =
        service.create(
            Map.of(
                "registrationNumber", "mh-12-ab-1234",
                "accountId", 11,
                "make", "Maruti",
                "model", "Swift",
                "vehicleClass", "PRIVATE_CAR",
                "fuelType", "PETROL"));

    assertThat(result.get("id")).isEqualTo(201L);
    assertThat(result.get("registrationNumber")).isEqualTo("MH12AB1234");
    assertThat(result.get("registrationDisplay")).isEqualTo("MH-12-AB-1234");
    assertThat(result.get("make")).isEqualTo("Maruti");

    ArgumentCaptor<CrmVehicleEntity> cap = ArgumentCaptor.forClass(CrmVehicleEntity.class);
    verify(vehicleRepository).save(cap.capture());
    assertThat(cap.getValue().getTenantId()).isEqualTo("demo-crm");
    verify(timelineService)
        .recordEvent(eq("VEHICLE"), eq(201L), eq("VEHICLE_CREATED"), any(), any());
    verify(timelineService)
        .recordEvent(eq("ACCOUNT"), eq(11L), eq("VEHICLE_LINKED"), any(), any());
  }

  @Test
  void createRejectsDuplicateRegistration() {
    CrmVehicleEntity existing = new CrmVehicleEntity();
    existing.setId(99L);
    existing.setRegistrationNumber("MH12AB1234");
    existing.setRegistrationDisplay("MH12AB1234");
    when(vehicleRepository.findByTenantIdAndRegistrationNumberAndDeletedAtIsNull(
            "demo-crm", "MH12AB1234"))
        .thenReturn(Optional.of(existing));

    assertThatThrownBy(() -> service.create(Map.of("registrationNumber", "MH12 AB 1234")))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("already exists");
    verify(vehicleRepository, never()).save(any());
  }

  @Test
  void checkRegistrationWarnsWithoutCreating() {
    CrmVehicleEntity existing = new CrmVehicleEntity();
    existing.setId(99L);
    existing.setRegistrationNumber("MH12AB1234");
    existing.setRegistrationDisplay("MH-12-AB-1234");
    when(vehicleRepository.findByTenantIdAndRegistrationNumberAndDeletedAtIsNull(
            "demo-crm", "MH12AB1234"))
        .thenReturn(Optional.of(existing));

    Map<String, Object> check = service.checkRegistration("mh12ab1234", null);
    assertThat(check.get("exists")).isEqualTo(true);
    assertThat(check.get("vehicleId")).isEqualTo(99L);
    assertThat(check.get("warning")).asString().contains("already exists");
  }

  @Test
  void normalizeRegistrationStripsSeparators() {
    assertThat(VehicleService.normalizeRegistration(" mh-12 ab.1234 ")).isEqualTo("MH12AB1234");
    assertThat(VehicleService.normalizeRegistration("")).isNull();
  }
}
