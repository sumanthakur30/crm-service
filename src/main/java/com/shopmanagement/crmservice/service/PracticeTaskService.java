package com.shopmanagement.crmservice.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.PracticeAssignmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeTaskEntity;
import com.shopmanagement.crmservice.persistence.repo.PracticeAssignmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeTaskRepository;
import com.shopmanagement.crmservice.practice.PracticeWorkflowStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

@Service
public class PracticeTaskService {

  private final PracticeTaskRepository taskRepository;
  private final PracticeAssignmentRepository assignmentRepository;

  public PracticeTaskService(
      PracticeTaskRepository taskRepository, PracticeAssignmentRepository assignmentRepository) {
    this.taskRepository = taskRepository;
    this.assignmentRepository = assignmentRepository;
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(Long assignmentId, Long accountId, String status, String assigneeUserId) {
    String tenantId = TenantIds.require();
    List<PracticeTaskEntity> rows;
    if (assignmentId != null) {
      rows =
          taskRepository.findByTenantIdAndAssignmentIdAndDeletedAtIsNullOrderBySortOrderAscIdAsc(
              tenantId, assignmentId);
    } else if (accountId != null) {
      rows =
          taskRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId);
    } else if (assigneeUserId != null && !assigneeUserId.isBlank()) {
      rows =
          taskRepository
              .findByTenantIdAndAssigneeUserIdAndDeletedAtIsNullOrderByDueDateAscUpdatedAtDesc(
                  tenantId, assigneeUserId.trim());
    } else if (status != null && !status.isBlank()) {
      rows =
          taskRepository.findByTenantIdAndStatusAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, PracticeWorkflowStatuses.normalizeTask(status));
    } else {
      rows = taskRepository.findByTenantIdAndDeletedAtIsNullOrderByUpdatedAtDesc(tenantId);
    }
    if (status != null && !status.isBlank() && assignmentId != null) {
      String s = PracticeWorkflowStatuses.normalizeTask(status);
      rows = rows.stream().filter(r -> s.equals(r.getStatus())).toList();
    }
    return rows.stream().map(PracticeTaskService::toMap).toList();
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listForAssignment(Long assignmentId) {
    return list(assignmentId, null, null, null);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> get(Long id) {
    return toMap(require(id));
  }

  @Transactional
  public Map<String, Object> create(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long assignmentId = requireLong(body.get("assignmentId"), "assignmentId");
    PracticeAssignmentEntity assignment = requireAssignment(assignmentId);

    PracticeTaskEntity t = new PracticeTaskEntity();
    t.setTenantId(tenantId);
    t.setAssignmentId(assignment.getId());
    t.setAccountId(assignment.getAccountId());
    applyMutable(t, body, true);
    if (t.getTitle() == null || t.getTitle().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "title required");
    }
    if (t.getAssigneeUserId() == null) {
      t.setAssigneeUserId(assignment.getAssigneeUserId());
    }
    if (t.getReviewerUserId() == null) {
      t.setReviewerUserId(assignment.getReviewerUserId());
    }
    if (t.getDueDate() == null) {
      t.setDueDate(assignment.getDueDate());
    }
    return toMap(taskRepository.save(t));
  }

  @Transactional
  public PracticeTaskEntity createDefaultForAssignment(PracticeAssignmentEntity assignment) {
    PracticeTaskEntity t = new PracticeTaskEntity();
    t.setTenantId(assignment.getTenantId());
    t.setAssignmentId(assignment.getId());
    t.setAccountId(assignment.getAccountId());
    t.setTitle(assignment.getTitle());
    t.setStatus("NEW");
    t.setAssigneeUserId(assignment.getAssigneeUserId());
    t.setReviewerUserId(assignment.getReviewerUserId());
    t.setDueDate(assignment.getDueDate());
    List<Map<String, Object>> checklist = new ArrayList<>();
    checklist.add(Map.of("id", "collect", "label", "Collect documents", "done", false));
    checklist.add(Map.of("id", "prepare", "label", "Prepare working papers", "done", false));
    checklist.add(Map.of("id", "review", "label", "Partner/manager review", "done", false));
    t.setChecklistJson(checklist);
    return taskRepository.save(t);
  }

  @Transactional
  public Map<String, Object> update(Long id, Map<String, Object> body) {
    PracticeTaskEntity t = require(id);
    applyMutable(t, body, false);
    t.touch();
    return toMap(taskRepository.save(t));
  }

  @Transactional
  public Map<String, Object> addComment(Long id, Map<String, Object> body) {
    PracticeTaskEntity t = require(id);
    String text = str(body.get("text"));
    if (text == null || text.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "text required");
    }
    List<Map<String, Object>> comments =
        t.getCommentsJson() == null ? new ArrayList<>() : new ArrayList<>(t.getCommentsJson());
    Map<String, Object> c = new LinkedHashMap<>();
    c.put("at", Instant.now().toString());
    c.put("by", blankToNull(str(body.get("by"))));
    c.put("text", text.trim());
    comments.add(c);
    t.setCommentsJson(comments);
    t.touch();
    return toMap(taskRepository.save(t));
  }

  @Transactional
  public Map<String, Object> logTime(Long id, Map<String, Object> body) {
    PracticeTaskEntity t = require(id);
    int minutes = intOr(body.get("minutes"), 0);
    if (minutes <= 0) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "minutes must be > 0");
    }
    t.setTimeMinutes(t.getTimeMinutes() + minutes);
    t.touch();
    return toMap(taskRepository.save(t));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeTaskEntity t = require(id);
    t.softDelete();
    taskRepository.save(t);
    return Map.of("id", id, "deleted", true);
  }

  private void applyMutable(PracticeTaskEntity t, Map<String, Object> body, boolean creating) {
    if (creating || body.containsKey("title")) {
      String title = str(body.get("title"));
      if (title != null && !title.isBlank()) {
        t.setTitle(title.trim());
      }
    }
    if (body.containsKey("status")) {
      t.setStatus(PracticeWorkflowStatuses.normalizeTask(str(body.get("status"))));
    } else if (creating) {
      t.setStatus("NEW");
    }
    if (body.containsKey("assigneeUserId")) {
      t.setAssigneeUserId(blankToNull(str(body.get("assigneeUserId"))));
    }
    if (body.containsKey("reviewerUserId")) {
      t.setReviewerUserId(blankToNull(str(body.get("reviewerUserId"))));
    }
    if (body.containsKey("dueDate")) {
      t.setDueDate(dateOrNull(body.get("dueDate")));
    }
    if (body.containsKey("notes")) {
      t.setNotes(blankToNull(str(body.get("notes"))));
    }
    if (body.containsKey("sortOrder") && body.get("sortOrder") != null) {
      t.setSortOrder(intOr(body.get("sortOrder"), 0));
    }
    if (body.containsKey("timeMinutes") && body.get("timeMinutes") != null) {
      t.setTimeMinutes(Math.max(0, intOr(body.get("timeMinutes"), 0)));
    }
    if (body.get("checklist") instanceof List<?> list) {
      t.setChecklistJson(copyListOfMaps(list));
    } else if (body.get("checklistJson") instanceof List<?> list) {
      t.setChecklistJson(copyListOfMaps(list));
    }
    if (body.get("attributes") instanceof Map<?, ?> attrs) {
      Map<String, Object> copy = new LinkedHashMap<>();
      attrs.forEach((k, v) -> copy.put(String.valueOf(k), v));
      t.setAttributes(copy);
    }
  }

  private PracticeTaskEntity require(Long id) {
    String tenantId = TenantIds.require();
    return taskRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
  }

  private PracticeAssignmentEntity requireAssignment(Long id) {
    String tenantId = TenantIds.require();
    return assignmentRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown assignmentId"));
  }

  static Map<String, Object> toMap(PracticeTaskEntity t) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", t.getId());
    m.put("assignmentId", t.getAssignmentId());
    m.put("accountId", t.getAccountId());
    m.put("title", t.getTitle());
    m.put("status", t.getStatus());
    m.put("assigneeUserId", t.getAssigneeUserId());
    m.put("reviewerUserId", t.getReviewerUserId());
    m.put("dueDate", t.getDueDate() == null ? null : t.getDueDate().toString());
    m.put("checklist", t.getChecklistJson());
    m.put("comments", t.getCommentsJson());
    m.put("timeMinutes", t.getTimeMinutes());
    m.put("sortOrder", t.getSortOrder());
    m.put("notes", t.getNotes());
    m.put("attributes", t.getAttributes());
    return m;
  }

  private static List<Map<String, Object>> copyListOfMaps(List<?> list) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object o : list) {
      if (o instanceof Map<?, ?> map) {
        Map<String, Object> copy = new LinkedHashMap<>();
        map.forEach((k, v) -> copy.put(String.valueOf(k), v));
        out.add(copy);
      }
    }
    return out;
  }

  private static Long requireLong(Object o, String field) {
    Long v = longOrNull(o);
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " required");
    }
    return v;
  }

  private static Long longOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    if (o instanceof Number n) {
      return n.longValue();
    }
    try {
      return Long.parseLong(String.valueOf(o).trim());
    } catch (Exception e) {
      return null;
    }
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static int intOr(Object o, int def) {
    if (o instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (Exception e) {
      return def;
    }
  }

  private static LocalDate dateOrNull(Object o) {
    if (o == null || String.valueOf(o).isBlank()) {
      return null;
    }
    return LocalDate.parse(String.valueOf(o).trim());
  }
}
