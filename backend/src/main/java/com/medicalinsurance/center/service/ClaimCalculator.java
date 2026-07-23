package com.medicalinsurance.center.service;

import com.medicalinsurance.center.common.AppException;
import com.medicalinsurance.center.store.StoreService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.Year;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public class ClaimCalculator {
  private static final ZoneId APP_ZONE = ZoneId.of("Asia/Shanghai");

  public Map<String, Object> calculate(Map<String, Object> store, Map<String, Object> payload) {
    String personId = str(payload.get("personId"));
    Map<String, Object> admission = asMap(payload.get("admission"));
    List<Map<String, Object>> prescriptions = asList(payload.get("prescriptions"));

    Map<String, Object> person = findBy(StoreService.list(store, "people"), "personId", personId);
    if (person == null) throw new AppException(422, "未找到参保人员");

    Map<String, Object> institution = findBy(StoreService.list(store, "institutions"), "code", admission.get("institutionCode"));
    if (institution == null) throw new AppException(422, "未找到定点医疗机构");

    Map<String, Object> disease = findBy(StoreService.list(store, "diseases"), "code", admission.get("diseaseCode"));
    if (disease == null) throw new AppException(422, "未找到病种信息");
    if ("不可报销".equals(str(disease.get("reimbursableFlag")))) throw new AppException(422, "该病种不可报销");

    if (!str(person.get("defaultInstitutionCode")).isBlank()
        && !Objects.equals(str(person.get("defaultInstitutionCode")), str(institution.get("code")))
        && !hasVisitApproval(store, str(person.get("personId")), str(institution.get("code")), admission.get("admissionDate"))) {
      throw new AppException(422, "非指定定点医疗机构，且未找到有效就诊机构审批");
    }

    List<Map<String, Object>> details = new ArrayList<>();
    for (Map<String, Object> item : prescriptions) {
      details.add(computeDetail(store, person, institution, admission, item));
    }

    double totalAmount = round(details.stream().mapToDouble(row -> num(row.get("amount"))).sum());
    double catalogCoveredAmount = round(details.stream().mapToDouble(row -> num(row.get("coveredAmount"))).sum());
    double catalogSelfPayAmount = round(totalAmount - catalogCoveredAmount);

    Map<String, Object> param = matchBenefitParam(
        store,
        str(admission.get("medicalType")),
        str(person.get("personnelCategory")),
        str(institution.get("hospitalLevel"))
    );
    if (param == null) throw new AppException(422, "缺少医疗待遇计算参数，无法报销");

    double deductible = Math.min(num(param.get("deductible")), catalogCoveredAmount);
    double benefitBase = round(Math.max(0, catalogCoveredAmount - deductible));
    SegmentResult segmentResult = computeSegments(benefitBase, asList(param.get("segments")));
    Map<String, Object> annual = findAnnual(store, str(person.get("personId")), currentYear());
    double yearAlready = num(annual == null ? person.get("yearReimburseAmount") : annual.get("reimburseAmount"));
    double capLine = num(param.get("capLine"));
    double capRoom = capLine > 0 ? Math.max(0, capLine - yearAlready) : segmentResult.reimburseAmount();
    double reimburseAmount = round(Math.min(segmentResult.reimburseAmount(), capRoom));
    double capSelfPayAmount = round(Math.max(0, segmentResult.reimburseAmount() - reimburseAmount));
    double selfPayAmount = round(totalAmount - reimburseAmount);

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("person", person);
    result.put("institution", institution);
    result.put("disease", disease);
    result.put("medicalType", admission.get("medicalType"));
    result.put("totalAmount", totalAmount);
    result.put("catalogCoveredAmount", catalogCoveredAmount);
    result.put("catalogSelfPayAmount", catalogSelfPayAmount);
    result.put("deductible", deductible);
    result.put("benefitBase", benefitBase);
    result.put("segmentSelfPayAmount", segmentResult.selfPayAmount());
    result.put("capLine", capLine);
    result.put("capSelfPayAmount", capSelfPayAmount);
    result.put("reimburseAmount", reimburseAmount);
    result.put("selfPayAmount", selfPayAmount);
    result.put("yearReimburseBefore", yearAlready);
    result.put("yearReimburseAfter", round(yearAlready + reimburseAmount));
    result.put("segmentRows", segmentResult.rows());
    result.put("details", details);
    return result;
  }

  public int currentYear() {
    return Year.now(APP_ZONE).getValue();
  }

  private Map<String, Object> computeDetail(
      Map<String, Object> store,
      Map<String, Object> person,
      Map<String, Object> institution,
      Map<String, Object> admission,
      Map<String, Object> item
  ) {
    double providedAmount = num(item.get("amount"));
    double quantity = num(item.get("quantity")) == 0 ? 1 : num(item.get("quantity"));
    double unitPrice = num(item.get("unitPrice"));
    double amount = round(providedAmount > 0 ? providedAmount : unitPrice * quantity);
    Map<String, Object> catalogItem = findCatalogItem(store, item);
    Map<String, Object> detail = new LinkedHashMap<>(item);
    detail.put("amount", amount);

    if (catalogItem == null) {
      detail.put("coveredAmount", 0);
      detail.put("selfPayAmount", amount);
      detail.put("reason", "目录外或直接录入项目，全额自费");
      return detail;
    }

    if (!str(catalogItem.get("validFlag")).isBlank() && !"有效".equals(str(catalogItem.get("validFlag")))) {
      detail.put("coveredAmount", 0);
      detail.put("selfPayAmount", amount);
      detail.put("reason", "目录项目无效，全额自费");
      return detail;
    }

    if (!hospitalAllowed(str(catalogItem.get("hospitalLevel")), str(institution.get("hospitalLevel")))) {
      detail.put("coveredAmount", 0);
      detail.put("selfPayAmount", amount);
      detail.put("reason", "医院等级不足，项目限定为" + str(catalogItem.get("hospitalLevel")));
      return detail;
    }

    boolean needsApproval = "是".equals(str(catalogItem.get("needApproval"))) || "是".equals(str(catalogItem.get("specialFlag")));
    if (needsApproval && !hasSpecialApproval(store, str(person.get("personId")), str(catalogItem.get("code")), admission.get("admissionDate"))) {
      detail.put("coveredAmount", 0);
      detail.put("selfPayAmount", amount);
      detail.put("reason", "特检特治项目未审批，全额自费");
      return detail;
    }

    double limit = num(catalogItem.get("maxLimit"));
    double limitCovered = limit > 0 && unitPrice > limit ? limit * quantity : amount;
    double overLimitSelfPay = round(amount - limitCovered);
    double ratio = levelRatio(str(catalogItem.get("chargeLevel")), str(item.get("category")));
    double coveredAmount = round(limitCovered * ratio);
    double selfPayAmount = round(amount - coveredAmount);
    List<String> notes = new ArrayList<>();
    if (overLimitSelfPay > 0) notes.add("超限价 " + round(overLimitSelfPay) + " 自费");
    if ("service".equals(str(item.get("category")))) {
      notes.add("服务设施全额纳入目录可报销");
    } else {
      String level = str(catalogItem.get("chargeLevel")).isBlank() ? "丙类" : str(catalogItem.get("chargeLevel"));
      notes.add(level + "项目按 " + Math.round(ratio * 100) + "% 纳入目录可报销");
    }

    detail.put("itemCode", catalogItem.get("code"));
    detail.put("itemName", catalogItem.get("name"));
    detail.put("coveredAmount", coveredAmount);
    detail.put("selfPayAmount", selfPayAmount);
    detail.put("reason", String.join("；", notes));
    return detail;
  }

  private Map<String, Object> findCatalogItem(Map<String, Object> store, Map<String, Object> item) {
    String resource = switch (str(item.get("category"))) {
      case "diagnosis" -> "diagnosisProjects";
      case "service" -> "serviceFacilities";
      case "drug" -> "drugs";
      default -> "";
    };
    if (resource.isBlank()) return null;
    return findBy(StoreService.list(store, resource), "code", item.get("itemCode"));
  }

  private boolean hasVisitApproval(Map<String, Object> store, String personId, String institutionCode, Object date) {
    for (Map<String, Object> row : StoreService.list(store, "visitApprovals")) {
      if (Objects.equals(str(row.get("personId")), personId)
          && Objects.equals(str(row.get("institutionCode")), institutionCode)
          && "已审批".equals(str(row.get("status")))
          && inDateRange(date, row.get("startDate"), row.get("endDate"))) {
        return true;
      }
    }
    return false;
  }

  private boolean hasSpecialApproval(Map<String, Object> store, String personId, String itemCode, Object date) {
    for (Map<String, Object> row : StoreService.list(store, "specialApprovals")) {
      if (Objects.equals(str(row.get("personId")), personId)
          && Objects.equals(str(row.get("itemCode")), itemCode)
          && "已审批".equals(str(row.get("status")))
          && inDateRange(date, row.get("startDate"), row.get("endDate"))) {
        return true;
      }
    }
    return false;
  }

  private Map<String, Object> matchBenefitParam(
      Map<String, Object> store,
      String medicalType,
      String personnelCategory,
      String hospitalLevel
  ) {
    Map<String, Object> fallback = null;
    for (Map<String, Object> row : StoreService.list(store, "benefitParams")) {
      boolean typeMatched = Objects.equals(str(row.get("medicalType")), medicalType);
      boolean categoryMatched = Objects.equals(str(row.get("personnelCategory")), personnelCategory);
      if (!typeMatched || !categoryMatched) continue;
      if (Objects.equals(str(row.get("hospitalLevel")), hospitalLevel)) return row;
      if (fallback == null) fallback = row;
    }
    return fallback;
  }

  private SegmentResult computeSegments(double amount, List<Map<String, Object>> segments) {
    double reimburseAmount = 0;
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Map<String, Object> segment : segments) {
      double lower = num(segment.get("lower"));
      double upper = segment.get("upper") == null ? Double.POSITIVE_INFINITY : num(segment.get("upper"));
      double ratio = num(segment.get("reimburseRatio"));
      double part = Math.max(0, Math.min(amount, upper) - lower);
      if (part <= 0) continue;
      double reimbursed = round(part * ratio);
      reimburseAmount += reimbursed;

      Map<String, Object> row = new LinkedHashMap<>();
      row.put("range", Double.isInfinite(upper) ? ((long) lower) + "以上" : ((long) lower) + "-" + ((long) upper));
      row.put("amount", round(part));
      row.put("ratio", ratio);
      row.put("reimburseAmount", reimbursed);
      row.put("selfPayAmount", round(part - reimbursed));
      rows.add(row);
    }
    return new SegmentResult(round(reimburseAmount), round(amount - reimburseAmount), rows);
  }

  private Map<String, Object> findAnnual(Map<String, Object> store, String personId, int year) {
    for (Map<String, Object> row : StoreService.list(store, "annualExpenses")) {
      if (Objects.equals(str(row.get("personId")), personId) && (int) num(row.get("year")) == year) return row;
    }
    return null;
  }

  private boolean hospitalAllowed(String projectLevel, String actualLevel) {
    if (projectLevel.isBlank() || "全部医院".equals(projectLevel) || "社区医院".equals(projectLevel)) return true;
    Map<String, Integer> order = Map.of(
        "一级医院", 1,
        "二级医院", 2,
        "三级医院", 3,
        "社区医院", 4,
        "全部医院", 4
    );
    return order.getOrDefault(actualLevel, 4) <= order.getOrDefault(projectLevel, 4);
  }

  private double levelRatio(String chargeLevel, String category) {
    if ("service".equals(category)) return 1;
    if ("甲类".equals(chargeLevel)) return 1;
    if ("乙类".equals(chargeLevel)) return 0.5;
    return 0;
  }

  private boolean inDateRange(Object targetDate, Object startDate, Object endDate) {
    LocalDate target = parseDate(targetDate, LocalDate.now(APP_ZONE));
    LocalDate start = parseDate(startDate, LocalDate.MIN);
    LocalDate end = parseDate(endDate, LocalDate.MAX);
    return !target.isBefore(start) && !target.isAfter(end);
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
    List<Map<String, Object>> result = new ArrayList<>();
    for (Object item : source) {
      if (item instanceof Map<?, ?> map) result.add((Map<String, Object>) map);
    }
    return result;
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

  private record SegmentResult(double reimburseAmount, double selfPayAmount, List<Map<String, Object>> rows) {}
}
