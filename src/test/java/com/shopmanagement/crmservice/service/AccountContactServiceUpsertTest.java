package com.shopmanagement.crmservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmAccountEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmContactRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmOpportunityRepository;

@ExtendWith(MockitoExtension.class)
class AccountContactServiceUpsertTest {

  @Mock private CrmAccountRepository accountRepository;
  @Mock private CrmContactRepository contactRepository;
  @Mock private CrmLeadRepository leadRepository;
  @Mock private CrmOpportunityRepository opportunityRepository;
  @Mock private ErpFederationService erpFederationService;

  private AccountContactService service;

  @BeforeEach
  void setUp() {
    TenantContextFilter.bindTenantForTests("demo-crm");
    service =
        new AccountContactService(
            accountRepository,
            contactRepository,
            leadRepository,
            opportunityRepository,
            erpFederationService);
  }

  @AfterEach
  void tearDown() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void upsertAccount_acceptsExplicitNullBranchId() {
    when(accountRepository.save(any(CrmAccountEntity.class)))
        .thenAnswer(
            inv -> {
              CrmAccountEntity e = inv.getArgument(0);
              e.setId(42L);
              return e;
            });

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", "Test Client");
    body.put("entityType", "OTHER");
    body.put("clientStatus", "PROSPECT");
    body.put("partnerOwnerUserId", "8800706663");
    body.put("branchId", null);

    Map<String, Object> saved = service.upsertAccount(body);

    ArgumentCaptor<CrmAccountEntity> cap = ArgumentCaptor.forClass(CrmAccountEntity.class);
    verify(accountRepository).save(cap.capture());
    assertNull(cap.getValue().getBranchId());
    assertEquals("8800706663", cap.getValue().getPartnerOwnerUserId());
    assertEquals("Test Client", saved.get("name"));
    assertEquals(42L, saved.get("id"));
  }

  @Test
  void upsertAccount_omittedBranchId_createsWithoutBranch() {
    when(accountRepository.save(any(CrmAccountEntity.class)))
        .thenAnswer(
            inv -> {
              CrmAccountEntity e = inv.getArgument(0);
              e.setId(7L);
              return e;
            });

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", "Omit Branch");

    Map<String, Object> saved = service.upsertAccount(body);

    ArgumentCaptor<CrmAccountEntity> cap = ArgumentCaptor.forClass(CrmAccountEntity.class);
    verify(accountRepository).save(cap.capture());
    assertNull(cap.getValue().getBranchId());
    assertEquals(7L, saved.get("id"));
  }
}
