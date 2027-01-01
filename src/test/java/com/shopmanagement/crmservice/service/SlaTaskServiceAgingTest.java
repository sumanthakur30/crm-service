package com.shopmanagement.crmservice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import com.shopmanagement.crmservice.filter.TenantContextFilter;
import com.shopmanagement.crmservice.persistence.entity.CrmLeadEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmSlaPolicyEntity;
import com.shopmanagement.crmservice.persistence.entity.CrmTaskEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmLeadRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmOpportunityRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmSlaPolicyRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmTaskRepository;

@ExtendWith(MockitoExtension.class)
class SlaTaskServiceAgingTest {

  @Mock private CrmSlaPolicyRepository slaPolicyRepository;
  @Mock private CrmTaskRepository taskRepository;
  @Mock private CrmLeadRepository leadRepository;
  @Mock private CrmOpportunityRepository opportunityRepository;
  @Mock private TimelineService timelineService;
  @Mock private FollowUpTaskService followUpTaskService;
  @InjectMocks private SlaTaskService service;

  @BeforeEach
  void bindTenant() {
    TenantContextFilter.bindTenant("t1");
  }

  @AfterEach
  void clearTenant() {
    TenantContextFilter.clearTenantForTests();
  }

  @Test
  void agingUsesOneBoundedQueryAndCreatesTasksWithoutPerLeadExistsChecks() {
    CrmSlaPolicyEntity policy = new CrmSlaPolicyEntity();
    policy.setId(9L);
    policy.setCode("LEAD_IDLE_24H");
    policy.setObjectType("LEAD");
    policy.setIdleHours(24);
    policy.setPriority("HIGH");
    policy.setTaskTitle("Follow up idle lead");
    policy.setActive(true);
    when(slaPolicyRepository.findByTenantIdAndCodeAndDeletedAtIsNull("t1", "LEAD_IDLE_24H"))
        .thenReturn(Optional.of(policy));
    when(slaPolicyRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNull("t1"))
        .thenReturn(List.of(policy));

    CrmLeadEntity lead = new CrmLeadEntity();
    lead.setId(5L);
    lead.setTitle("Acme");
    when(leadRepository.findIdleWithoutOpenSlaTask(eq("t1"), eq("OPEN"), any(), eq(9L), any(Pageable.class)))
        .thenReturn(List.of(lead));
    when(taskRepository.save(any(CrmTaskEntity.class)))
        .thenAnswer(
            inv -> {
              CrmTaskEntity t = inv.getArgument(0);
              t.setId(77L);
              return t;
            });
    when(taskRepository.countByTenantIdAndStatusAndDueAtBeforeAndDeletedAtIsNull(eq("t1"), eq("OPEN"), any()))
        .thenReturn(2L);

    Map<String, Object> result = service.processAging();

    assertThat(result.get("tasksCreated")).isEqualTo(1);
    assertThat(result.get("openOverdueTasks")).isEqualTo(2L);
    ArgumentCaptor<Pageable> page = ArgumentCaptor.forClass(Pageable.class);
    verify(leadRepository).findIdleWithoutOpenSlaTask(eq("t1"), eq("OPEN"), any(), eq(9L), page.capture());
    assertThat(page.getValue().getPageSize()).isEqualTo(SlaTaskService.AGING_BATCH_LIMIT);
    verify(taskRepository, never())
        .existsByTenantIdAndRelatedTypeAndRelatedIdAndSlaPolicyIdAndStatusAndDeletedAtIsNull(
            any(), any(), anyLong(), anyLong(), any());
  }
}
