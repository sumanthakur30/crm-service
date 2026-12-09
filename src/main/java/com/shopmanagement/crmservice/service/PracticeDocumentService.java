package com.shopmanagement.crmservice.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.shopmanagement.crmservice.persistence.entity.CrmAttachmentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentCategoryEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentFolderEntity;
import com.shopmanagement.crmservice.persistence.entity.PracticeDocumentVersionEntity;
import com.shopmanagement.crmservice.persistence.repo.CrmAccountRepository;
import com.shopmanagement.crmservice.persistence.repo.CrmAttachmentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentCategoryRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentFolderRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentRepository;
import com.shopmanagement.crmservice.persistence.repo.PracticeDocumentVersionRepository;
import com.shopmanagement.crmservice.practice.PracticeDocStatuses;
import com.shopmanagement.crmservice.support.TenantIds;

/**
 * Practice document vault: categories, FY folders, versioned private storage, CRM attachment link.
 * Downloads only via authenticated API — storage_key is never a public URL.
 */
@Service
public class PracticeDocumentService {

  private static final int MAX_BYTES = 5 * 1024 * 1024;

  private static final List<String[]> DEFAULT_CATEGORIES =
      List.of(
          new String[] {"KYC", "KYC / Identity", "PAN, Aadhaar, incorporation"},
          new String[] {"GST_RETURNS", "GST Returns", "GSTR and related workings"},
          new String[] {"ITR", "Income Tax", "ITR, Form 16, computation"},
          new String[] {"ROC_MCA", "ROC / MCA", "AOC-4, MGT-7, filings"},
          new String[] {"AUDIT", "Audit", "Working papers and reports"},
          new String[] {"BANK", "Bank / Books", "Statements and ledgers"},
          new String[] {"ENGAGEMENT", "Engagement", "Letters and proposals"},
          new String[] {"OTHER", "Other", "General client documents"});

  private final PracticeDocumentCategoryRepository categoryRepository;
  private final PracticeDocumentFolderRepository folderRepository;
  private final PracticeDocumentRepository documentRepository;
  private final PracticeDocumentVersionRepository versionRepository;
  private final CrmAccountRepository accountRepository;
  private final CrmAttachmentRepository attachmentRepository;
  private final PracticeDocumentRequestService documentRequestService;

  public PracticeDocumentService(
      PracticeDocumentCategoryRepository categoryRepository,
      PracticeDocumentFolderRepository folderRepository,
      PracticeDocumentRepository documentRepository,
      PracticeDocumentVersionRepository versionRepository,
      CrmAccountRepository accountRepository,
      CrmAttachmentRepository attachmentRepository,
      PracticeDocumentRequestService documentRequestService) {
    this.categoryRepository = categoryRepository;
    this.folderRepository = folderRepository;
    this.documentRepository = documentRepository;
    this.versionRepository = versionRepository;
    this.accountRepository = accountRepository;
    this.attachmentRepository = attachmentRepository;
    this.documentRequestService = documentRequestService;
  }

  // —— Categories ——

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listCategories(Boolean activeOnly) {
    String tenantId = TenantIds.require();
    List<PracticeDocumentCategoryEntity> rows =
        Boolean.TRUE.equals(activeOnly)
            ? categoryRepository.findByTenantIdAndActiveTrueAndDeletedAtIsNullOrderBySortOrderAscNameAsc(
                tenantId)
            : categoryRepository.findByTenantIdAndDeletedAtIsNullOrderBySortOrderAscNameAsc(tenantId);
    return rows.stream().map(PracticeDocumentService::categoryToMap).toList();
  }

  @Transactional
  public Map<String, Object> createCategory(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    String code = reqUpper(body, "code");
    String name = req(body, "name");
    if (categoryRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, code).isPresent()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Category code already exists");
    }
    PracticeDocumentCategoryEntity c = new PracticeDocumentCategoryEntity();
    c.setTenantId(tenantId);
    c.setCode(code);
    c.setName(name);
    c.setDescription(blankToNull(str(body.get("description"))));
    c.setSortOrder(intOr(body.get("sortOrder"), 0));
    c.setActive(body.get("active") == null || boolOr(body.get("active"), true));
    return categoryToMap(categoryRepository.save(c));
  }

  @Transactional
  public List<Map<String, Object>> seedCategories() {
    String tenantId = TenantIds.require();
    int sort = 10;
    for (String[] row : DEFAULT_CATEGORIES) {
      if (categoryRepository.findByTenantIdAndCodeAndDeletedAtIsNull(tenantId, row[0]).isEmpty()) {
        PracticeDocumentCategoryEntity c = new PracticeDocumentCategoryEntity();
        c.setTenantId(tenantId);
        c.setCode(row[0]);
        c.setName(row[1]);
        c.setDescription(row[2]);
        c.setSortOrder(sort);
        c.setActive(true);
        categoryRepository.save(c);
      }
      sort += 10;
    }
    return listCategories(null);
  }

  // —— Folders ——

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listFolders(Long accountId, String fiscalYear) {
    String tenantId = TenantIds.require();
    ensureAccount(accountId);
    List<PracticeDocumentFolderEntity> rows;
    if (fiscalYear != null && !fiscalYear.isBlank()) {
      rows =
          folderRepository.findByTenantIdAndAccountIdAndFiscalYearAndDeletedAtIsNullOrderByNameAsc(
              tenantId, accountId, fiscalYear.trim());
    } else {
      rows =
          folderRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByFiscalYearDescNameAsc(
              tenantId, accountId);
    }
    return rows.stream().map(PracticeDocumentService::folderToMap).toList();
  }

  @Transactional
  public Map<String, Object> createFolder(Map<String, Object> body) {
    String tenantId = TenantIds.require();
    Long accountId = requireLong(body.get("accountId"), "accountId");
    ensureAccount(accountId);
    String fiscalYear = blankToNull(str(body.get("fiscalYear")));
    if (fiscalYear == null) {
      fiscalYear = currentIndiaFy();
    }
    String name = req(body, "name");
    if (folderRepository
        .findByTenantIdAndAccountIdAndFiscalYearAndNameAndDeletedAtIsNull(
            tenantId, accountId, fiscalYear, name)
        .isPresent()) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Folder already exists for FY");
    }
    PracticeDocumentFolderEntity f = new PracticeDocumentFolderEntity();
    f.setTenantId(tenantId);
    f.setAccountId(accountId);
    f.setFiscalYear(fiscalYear);
    f.setName(name);
    Long categoryId = longOrNull(body.get("categoryId"));
    if (categoryId != null) {
      ensureCategory(categoryId);
      f.setCategoryId(categoryId);
    }
    Long parentId = longOrNull(body.get("parentFolderId"));
    if (parentId != null) {
      ensureFolder(parentId, accountId);
      f.setParentFolderId(parentId);
    }
    f.setNotes(blankToNull(str(body.get("notes"))));
    return folderToMap(folderRepository.save(f));
  }

  @Transactional
  public Map<String, Object> ensureFyFolders(Long accountId, String fiscalYear) {
    ensureAccount(accountId);
    String fy = fiscalYear == null || fiscalYear.isBlank() ? currentIndiaFy() : fiscalYear.trim();
    for (String name : List.of("General", "GST", "Income Tax", "ROC", "Audit")) {
      createFolderIfAbsent(accountId, fy, name);
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("accountId", accountId);
    out.put("fiscalYear", fy);
    out.put("folders", listFolders(accountId, fy));
    return out;
  }

  // —— Documents ——

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listDocuments(Long accountId, Long folderId, Long requestId) {
    String tenantId = TenantIds.require();
    if (requestId != null) {
      return documentRepository
          .findByTenantIdAndDocumentRequestIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, requestId)
          .stream()
          .map(PracticeDocumentService::documentToMap)
          .toList();
    }
    if (accountId == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountId required");
    }
    ensureAccount(accountId);
    List<PracticeDocumentEntity> rows;
    if (folderId != null) {
      rows =
          documentRepository.findByTenantIdAndAccountIdAndFolderIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId, folderId);
    } else {
      rows =
          documentRepository.findByTenantIdAndAccountIdAndDeletedAtIsNullOrderByUpdatedAtDesc(
              tenantId, accountId);
    }
    return rows.stream().map(PracticeDocumentService::documentToMap).toList();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> getDocument(Long id) {
    return documentToMap(requireDocument(id));
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listVersions(Long documentId) {
    String tenantId = TenantIds.require();
    requireDocument(documentId);
    return versionRepository.findByTenantIdAndDocumentIdOrderByVersionNoDesc(tenantId, documentId)
        .stream()
        .map(PracticeDocumentService::versionMetaToMap)
        .toList();
  }

  @Transactional
  public Map<String, Object> uploadJson(Map<String, Object> body) {
    byte[] content = null;
    String b64 = blankToNull(str(body.get("contentBase64")));
    if (b64 != null) {
      try {
        content = Base64.getDecoder().decode(b64);
      } catch (IllegalArgumentException e) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid contentBase64");
      }
    }
    String text = blankToNull(str(body.get("textContent")));
    if (content == null && text != null) {
      content = text.getBytes(StandardCharsets.UTF_8);
      if (body.get("contentType") == null) {
        body = new LinkedHashMap<>(body);
        body.put("contentType", "text/plain");
      }
    }
    return saveUpload(body, content, blankToNull(str(body.get("uploadedBy"))), blankToNull(str(body.get("changeNote"))));
  }

  @Transactional
  public Map<String, Object> uploadMultipart(
      Long accountId,
      MultipartFile file,
      Long folderId,
      Long categoryId,
      String title,
      Long taskId,
      Long assignmentId,
      Long complianceItemId,
      Long documentRequestId,
      Long documentId,
      String uploadedBy,
      String changeNote,
      String fiscalYear) {
    if (file == null || file.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "file required");
    }
    byte[] content;
    try {
      content = file.getBytes();
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unable to read file");
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("accountId", accountId);
    body.put("folderId", folderId);
    body.put("categoryId", categoryId);
    body.put("title", title == null || title.isBlank() ? file.getOriginalFilename() : title);
    body.put("fileName", file.getOriginalFilename());
    body.put("contentType", file.getContentType());
    body.put("taskId", taskId);
    body.put("assignmentId", assignmentId);
    body.put("complianceItemId", complianceItemId);
    body.put("documentRequestId", documentRequestId);
    body.put("documentId", documentId);
    body.put("fiscalYear", fiscalYear);
    return saveUpload(body, content, uploadedBy, changeNote);
  }

  @Transactional(readOnly = true)
  public byte[] downloadContent(Long documentId, Integer versionNo) {
    String tenantId = TenantIds.require();
    PracticeDocumentEntity doc = requireDocument(documentId);
    int ver = versionNo == null ? doc.getCurrentVersion() : versionNo;
    PracticeDocumentVersionEntity v =
        versionRepository
            .findByTenantIdAndDocumentIdAndVersionNo(tenantId, documentId, ver)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version not found"));
    if (v.getContent() == null || v.getContent().length == 0) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No content stored for this version");
    }
    return v.getContent();
  }

  @Transactional(readOnly = true)
  public Map<String, Object> downloadMeta(Long documentId, Integer versionNo) {
    String tenantId = TenantIds.require();
    PracticeDocumentEntity doc = requireDocument(documentId);
    int ver = versionNo == null ? doc.getCurrentVersion() : versionNo;
    PracticeDocumentVersionEntity v =
        versionRepository
            .findByTenantIdAndDocumentIdAndVersionNo(tenantId, documentId, ver)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Version not found"));
    Map<String, Object> m = versionMetaToMap(v);
    m.put("accountId", doc.getAccountId());
    m.put("title", doc.getTitle());
    m.put("downloadPath", "/api/v1/crm/practice/documents/" + documentId + "/download?version=" + ver);
    m.put("previewPath", "/api/v1/crm/practice/documents/" + documentId + "/preview?version=" + ver);
    m.put("publicUrl", null);
    m.put("access", "authenticated");
    return m;
  }

  @Transactional
  public Map<String, Object> updateDocument(Long id, Map<String, Object> body) {
    PracticeDocumentEntity doc = requireDocument(id);
    if (body.containsKey("title")) {
      String title = blankToNull(str(body.get("title")));
      if (title != null) {
        doc.setTitle(title);
      }
    }
    if (body.containsKey("folderId")) {
      Long folderId = longOrNull(body.get("folderId"));
      if (folderId != null) {
        ensureFolder(folderId, doc.getAccountId());
      }
      doc.setFolderId(folderId);
    }
    if (body.containsKey("categoryId")) {
      Long categoryId = longOrNull(body.get("categoryId"));
      if (categoryId != null) {
        ensureCategory(categoryId);
      }
      doc.setCategoryId(categoryId);
    }
    if (body.containsKey("status")) {
      doc.setStatus(PracticeDocStatuses.normalizeDocument(str(body.get("status"))));
    }
    if (body.containsKey("taskId")) {
      doc.setTaskId(longOrNull(body.get("taskId")));
    }
    if (body.containsKey("assignmentId")) {
      doc.setAssignmentId(longOrNull(body.get("assignmentId")));
    }
    if (body.containsKey("complianceItemId")) {
      doc.setComplianceItemId(longOrNull(body.get("complianceItemId")));
    }
    if (body.containsKey("documentRequestId")) {
      doc.setDocumentRequestId(longOrNull(body.get("documentRequestId")));
    }
    if (body.containsKey("notes")) {
      doc.setNotes(blankToNull(str(body.get("notes"))));
    }
    doc.touch();
    return documentToMap(documentRepository.save(doc));
  }

  @Transactional
  public Map<String, Object> softDelete(Long id) {
    PracticeDocumentEntity doc = requireDocument(id);
    doc.softDelete();
    return documentToMap(documentRepository.save(doc));
  }

  private Map<String, Object> saveUpload(
      Map<String, Object> body, byte[] content, String uploadedBy, String changeNote) {
    if (content != null && content.length > MAX_BYTES) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "File exceeds " + MAX_BYTES + " bytes");
    }
    String tenantId = TenantIds.require();
    Long existingId = longOrNull(body.get("documentId"));
    PracticeDocumentEntity doc;
    int nextVersion;
    if (existingId != null) {
      doc = requireDocument(existingId);
      nextVersion = doc.getCurrentVersion() + 1;
    } else {
      Long accountId = requireLong(body.get("accountId"), "accountId");
      ensureAccount(accountId);
      String fileName = blankToNull(str(body.get("fileName")));
      if (fileName == null) {
        fileName = "document.bin";
      }
      String title = blankToNull(str(body.get("title")));
      if (title == null) {
        title = fileName;
      }
      Long folderId = longOrNull(body.get("folderId"));
      if (folderId == null) {
        String fy =
            blankToNull(str(body.get("fiscalYear"))) == null
                ? currentIndiaFy()
                : blankToNull(str(body.get("fiscalYear")));
        folderId = createFolderIfAbsent(accountId, fy, "General").getId();
      } else {
        ensureFolder(folderId, accountId);
      }
      Long categoryId = longOrNull(body.get("categoryId"));
      if (categoryId != null) {
        ensureCategory(categoryId);
      }
      doc = new PracticeDocumentEntity();
      doc.setTenantId(tenantId);
      doc.setAccountId(accountId);
      doc.setFolderId(folderId);
      doc.setCategoryId(categoryId);
      doc.setTitle(title);
      doc.setFileName(fileName);
      doc.setContentType(blankToNull(str(body.get("contentType"))));
      doc.setStatus("ACTIVE");
      doc.setTaskId(longOrNull(body.get("taskId")));
      doc.setAssignmentId(longOrNull(body.get("assignmentId")));
      doc.setComplianceItemId(longOrNull(body.get("complianceItemId")));
      doc.setDocumentRequestId(longOrNull(body.get("documentRequestId")));
      doc.setNotes(blankToNull(str(body.get("notes"))));
      doc.setStorageKey("pending");
      doc.setCurrentVersion(0);
      doc = documentRepository.save(doc);
      nextVersion = 1;
    }

    String fileName =
        blankToNull(str(body.get("fileName"))) == null ? doc.getFileName() : blankToNull(str(body.get("fileName")));
    String contentType =
        blankToNull(str(body.get("contentType"))) == null
            ? doc.getContentType()
            : blankToNull(str(body.get("contentType")));
    String storageKey = "vault://" + tenantId + "/docs/" + doc.getId() + "/v" + nextVersion;

    PracticeDocumentVersionEntity version = new PracticeDocumentVersionEntity();
    version.setTenantId(tenantId);
    version.setDocumentId(doc.getId());
    version.setVersionNo(nextVersion);
    version.setFileName(fileName);
    version.setContentType(contentType);
    version.setSizeBytes(content == null ? 0L : (long) content.length);
    version.setStorageKey(storageKey);
    version.setContent(content);
    version.setUploadedBy(uploadedBy);
    version.setChangeNote(changeNote);
    versionRepository.save(version);

    doc.setFileName(fileName);
    doc.setContentType(contentType);
    doc.setSizeBytes(version.getSizeBytes());
    doc.setCurrentVersion(nextVersion);
    doc.setStorageKey(storageKey);
    if (body.containsKey("documentRequestId") && existingId == null) {
      doc.setDocumentRequestId(longOrNull(body.get("documentRequestId")));
    }
    doc.touch();

    // Link CRM attachment metadata (private vault key — not a public URL).
    if (doc.getCrmAttachmentId() == null) {
      CrmAttachmentEntity att = new CrmAttachmentEntity();
      att.setTenantId(tenantId);
      att.setObjectType("ACCOUNT");
      att.setObjectId(doc.getAccountId());
      att.setFileName(fileName);
      att.setContentType(contentType);
      att.setStorageUrl(storageKey);
      att.setSizeBytes(version.getSizeBytes());
      att.setNote("practice-document:" + doc.getId());
      att = attachmentRepository.save(att);
      doc.setCrmAttachmentId(att.getId());
    } else {
      attachmentRepository
          .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, doc.getCrmAttachmentId())
          .ifPresent(
              att -> {
                att.setFileName(fileName);
                att.setContentType(contentType);
                att.setStorageUrl(storageKey);
                att.setSizeBytes(version.getSizeBytes());
                att.touch();
                attachmentRepository.save(att);
              });
    }

    doc = documentRepository.save(doc);
    if (doc.getDocumentRequestId() != null) {
      documentRequestService.recordReceived(doc.getDocumentRequestId());
    }
    Map<String, Object> out = documentToMap(doc);
    out.put("version", versionMetaToMap(version));
    out.put("hasContent", content != null && content.length > 0);
    return out;
  }

  private PracticeDocumentFolderEntity createFolderIfAbsent(
      Long accountId, String fiscalYear, String name) {
    String tenantId = TenantIds.require();
    return folderRepository
        .findByTenantIdAndAccountIdAndFiscalYearAndNameAndDeletedAtIsNull(
            tenantId, accountId, fiscalYear, name)
        .orElseGet(
            () -> {
              PracticeDocumentFolderEntity f = new PracticeDocumentFolderEntity();
              f.setTenantId(tenantId);
              f.setAccountId(accountId);
              f.setFiscalYear(fiscalYear);
              f.setName(name);
              return folderRepository.save(f);
            });
  }

  private PracticeDocumentEntity requireDocument(Long id) {
    String tenantId = TenantIds.require();
    return documentRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
  }

  private void ensureAccount(Long accountId) {
    String tenantId = TenantIds.require();
    accountRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, accountId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown accountId"));
  }

  private void ensureCategory(Long categoryId) {
    String tenantId = TenantIds.require();
    categoryRepository
        .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, categoryId)
        .orElseThrow(
            () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown categoryId"));
  }

  private void ensureFolder(Long folderId, Long accountId) {
    String tenantId = TenantIds.require();
    PracticeDocumentFolderEntity f =
        folderRepository
            .findByTenantIdAndIdAndDeletedAtIsNull(tenantId, folderId)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown folderId"));
    if (!f.getAccountId().equals(accountId)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "folderId not for this account");
    }
  }

  /** India FY label Apr–Mar, e.g. 2026-04 → 2026-27. */
  static String currentIndiaFy() {
    LocalDate today = LocalDate.now();
    int startYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
    int endTwo = (startYear + 1) % 100;
    return startYear + "-" + String.format(Locale.ROOT, "%02d", endTwo);
  }

  static Map<String, Object> categoryToMap(PracticeDocumentCategoryEntity c) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", c.getId());
    m.put("code", c.getCode());
    m.put("name", c.getName());
    m.put("description", c.getDescription());
    m.put("sortOrder", c.getSortOrder());
    m.put("active", c.isActive());
    return m;
  }

  static Map<String, Object> folderToMap(PracticeDocumentFolderEntity f) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", f.getId());
    m.put("accountId", f.getAccountId());
    m.put("fiscalYear", f.getFiscalYear());
    m.put("name", f.getName());
    m.put("categoryId", f.getCategoryId());
    m.put("parentFolderId", f.getParentFolderId());
    m.put("notes", f.getNotes());
    return m;
  }

  static Map<String, Object> documentToMap(PracticeDocumentEntity d) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", d.getId());
    m.put("accountId", d.getAccountId());
    m.put("folderId", d.getFolderId());
    m.put("categoryId", d.getCategoryId());
    m.put("title", d.getTitle());
    m.put("fileName", d.getFileName());
    m.put("contentType", d.getContentType());
    m.put("sizeBytes", d.getSizeBytes());
    m.put("currentVersion", d.getCurrentVersion());
    m.put("status", d.getStatus());
    m.put("storageKey", d.getStorageKey());
    m.put("crmAttachmentId", d.getCrmAttachmentId());
    m.put("taskId", d.getTaskId());
    m.put("assignmentId", d.getAssignmentId());
    m.put("complianceItemId", d.getComplianceItemId());
    m.put("documentRequestId", d.getDocumentRequestId());
    m.put("notes", d.getNotes());
    m.put("downloadPath", "/api/v1/crm/practice/documents/" + d.getId() + "/download");
    m.put("previewPath", "/api/v1/crm/practice/documents/" + d.getId() + "/preview");
    m.put("publicUrl", null);
    return m;
  }

  static Map<String, Object> versionMetaToMap(PracticeDocumentVersionEntity v) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", v.getId());
    m.put("documentId", v.getDocumentId());
    m.put("versionNo", v.getVersionNo());
    m.put("fileName", v.getFileName());
    m.put("contentType", v.getContentType());
    m.put("sizeBytes", v.getSizeBytes());
    m.put("storageKey", v.getStorageKey());
    m.put("uploadedBy", v.getUploadedBy());
    m.put("changeNote", v.getChangeNote());
    m.put("createdAt", v.getCreatedAt() == null ? null : v.getCreatedAt().toString());
    m.put("hasContent", v.getContent() != null && v.getContent().length > 0);
    return m;
  }

  private static String req(Map<String, Object> body, String key) {
    String v = blankToNull(str(body.get(key)));
    if (v == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, key + " required");
    }
    return v;
  }

  private static String reqUpper(Map<String, Object> body, String key) {
    return req(body, key).toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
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

  private static int intOr(Object o, int def) {
    if (o == null || String.valueOf(o).isBlank()) {
      return def;
    }
    if (o instanceof Number n) {
      return n.intValue();
    }
    try {
      return Integer.parseInt(String.valueOf(o).trim());
    } catch (Exception e) {
      return def;
    }
  }

  private static boolean boolOr(Object o, boolean def) {
    if (o == null) {
      return def;
    }
    if (o instanceof Boolean b) {
      return b;
    }
    return Boolean.parseBoolean(String.valueOf(o));
  }

  private static String str(Object o) {
    return o == null ? null : String.valueOf(o);
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
