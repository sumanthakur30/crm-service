package com.shopmanagement.crmservice.support;

import java.util.List;

import com.shopmanagement.crmservice.security.CrmAccessScope;
import com.shopmanagement.crmservice.security.CrmRecordScopeService.ScopeListFilter;

/** Normalizes list-scope filters into JPQL parameters used by analytics aggregate queries. */
public record AnalyticsScopeParams(
    String scopeMode, String scopeUserId, List<String> scopeTeamIds) {

  private static final String NO_TEAM_PLACEHOLDER = "__NONE__";

  public static AnalyticsScopeParams from(ScopeListFilter filter) {
    if (filter == null || filter.scope() == CrmAccessScope.ORG) {
      return orgWide();
    }
    String scopeUserId = filter.scopeUserId();
    List<String> teamIds =
        filter.scopeTeamIds() == null || filter.scopeTeamIds().isEmpty()
            ? List.of(NO_TEAM_PLACEHOLDER)
            : filter.scopeTeamIds();
    return new AnalyticsScopeParams(filter.scope().name(), scopeUserId, teamIds);
  }

  public static AnalyticsScopeParams orgWide() {
    return new AnalyticsScopeParams("ORG", null, List.of(NO_TEAM_PLACEHOLDER));
  }
}