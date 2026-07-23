package com.medicalinsurance.center.controller;

import com.medicalinsurance.center.common.ApiResponse;
import com.medicalinsurance.center.common.AppException;
import com.medicalinsurance.center.security.JwtService;
import com.medicalinsurance.center.service.AiQuestionService;
import com.medicalinsurance.center.service.ClaimCalculator;
import com.medicalinsurance.center.store.ResourceMetadata;
import com.medicalinsurance.center.store.StoreService;
import jakarta.servlet.http.HttpServletRequest;
import java.text.Collator;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ApiController {
  private static final ZoneId APP_ZONE = ZoneId.of("Asia/Shanghai");
  private static final int CANCEL_LIMIT_DAYS = 30;
  private static final Map<String, List<String>> DEPARTMENT_RESOURCES = Map.of(
      "settlement", List.of("drugs", "diagnosisProjects", "serviceFacilities", "diseases", "institutions", "benefitParams", "people", "reimbursements"),
      "approval", List.of("institutions", "visitApprovals", "specialApprovals", "people"),
      "catalog", List.of("drugs", "diagnosisProjects", "serviceFacilities", "diseases", "institutions", "companies", "people")
  );

  private final StoreService storeService;
  private final JwtService jwtService;
  private final ClaimCalculator claimCalculator;
  private final AiQuestionService aiQuestionService;

  public ApiController(StoreService storeService, JwtService jwtService, ClaimCalculator claimCalculator, AiQuestionService aiQuestionService) {
    this.storeService = storeService;
    this.jwtService = jwtService;
    this.claimCalculator = claimCalculator;
    this.aiQuestionService = aiQuestionService;
  }

  @PostMapping("/auth/login")
  public ApiResponse<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
    Map<String, Object> store = storeService.readStore();
    String username = str(body.get("username"));
    String password = str(body.get("password"));
    for (Map<String, Object> user : StoreService.list(store, "users")) {
      if (Objects.equals(str(user.get("username")), username) && Objects.equals(str(user.get("password")), password)) {
        Map<String, Object> safeUser = new LinkedHashMap<>(user);
        safeUser.remove("password");
        String token = jwtService.sign(safeUser, Duration.ofHours(8));
        return ApiResponse.ok(new LinkedHashMap<>(Map.of("token", token, "user", safeUser)));
      }
    }
    throw new AppException(401, "账号或密码错误");
  }

  @GetMapping("/me")
  public ApiResponse<Object> me(HttpServletRequest request) {
    return ApiResponse.ok(request.getAttribute("user"));
  }

  @GetMapping("/dashboard")
  public ApiResponse<Map<String, Object>> dashboard() {
    Map<String, Object> store = storeService.readStore();
    List<Map<String, Object>> reimbursements = StoreService.list(store, "reimbursements");
    long settled = reimbursements.stream().filter(item -> "已结算".equals(str(item.get("status")))).count();
    Map<String, Object> dictionaries = asMap(store.get("dictionaries"));
    int dictionaryItems = dictionaries.values().stream()
        .mapToInt(value -> value instanceof List<?> list ? list.size() : 0)
        .sum();

    Map<String, Object> counts = new LinkedHashMap<>();
    counts.put("drugs", StoreService.list(store, "drugs").size());
    counts.put("diagnosisProjects", StoreService.list(store, "diagnosisProjects").size());
    counts.put("serviceFacilities", StoreService.list(store, "serviceFacilities").size());
    counts.put("diseases", StoreService.list(store, "diseases").size());
    counts.put("institutions", StoreService.list(store, "institutions").size());
    counts.put("people", StoreService.list(store, "people").size());
    counts.put("settled", settled);
    counts.put("pendingApprovals", pendingApprovals(store));
    counts.put("dictionaryTypes", dictionaries.size());
    counts.put("dictionaryItems", dictionaryItems);

    List<Map<String, Object>> recent = new ArrayList<>(reimbursements);
    Collections.reverse(recent);
    if (recent.size() > 8) recent = recent.subList(0, 8);

    Map<String, Object> data = new LinkedHashMap<>();
    data.put("counts", counts);
    data.put("yearTotalExpense", round(StoreService.list(store, "annualExpenses").stream().mapToDouble(row -> num(row.get("totalExpense"))).sum()));
    data.put("yearReimburseAmount", round(StoreService.list(store, "annualExpenses").stream().mapToDouble(row -> num(row.get("reimburseAmount"))).sum()));
    data.put("recentReimbursements", recent);
    return ApiResponse.ok(data);
  }

  @GetMapping("/dictionaries")
  public ApiResponse<Object> dictionaries() {
    return ApiResponse.ok(storeService.readStore().get("dictionaries"));
  }

  @GetMapping("/dictionaries/{type}")
  public ApiResponse<Object> dictionary(@PathVariable String type) {
    return ApiResponse.ok(asMap(storeService.readStore().get("dictionaries")).getOrDefault(type, List.of()));
  }

  @GetMapping("/schema")
  public ApiResponse<Object> schema() {
    return ApiResponse.ok(storeService.readStore().get("schema"));
  }

  @PostMapping("/import/sources")
  public ApiResponse<Map<String, Object>> importSources() {
    Map<String, Object> store = storeService.resetFromSeed();
    Map<String, Object> schema = asMap(store.get("schema"));
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("drugs", StoreService.list(store, "drugs").size());
    data.put("diagnosisProjects", StoreService.list(store, "diagnosisProjects").size());
    data.put("serviceFacilities", StoreService.list(store, "serviceFacilities").size());
    data.put("dictionaryTypes", asMap(store.get("dictionaries")).size());
    Object importedStrings = schema.get("importedStrings");
    data.put("docStrings", importedStrings instanceof List<?> list ? list.size() : 0);
    return ApiResponse.ok(data);
  }

  @PostMapping("/ai/ask")
  public ApiResponse<Map<String, Object>> askAi(@RequestBody Map<String, Object> body) {
    return ApiResponse.ok(aiQuestionService.answer(body == null ? Map.of() : body));
  }

  @GetMapping("/resources/{resource}")
  public ApiResponse<Map<String, Object>> listResource(
      @PathVariable String resource,
      @RequestParam Map<String, String> query
  ) {
    ResourceMetadata.Definition config = resourceConfig(resource);
    Map<String, Object> store = storeService.readStore();
    Collator collator = Collator.getInstance(Locale.CHINA);
    List<Map<String, Object>> items = StoreService.list(store, resource).stream()
        .filter(row -> matchesKeyword(row, config.searchFields(), query.get("keyword")))
        .filter(row -> matchesDepartment(row, resource, query.get("department")))
        .filter(row -> matchesWorkDate(row, query.get("workDate")))
        .sorted((a, b) -> collator.compare(str(a.get(config.idKey())), str(b.get(config.idKey()))))
        .toList();
    return ApiResponse.ok(paginate(items, query.get("page"), query.get("pageSize")));
  }

  @PostMapping("/resources/{resource}")
  public ApiResponse<Map<String, Object>> createResource(@PathVariable String resource, @RequestBody Map<String, Object> body) {
    ResourceMetadata.Definition config = resourceConfig(resource);
    Map<String, Object> item = normalizeResourceItem(resource, config, body);
    Map<String, Object> created = storeService.mutateStore(store -> {
      StoreService.list(store, resource).add(item);
      return item;
    });
    return ApiResponse.ok(created, "created");
  }

  @PostMapping("/resources/{resource}/batch")
  public ApiResponse<Map<String, Object>> batchCreateResource(@PathVariable String resource, @RequestBody Object body) {
    ResourceMetadata.Definition config = resourceConfig(resource);
    List<Map<String, Object>> sourceRows = extractRows(body);
    if (sourceRows.isEmpty()) throw new AppException(422, "请提供需要批量新增的数据");
    if (sourceRows.size() > 500) throw new AppException(422, "单次最多批量新增 500 条数据");

    List<Map<String, Object>> items = sourceRows.stream()
        .filter(Objects::nonNull)
        .map(row -> normalizeResourceItem(resource, config, row))
        .toList();
    if (items.isEmpty()) throw new AppException(422, "没有可新增的有效数据");

    List<Map<String, Object>> created = storeService.mutateStore(store -> {
      StoreService.list(store, resource).addAll(items);
      return items;
    });
    return ApiResponse.ok(new LinkedHashMap<>(Map.of("created", created.size(), "items", created)), "batch-created");
  }

  @PostMapping("/resources/{resource}/batch-delete")
  public ApiResponse<Map<String, Object>> batchDeleteResource(@PathVariable String resource, @RequestBody Object body) {
    ResourceMetadata.Definition config = resourceConfig(resource);
    List<String> ids = extractIds(body);
    if (ids.isEmpty()) throw new AppException(422, "请提供需要批量删除的记录");
    if (ids.size() > 500) throw new AppException(422, "单次最多批量删除 500 条数据");

    Integer deleted = storeService.mutateStore(store -> {
      List<Map<String, Object>> rows = StoreService.list(store, resource);
      int before = rows.size();
      rows.removeIf(row -> ids.contains(str(row.get(config.idKey()))));
      return before - rows.size();
    });
    return ApiResponse.ok(new LinkedHashMap<>(Map.of("deleted", deleted, "ids", ids)), "batch-deleted");
  }

  @PutMapping("/resources/{resource}/{id}")
  public ApiResponse<Map<String, Object>> updateResource(
      @PathVariable String resource,
      @PathVariable String id,
      @RequestBody Map<String, Object> body
  ) {
    ResourceMetadata.Definition config = resourceConfig(resource);
    Map<String, Object> updated = storeService.mutateStore(store -> {
      List<Map<String, Object>> rows = StoreService.list(store, resource);
      for (int index = 0; index < rows.size(); index++) {
        Map<String, Object> row = rows.get(index);
        if (Objects.equals(str(row.get(config.idKey())), id)) {
          Map<String, Object> next = new LinkedHashMap<>(row);
          next.putAll(body);
          next.put(config.idKey(), row.get(config.idKey()));
          rows.set(index, next);
          return next;
        }
      }
      throw new AppException(404, "记录不存在");
    });
    return ApiResponse.ok(updated);
  }

  @DeleteMapping("/resources/{resource}/{id}")
  public ApiResponse<Boolean> deleteResource(@PathVariable String resource, @PathVariable String id) {
    ResourceMetadata.Definition config = resourceConfig(resource);
    storeService.mutateStore(store -> {
      List<Map<String, Object>> rows = StoreService.list(store, resource);
      rows.removeIf(row -> Objects.equals(str(row.get(config.idKey())), id));
      return true;
    });
    return ApiResponse.ok(true);
  }

  @GetMapping("/catalog/search")
  public ApiResponse<Map<String, Object>> searchCatalog(@RequestParam Map<String, String> query) {
    String category = query.getOrDefault("category", "drug");
    String resource = switch (category) {
      case "diagnosis" -> "diagnosisProjects";
      case "service" -> "serviceFacilities";
      default -> "drugs";
    };
    ResourceMetadata.Definition config = resourceConfig(resource);
    List<Map<String, Object>> items = StoreService.list(storeService.readStore(), resource).stream()
        .filter(row -> matchesKeyword(row, config.searchFields(), query.get("keyword")))
        .toList();
    return ApiResponse.ok(paginate(items, "1", query.getOrDefault("pageSize", "20")));
  }

  @GetMapping("/people/search")
  public ApiResponse<Map<String, Object>> searchPeople(@RequestParam Map<String, String> query) {
    ResourceMetadata.Definition config = resourceConfig("people");
    List<Map<String, Object>> items = StoreService.list(storeService.readStore(), "people").stream()
        .filter(row -> matchesKeyword(row, config.searchFields(), query.get("keyword")))
        .toList();
    return ApiResponse.ok(paginate(items, "1", query.getOrDefault("pageSize", "20")));
  }

  @PostMapping("/reimbursements/pre-settle")
  public ApiResponse<Map<String, Object>> preSettle(@RequestBody Map<String, Object> body) {
    return ApiResponse.ok(claimCalculator.calculate(storeService.readStore(), body));
  }

  @PostMapping("/reimbursements/settle")
  public ApiResponse<Map<String, Object>> settle(@RequestBody Map<String, Object> body) {
    Map<String, Object> response = storeService.mutateStore(store -> {
      Map<String, Object> result = claimCalculator.calculate(store, body);
      Map<String, Object> person = asMap(result.get("person"));
      Map<String, Object> institution = asMap(result.get("institution"));
      Map<String, Object> admission = asMap(body.get("admission"));

      Map<String, Object> reimbursement = new LinkedHashMap<>();
      reimbursement.put("id", randomId(12));
      reimbursement.put("settlementNo", settlementNo());
      reimbursement.put("personId", person.get("personId"));
      reimbursement.put("personName", person.get("name"));
      reimbursement.put("institutionCode", institution.get("code"));
      reimbursement.put("institutionName", institution.get("name"));
      reimbursement.put("medicalType", result.get("medicalType"));
      reimbursement.put("visitNo", admission.get("visitNo"));
      reimbursement.put("admission", admission);
      reimbursement.put("settlementDate", today());
      reimbursement.put("status", "已结算");
      reimbursement.put("totalAmount", result.get("totalAmount"));
      reimbursement.put("reimburseAmount", result.get("reimburseAmount"));
      reimbursement.put("selfPayAmount", result.get("selfPayAmount"));
      reimbursement.put("result", result);
      reimbursement.put("details", result.get("details"));
      StoreService.list(store, "reimbursements").add(reimbursement);

      Map<String, Object> annual = ensureAnnual(store, str(person.get("personId")));
      annual.put("reimbursementCount", (int) num(annual.get("reimbursementCount")) + 1);
      annual.put("totalExpense", round(num(annual.get("totalExpense")) + num(result.get("totalAmount"))));
      annual.put("reimburseAmount", round(num(annual.get("reimburseAmount")) + num(result.get("reimburseAmount"))));
      annual.put("selfPayAmount", round(num(annual.get("selfPayAmount")) + num(result.get("selfPayAmount"))));

      Map<String, Object> storedPerson = findBy(StoreService.list(store, "people"), "personId", person.get("personId"));
      if (storedPerson != null) {
        storedPerson.put("yearReimbursementCount", annual.get("reimbursementCount"));
        storedPerson.put("yearTotalExpense", annual.get("totalExpense"));
        storedPerson.put("yearReimburseAmount", annual.get("reimburseAmount"));
        storedPerson.put("yearSelfPayAmount", annual.get("selfPayAmount"));
      }

      Map<String, Object> data = new LinkedHashMap<>();
      data.put("reimbursement", reimbursement);
      data.put("result", result);
      data.put("person", storedPerson == null ? person : storedPerson);
      return data;
    });
    return ApiResponse.ok(response);
  }

  @GetMapping("/reimbursements")
  public ApiResponse<Map<String, Object>> reimbursements(@RequestParam Map<String, String> query) {
    List<String> fields = List.of("settlementNo", "personId", "personName", "institutionName", "status");
    List<Map<String, Object>> items = StoreService.list(storeService.readStore(), "reimbursements").stream()
        .filter(row -> matchesKeyword(row, fields, query.get("keyword")))
        .filter(row -> matchesDepartment(row, "reimbursements", query.get("department")))
        .filter(row -> matchesWorkDate(row, query.get("workDate")))
        .sorted(Comparator.comparing(row -> str(row.get("settlementDate")), Comparator.reverseOrder()))
        .toList();
    return ApiResponse.ok(paginate(items, query.get("page"), query.getOrDefault("pageSize", "50")));
  }

  @PostMapping("/reimbursements/{id}/cancel")
  public ApiResponse<Map<String, Object>> cancelReimbursement(
      @PathVariable String id,
      @RequestBody(required = false) Map<String, Object> body
  ) {
    Map<String, Object> result = storeService.mutateStore(store -> {
      Map<String, Object> reimbursement = findBy(StoreService.list(store, "reimbursements"), "id", id);
      if (reimbursement == null) throw new AppException(404, "结算记录不存在");
      if (!"已结算".equals(str(reimbursement.get("status")))) throw new AppException(422, "只有已结算记录可以取消");
      ensureCancelable(reimbursement);

      reimbursement.put("status", "已取消");
      reimbursement.put("cancelledAt", Instant.now().toString());
      reimbursement.put("cancelReason", body == null ? "" : str(body.get("reason")).trim());

      Map<String, Object> reverse = new LinkedHashMap<>(reimbursement);
      reverse.put("id", randomId(12));
      reverse.put("settlementNo", str(reimbursement.get("settlementNo")) + "-NEG");
      reverse.put("status", "负记录");
      reverse.put("reverseOf", reimbursement.get("id"));
      reverse.put("cancelReason", reimbursement.get("cancelReason"));
      reverse.put("totalAmount", -Math.abs(num(reimbursement.get("totalAmount"))));
      reverse.put("reimburseAmount", -Math.abs(num(reimbursement.get("reimburseAmount"))));
      reverse.put("selfPayAmount", -Math.abs(num(reimbursement.get("selfPayAmount"))));
      StoreService.list(store, "reimbursements").add(reverse);

      Map<String, Object> annual = findAnnual(store, str(reimbursement.get("personId")));
      if (annual != null) {
        annual.put("reimbursementCount", Math.max(0, (int) num(annual.get("reimbursementCount")) - 1));
        annual.put("totalExpense", round(Math.max(0, num(annual.get("totalExpense")) - num(reimbursement.get("totalAmount")))));
        annual.put("reimburseAmount", round(Math.max(0, num(annual.get("reimburseAmount")) - num(reimbursement.get("reimburseAmount")))));
        annual.put("selfPayAmount", round(Math.max(0, num(annual.get("selfPayAmount")) - num(reimbursement.get("selfPayAmount")))));
      }
      Map<String, Object> person = findBy(StoreService.list(store, "people"), "personId", reimbursement.get("personId"));
      if (person != null && annual != null) {
        person.put("yearReimbursementCount", annual.get("reimbursementCount"));
        person.put("yearTotalExpense", annual.get("totalExpense"));
        person.put("yearReimburseAmount", annual.get("reimburseAmount"));
        person.put("yearSelfPayAmount", annual.get("selfPayAmount"));
      }

      Map<String, Object> data = new LinkedHashMap<>();
      data.put("reimbursement", reimbursement);
      data.put("reverse", reverse);
      data.put("annual", annual);
      data.put("person", person);
      return data;
    });
    return ApiResponse.ok(result);
  }

  @GetMapping("/queries/person-expenses/{personId}")
  public ApiResponse<Map<String, Object>> personExpenses(@PathVariable String personId) {
    Map<String, Object> store = storeService.readStore();
    Map<String, Object> person = findBy(StoreService.list(store, "people"), "personId", personId);
    Map<String, Object> annual = findAnnual(store, personId);
    List<Map<String, Object>> reimbursements = StoreService.list(store, "reimbursements").stream()
        .filter(item -> Objects.equals(str(item.get("personId")), personId))
        .toList();
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("person", person);
    data.put("annual", annual);
    data.put("reimbursements", reimbursements);
    return ApiResponse.ok(data);
  }

  private ResourceMetadata.Definition resourceConfig(String resource) {
    return ResourceMetadata.definition(resource).orElseThrow(() -> new AppException(404, "未知资源类型"));
  }

  private void ensureCancelable(Map<String, Object> reimbursement) {
    LocalDate settlementDate = parseDate(reimbursement.get("settlementDate"), null);
    if (settlementDate == null) return;
    long days = java.time.temporal.ChronoUnit.DAYS.between(settlementDate, LocalDate.now(APP_ZONE));
    if (days > CANCEL_LIMIT_DAYS) {
      throw new AppException(422, "该结算记录已超过 " + CANCEL_LIMIT_DAYS + " 天取消期限");
    }
  }

  private boolean matchesKeyword(Map<String, Object> row, List<String> fields, String keyword) {
    if (keyword == null || keyword.isBlank()) return true;
    String lower = keyword.toLowerCase(Locale.ROOT);
    return fields.stream().anyMatch(field -> str(row.get(field)).toLowerCase(Locale.ROOT).contains(lower));
  }

  private boolean matchesDepartment(Map<String, Object> row, String resource, String department) {
    if (department == null || department.isBlank()) return true;
    if (!str(row.get("department")).isBlank()) return Objects.equals(str(row.get("department")), department);
    return DEPARTMENT_RESOURCES.getOrDefault(department, List.of()).contains(resource);
  }

  private boolean matchesWorkDate(Map<String, Object> row, String workDate) {
    LocalDate target = parseDate(workDate, null);
    if (target == null) return true;

    if (!str(row.get("startDate")).isBlank() || !str(row.get("endDate")).isBlank()) {
      LocalDate start = parseDate(row.get("startDate"), LocalDate.MIN);
      LocalDate end = parseDate(row.get("endDate"), LocalDate.MAX);
      return !target.isBefore(start) && !target.isAfter(end);
    }

    List<String> exactFields = List.of("approvalDate", "settlementDate", "admissionDate", "dischargeDate", "birthDate");
    List<String> values = exactFields.stream().map(field -> str(row.get(field))).filter(value -> !value.isBlank()).toList();
    if (values.isEmpty()) return true;
    return values.stream().anyMatch(value -> value.length() >= 10 && value.substring(0, 10).equals(workDate));
  }

  private Map<String, Object> paginate(List<Map<String, Object>> items, Object pageValue, Object pageSizeValue) {
    int page = Math.max(1, (int) num(pageValue == null ? 1 : pageValue));
    int pageSize = Math.max(1, Math.min(200, (int) num(pageSizeValue == null ? 20 : pageSizeValue)));
    int start = Math.min(items.size(), (page - 1) * pageSize);
    int end = Math.min(items.size(), start + pageSize);
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("total", items.size());
    data.put("page", page);
    data.put("pageSize", pageSize);
    data.put("items", new ArrayList<>(items.subList(start, end)));
    return data;
  }

  private Map<String, Object> normalizeResourceItem(String resource, ResourceMetadata.Definition config, Map<String, Object> data) {
    Map<String, Object> item = new LinkedHashMap<>(data);
    if (str(item.get(config.idKey())).isBlank()) item.put(config.idKey(), resource + "-" + randomId(8));
    return item;
  }

  private List<Map<String, Object>> extractRows(Object body) {
    if (body instanceof List<?>) return asList(body);
    Map<String, Object> map = asMap(body);
    return asList(map.get("items"));
  }

  private List<String> extractIds(Object body) {
    Object source = body instanceof List<?> ? body : asMap(body).get("ids");
    if (!(source instanceof List<?> list)) return new ArrayList<>();
    List<String> ids = new ArrayList<>();
    for (Object item : list) {
      String id = str(item).trim();
      if (!id.isBlank() && !ids.contains(id)) ids.add(id);
    }
    return ids;
  }

  private int pendingApprovals(Map<String, Object> store) {
    long visit = StoreService.list(store, "visitApprovals").stream().filter(item -> "待审批".equals(str(item.get("status")))).count();
    long special = StoreService.list(store, "specialApprovals").stream().filter(item -> "待审批".equals(str(item.get("status")))).count();
    return (int) (visit + special);
  }

  private Map<String, Object> ensureAnnual(Map<String, Object> store, String personId) {
    Map<String, Object> annual = findAnnual(store, personId);
    if (annual != null) return annual;
    annual = new LinkedHashMap<>();
    annual.put("personId", personId);
    annual.put("year", claimCalculator.currentYear());
    annual.put("reimbursementCount", 0);
    annual.put("totalExpense", 0);
    annual.put("reimburseAmount", 0);
    annual.put("selfPayAmount", 0);
    StoreService.list(store, "annualExpenses").add(annual);
    return annual;
  }

  private Map<String, Object> findAnnual(Map<String, Object> store, String personId) {
    int year = claimCalculator.currentYear();
    for (Map<String, Object> row : StoreService.list(store, "annualExpenses")) {
      if (Objects.equals(str(row.get("personId")), personId) && (int) num(row.get("year")) == year) return row;
    }
    return null;
  }

  private Map<String, Object> findBy(List<Map<String, Object>> rows, String field, Object value) {
    String target = str(value);
    for (Map<String, Object> row : rows) {
      if (Objects.equals(str(row.get(field)), target)) return row;
    }
    return null;
  }

  @SuppressWarnings("unchecked")
  private Map<String, Object> asMap(Object value) {
    if (value instanceof Map<?, ?> map) {
      Map<String, Object> result = new LinkedHashMap<>();
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        result.put(String.valueOf(entry.getKey()), entry.getValue());
      }
      return result;
    }
    return new LinkedHashMap<>();
  }

  @SuppressWarnings("unchecked")
  private List<Map<String, Object>> asList(Object value) {
    if (!(value instanceof List<?> source)) return new ArrayList<>();
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Object item : source) {
      if (item instanceof Map<?, ?>) rows.add((Map<String, Object>) item);
    }
    return rows;
  }

  private LocalDate parseDate(Object value, LocalDate fallback) {
    String text = str(value);
    if (text.isBlank()) return fallback;
    try {
      return LocalDate.parse(text.length() >= 10 ? text.substring(0, 10) : text);
    } catch (Exception error) {
      return fallback;
    }
  }

  private String today() {
    return LocalDate.now(APP_ZONE).toString();
  }

  private String settlementNo() {
    String ymd = LocalDate.now(APP_ZONE).format(DateTimeFormatter.BASIC_ISO_DATE);
    int suffix = ThreadLocalRandom.current().nextInt(100, 1000);
    return "JS" + ymd + suffix;
  }

  private String randomId(int length) {
    String value = UUID.randomUUID().toString().replace("-", "");
    return value.substring(0, Math.min(length, value.length()));
  }

  private String str(Object value) {
    return Objects.toString(value, "");
  }

  private double num(Object value) {
    if (value instanceof Number number) return number.doubleValue();
    try {
      String text = str(value).trim();
      return text.isBlank() ? 0 : Double.parseDouble(text);
    } catch (Exception error) {
      return 0;
    }
  }

  private double round(double value) {
    return Math.round(value * 100.0) / 100.0;
  }
}
