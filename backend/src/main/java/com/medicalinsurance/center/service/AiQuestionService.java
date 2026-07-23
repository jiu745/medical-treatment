package com.medicalinsurance.center.service;

import com.medicalinsurance.center.common.AppException;
import com.medicalinsurance.center.store.StoreService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class AiQuestionService {
  private static final int SOURCE_LIMIT = 8;
  private static final Pattern TOKEN_PATTERN = Pattern.compile("[a-z0-9]+");

  private static final List<String> DOMAIN_TERMS = List.of(
      "医保", "医疗保险", "医疗", "报销", "结算", "待遇", "药品", "药", "目录", "诊疗", "项目",
      "服务设施", "病种", "疾病", "医院", "定点", "机构", "人员", "参保", "单位", "费用", "社保",
      "起付", "封顶", "比例", "审批", "特检", "特治", "特制", "甲类", "乙类", "丙类", "限价",
      "住院", "门诊", "慢病", "自费", "统筹", "基金"
  );

  private static final List<ResourceProfile> PROFILES = List.of(
      profile(
          "drugs",
          "药品目录",
          "/resources/drugs",
          List.of("code", "name", "tradeName", "chargeCategory", "chargeLevel", "unit", "maxLimit", "needApproval", "specialFlag", "hospitalLevel", "validFlag", "startDate", "endDate", "spec"),
          labels(
              "code", "药品编码", "name", "药品名称", "tradeName", "商品名", "chargeCategory", "收费类别",
              "chargeLevel", "收费等级", "unit", "剂量单位", "maxLimit", "最高限价", "needApproval", "是否审批",
              "specialFlag", "特检特制", "hospitalLevel", "医院等级", "validFlag", "有效标识",
              "startDate", "开始日期", "endDate", "终止日期", "spec", "规格"
          ),
          List.of("药品", "药", "目录", "报销", "限价", "审批", "甲类", "乙类", "丙类")
      ),
      profile(
          "diagnosisProjects",
          "诊疗项目",
          "/resources/diagnosisProjects",
          List.of("code", "name", "chargeCategory", "chargeLevel", "maxLimit", "needApproval", "specialFlag", "hospitalLevel", "validFlag", "startDate", "endDate"),
          labels(
              "code", "项目编码", "name", "项目名称", "chargeCategory", "收费类别", "chargeLevel", "收费等级",
              "maxLimit", "最高限价", "needApproval", "是否审批", "specialFlag", "特检特治",
              "hospitalLevel", "医院等级", "validFlag", "有效标识", "startDate", "开始日期", "endDate", "终止日期"
          ),
          List.of("诊疗", "项目", "检查", "治疗", "报销", "甲类", "乙类", "丙类")
      ),
      profile(
          "serviceFacilities",
          "服务设施",
          "/resources/serviceFacilities",
          List.of("code", "name", "chargeCategory", "validFlag", "startDate", "endDate"),
          labels("code", "设施编码", "name", "设施名称", "chargeCategory", "收费类别", "validFlag", "有效标识", "startDate", "开始日期", "endDate", "终止日期"),
          List.of("服务设施", "设施", "床位", "护理", "报销")
      ),
      profile(
          "diseases",
          "病种目录",
          "/resources/diseases",
          List.of("code", "name", "diseaseType", "reimbursableFlag", "remark"),
          labels("code", "疾病编码", "name", "病种名称", "diseaseType", "疾病种类", "reimbursableFlag", "报销标志", "remark", "备注"),
          List.of("病种", "疾病", "诊断", "报销")
      ),
      profile(
          "institutions",
          "定点医疗机构",
          "/resources/institutions",
          List.of("code", "name", "hospitalLevel", "category", "contactName", "phone", "address", "remark"),
          labels("code", "机构编号", "name", "机构名称", "hospitalLevel", "医院等级", "category", "机构类别", "contactName", "联系人", "phone", "联系电话", "address", "地址", "remark", "备注"),
          List.of("医院", "定点", "机构", "等级", "地址", "电话")
      ),
      profile(
          "benefitParams",
          "待遇计算参数",
          "/resources/benefitParams",
          List.of("id", "medicalType", "personnelCategory", "hospitalLevel", "deductible", "capLine", "segmentsText"),
          labels("id", "参数编号", "medicalType", "医疗类别", "personnelCategory", "人员类别", "hospitalLevel", "医院等级", "deductible", "起付标准", "capLine", "封顶线", "segmentsText", "分段比例"),
          List.of("待遇", "起付", "封顶", "比例", "参数", "门诊", "住院")
      ),
      profile(
          "visitApprovals",
          "就诊机构审批",
          "/resources/visitApprovals",
          List.of("approvalNo", "personId", "approvalType", "institutionCode", "startDate", "endDate", "opinion", "approver", "approvalDate", "status"),
          labels("approvalNo", "审批编号", "personId", "人员ID", "approvalType", "审批类别", "institutionCode", "机构编码", "startDate", "开始日期", "endDate", "终止日期", "opinion", "审批意见", "approver", "审批人", "approvalDate", "审批日期", "status", "审批状态"),
          List.of("审批", "就诊", "机构", "定点", "转诊")
      ),
      profile(
          "specialApprovals",
          "特检特治审批",
          "/resources/specialApprovals",
          List.of("approvalNo", "personId", "approvalType", "itemCode", "startDate", "endDate", "opinion", "approver", "approvalDate", "status"),
          labels("approvalNo", "审批编号", "personId", "人员ID", "approvalType", "审批类别", "itemCode", "项目编码", "startDate", "开始日期", "endDate", "终止日期", "opinion", "审批意见", "approver", "审批人", "approvalDate", "审批日期", "status", "审批状态"),
          List.of("审批", "特检", "特治", "特制", "药品", "项目")
      ),
      profile(
          "people",
          "参保人员",
          "/resources/people",
          List.of("personId", "name", "idNo", "companyName", "personnelCategory", "healthStatus", "medicalCardNo", "defaultInstitutionCode"),
          labels("personId", "个人ID", "name", "姓名", "idNo", "证件编号", "companyName", "单位名称", "personnelCategory", "人员类别", "healthStatus", "健康状况", "medicalCardNo", "社保卡号", "defaultInstitutionCode", "定点机构"),
          List.of("人员", "参保", "个人", "社保卡", "单位")
      ),
      profile(
          "companies",
          "参保单位",
          "/resources/companies",
          List.of("code", "name", "type", "address", "postcode", "phone"),
          labels("code", "单位编号", "name", "单位名称", "type", "单位类型", "address", "地址", "postcode", "邮编", "phone", "联系电话"),
          List.of("单位", "公司", "参保单位")
      ),
      profile(
          "reimbursements",
          "报销结算单",
          "/expense-query",
          List.of("settlementNo", "personId", "personName", "institutionName", "medicalType", "totalAmount", "reimburseAmount", "selfPayAmount", "status", "settlementDate"),
          labels("settlementNo", "结算单号", "personId", "人员ID", "personName", "姓名", "institutionName", "就诊医院", "medicalType", "医疗类别", "totalAmount", "费用总额", "reimburseAmount", "中心报销", "selfPayAmount", "个人自付", "status", "状态", "settlementDate", "结算日期"),
          List.of("报销", "结算", "费用", "单据", "自费")
      )
  );

  private final StoreService storeService;

  public AiQuestionService(StoreService storeService) {
    this.storeService = storeService;
  }

  public Map<String, Object> answer(Map<String, Object> body) {
    String question = str(body.get("question")).trim();
    if (question.isBlank()) throw new AppException(422, "请输入医保相关问题");
    if (question.length() > 500) throw new AppException(422, "问题过长，请控制在 500 字以内");

    String scope = str(body.getOrDefault("scope", "all"));
    Map<String, Object> store = storeService.readStore();
    List<String> tokens = tokens(question);
    List<Hit> hits = collectHits(store, question, tokens, scope);
    boolean allowed = isDomainQuestion(question) || !hits.isEmpty();
    if (!allowed) return blocked(question);

    Intent intent = detectIntent(question, hits);
    List<Hit> topHits = hits.stream().limit(SOURCE_LIMIT).toList();
    List<Map<String, Object>> sources = topHits.stream().map(this::sourceOf).toList();

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("allowed", true);
    result.put("question", question);
    result.put("intent", Map.of("key", intent.key(), "label", intent.label()));
    result.put("confidence", confidence(topHits));
    result.put("answer", buildAnswer(question, intent, topHits, store));
    result.put("sources", sources);
    result.put("suggestions", suggestions(intent, topHits));
    result.put("quickActions", quickActions(intent, topHits));
    result.put("database", databaseSummary(store));
    return result;
  }

  private List<Hit> collectHits(Map<String, Object> store, String question, List<String> tokens, String scope) {
    String normalizedQuestion = normalize(question);
    List<Hit> hits = new ArrayList<>();
    for (ResourceProfile profile : PROFILES) {
      if (!inScope(profile.resource(), scope)) continue;
      for (Map<String, Object> row : StoreService.list(store, profile.resource())) {
        int score = scoreRow(profile, row, normalizedQuestion, question, tokens);
        if (score > 0) hits.add(new Hit(profile, row, score));
      }
    }
    hits.sort(Comparator.comparingInt(Hit::score).reversed());
    return hits;
  }

  private int scoreRow(ResourceProfile profile, Map<String, Object> row, String normalizedQuestion, String rawQuestion, List<String> tokens) {
    int score = 0;
    boolean fieldMatched = false;
    for (String field : profile.fields()) {
      String value = str(row.get(field));
      String cleanValue = normalize(value);
      if (cleanValue.isBlank()) continue;

      if (cleanValue.length() >= 2 && normalizedQuestion.contains(cleanValue)) {
        score += cleanValue.length() >= 6 ? 90 : 52;
        fieldMatched = true;
      }
      for (String token : tokens) {
        if (token.length() < 2) continue;
        if (cleanValue.equals(token)) {
          score += 70;
          fieldMatched = true;
        } else if (cleanValue.contains(token) || token.contains(cleanValue)) {
          score += token.length() >= 6 ? 26 : 10;
          fieldMatched = true;
        }
      }
    }

    if (fieldMatched) {
      for (String cue : profile.cues()) {
        if (normalizedQuestion.contains(normalize(cue))) score += 8;
      }
    }

    score += intentScore(profile, row, rawQuestion);
    return score;
  }

  private int intentScore(ResourceProfile profile, Map<String, Object> row, String question) {
    String q = normalize(question);
    int score = 0;
    if (List.of("drugs", "diagnosisProjects").contains(profile.resource())) {
      if ((q.contains("需要审批") || q.contains("需审批") || q.contains("特检") || q.contains("特治") || q.contains("特制"))
          && ("是".equals(str(row.get("needApproval"))) || "是".equals(str(row.get("specialFlag"))))) score += 48;
      for (String level : List.of("甲类", "乙类", "丙类")) {
        if (q.contains(level) && level.equals(str(row.get("chargeLevel")))) score += 42;
      }
      if (q.contains("无效") && "无效".equals(str(row.get("validFlag")))) score += 42;
      if ((q.contains("有效") || q.contains("能报") || q.contains("可以报销")) && "有效".equals(str(row.get("validFlag")))) score += 12;
    }
    if ("benefitParams".equals(profile.resource()) && containsAny(q, "起付", "封顶", "比例", "待遇", "参数", "住院", "门诊", "慢病")) score += 34;
    if (List.of("visitApprovals", "specialApprovals").contains(profile.resource())) {
      if (q.contains("待审批") && "待审批".equals(str(row.get("status")))) score += 54;
      if (q.contains("已审批") && "已审批".equals(str(row.get("status")))) score += 48;
      if (q.contains("驳回") && "驳回".equals(str(row.get("status")))) score += 48;
    }
    if ("reimbursements".equals(profile.resource()) && containsAny(q, "报销", "结算", "费用", "自费", "单据")) score += 24;
    return score;
  }

  private Intent detectIntent(String question, List<Hit> hits) {
    String q = normalize(question);
    if (!hits.isEmpty() && containsAny(q, "能报", "可以报销", "报销吗", "报不报", "自费")) return new Intent("coverage", "报销可用性判断");
    if (containsAny(q, "起付", "封顶", "比例", "待遇", "参数")) return new Intent("benefit", "待遇参数查询");
    if (containsAny(q, "审批", "待审批", "特检", "特治", "特制")) return new Intent("approval", "审批规则查询");
    if (containsAny(q, "医院", "定点", "机构")) return new Intent("institution", "定点机构查询");
    if (containsAny(q, "人员", "参保", "社保卡", "单位")) return new Intent("person", "参保信息查询");
    if (containsAny(q, "结算", "费用", "单据", "取消报销")) return new Intent("settlement", "报销结算查询");
    if (!hits.isEmpty()) return new Intent("lookup", hits.get(0).profile().label() + "查询");
    return new Intent("general", "医保业务咨询");
  }

  private String buildAnswer(String question, Intent intent, List<Hit> hits, Map<String, Object> store) {
    if (hits.isEmpty()) {
      return "我确认这是医保相关问题，但没有在本地数据库命中具体记录。建议补充药品/项目编码、人员ID、结算单号、医院名称或病种名称；也可以询问“乙类药品如何报销”“住院起付标准是多少”“哪些项目需要审批”。";
    }

    Hit first = hits.get(0);
    StringBuilder answer = new StringBuilder();
    answer.append("已从本地医保数据库命中 ").append(hits.size()).append(" 条相关依据。");

    if ("coverage".equals(intent.key())) {
      appendCoverageJudgement(answer, first);
    } else if ("benefit".equals(intent.key())) {
      answer.append("\n\n待遇计算主要看医疗类别、人员类别、医院等级、起付标准、封顶线和分段比例：");
    } else if ("approval".equals(intent.key())) {
      answer.append("\n\n审批类问题需要同时核对审批状态和有效期。命中记录如下：");
    } else {
      answer.append("\n\n优先匹配到以下本地数据：");
    }

    for (Hit hit : hits.stream().limit(4).toList()) {
      answer.append("\n- ").append(hit.profile().label()).append("：").append(titleOf(hit));
      String summary = rowSummary(hit);
      if (!summary.isBlank()) answer.append("（").append(summary).append("）");
    }

    if ("coverage".equals(intent.key())) {
      answer.append("\n\n说明：目录可报销金额还会受人员类别、医院等级、就诊日期、是否已完成特检特治审批、年度封顶线等条件影响，最终以中心报销预结算结果为准。");
    } else if ("benefit".equals(intent.key())) {
      answer.append("\n\n说明：实际报销额会先扣除目录外、自费和起付标准，再按分段比例计算，并受年度封顶线限制。");
    }

    return answer.toString();
  }

  private void appendCoverageJudgement(StringBuilder answer, Hit hit) {
    Map<String, Object> row = hit.row();
    String level = str(row.get("chargeLevel"));
    String valid = str(row.get("validFlag"));
    String needApproval = "是".equals(str(row.get("needApproval"))) || "是".equals(str(row.get("specialFlag"))) ? "需要审批" : "不需要审批";
    String ratio = switch (level) {
      case "甲类" -> "通常可 100% 纳入目录可报销基数";
      case "乙类" -> "通常按 50% 纳入目录可报销基数";
      case "丙类" -> "通常不纳入目录可报销基数";
      default -> "需结合收费等级判断目录纳入比例";
    };
    answer.append("\n\n初步判断：").append(titleOf(hit)).append(" ");
    if (!valid.isBlank() && !"有效".equals(valid)) {
      answer.append("当前标识为“").append(valid).append("”，一般不能进入医保目录报销。");
      return;
    }
    answer.append(level.isBlank() ? "" : "属于“" + level + "”，").append(ratio).append("；").append(needApproval).append("。");
  }

  private Map<String, Object> sourceOf(Hit hit) {
    Map<String, Object> row = hit.row();
    Map<String, Object> source = new LinkedHashMap<>();
    source.put("resource", hit.profile().resource());
    source.put("resourceLabel", hit.profile().label());
    source.put("title", titleOf(hit));
    source.put("description", rowSummary(hit));
    source.put("score", hit.score());
    source.put("route", routeOf(hit));

    List<Map<String, Object>> fields = new ArrayList<>();
    for (String field : hit.profile().fields()) {
      String value = str(row.get(field));
      if (value.isBlank()) continue;
      fields.add(new LinkedHashMap<>(Map.of(
          "label", hit.profile().labels().getOrDefault(field, field),
          "value", value
      )));
      if (fields.size() >= 7) break;
    }
    source.put("fields", fields);
    return source;
  }

  private String routeOf(Hit hit) {
    String key = switch (hit.profile().resource()) {
      case "people" -> str(hit.row().get("personId"));
      case "reimbursements" -> firstNonBlank(str(hit.row().get("settlementNo")), str(hit.row().get("personId")));
      case "visitApprovals", "specialApprovals" -> firstNonBlank(str(hit.row().get("approvalNo")), str(hit.row().get("personId")));
      default -> firstNonBlank(str(hit.row().get("code")), str(hit.row().get("id")), str(hit.row().get("name")));
    };
    if (key.isBlank()) return hit.profile().route();
    return hit.profile().route() + "?keyword=" + key;
  }

  private String titleOf(Hit hit) {
    Map<String, Object> row = hit.row();
    return firstNonBlank(
        str(row.get("name")),
        str(row.get("tradeName")),
        str(row.get("settlementNo")),
        str(row.get("approvalNo")),
        str(row.get("personName")),
        str(row.get("personId")),
        str(row.get("code")),
        str(row.get("id"))
    );
  }

  private String rowSummary(Hit hit) {
    Map<String, Object> row = hit.row();
    List<String> parts = new ArrayList<>();
    for (String field : List.of("code", "chargeCategory", "chargeLevel", "validFlag", "needApproval", "specialFlag", "hospitalLevel", "medicalType", "personnelCategory", "deductible", "capLine", "status", "totalAmount", "reimburseAmount")) {
      String value = str(row.get(field));
      if (!value.isBlank()) parts.add(hit.profile().labels().getOrDefault(field, field) + "：" + value);
      if (parts.size() >= 4) break;
    }
    return String.join("，", parts);
  }

  private List<String> suggestions(Intent intent, List<Hit> hits) {
    List<String> items = new ArrayList<>();
    if (!hits.isEmpty()) {
      String title = titleOf(hits.get(0));
      if (!title.isBlank()) items.add(title + "可以报销吗？");
    }
    if ("benefit".equals(intent.key())) {
      items.add("住院三级医院的起付标准和封顶线是多少？");
      items.add("退休人员门诊慢病报销比例是多少？");
    } else if ("approval".equals(intent.key())) {
      items.add("哪些特殊药品需要审批？");
      items.add("当前待审批事项有哪些？");
    } else {
      items.add("乙类药品进入报销时如何计算？");
      items.add("查询最近已结算报销单");
    }
    return items.stream().distinct().limit(4).toList();
  }

  private List<Map<String, Object>> quickActions(Intent intent, List<Hit> hits) {
    List<Map<String, Object>> actions = new ArrayList<>();
    if (!hits.isEmpty()) actions.add(new LinkedHashMap<>(Map.of("label", "查看命中数据", "route", routeOf(hits.get(0)))));
    actions.add(new LinkedHashMap<>(Map.of("label", "中心报销预结算", "route", "/reimbursement")));
    actions.add(new LinkedHashMap<>(Map.of("label", "待遇参数维护", "route", "/resources/benefitParams")));
    if ("approval".equals(intent.key())) actions.add(new LinkedHashMap<>(Map.of("label", "特检特治审批", "route", "/resources/specialApprovals")));
    return actions.stream().limit(4).toList();
  }

  private Map<String, Object> databaseSummary(Map<String, Object> store) {
    Map<String, Object> data = new LinkedHashMap<>();
    data.put("drugs", StoreService.list(store, "drugs").size());
    data.put("diagnosisProjects", StoreService.list(store, "diagnosisProjects").size());
    data.put("serviceFacilities", StoreService.list(store, "serviceFacilities").size());
    data.put("benefitParams", StoreService.list(store, "benefitParams").size());
    data.put("people", StoreService.list(store, "people").size());
    data.put("reimbursements", StoreService.list(store, "reimbursements").size());
    return data;
  }

  private Map<String, Object> blocked(String question) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("allowed", false);
    result.put("question", question);
    result.put("intent", Map.of("key", "blocked", "label", "非医保问题"));
    result.put("confidence", 0);
    result.put("answer", "我只能回答医保中心业务相关问题，例如药品目录、诊疗项目、待遇参数、审批、参保人员、定点机构、报销结算等。请换成医保相关提问。");
    result.put("sources", List.of());
    result.put("suggestions", List.of("乙类药品可以报销吗？", "住院报销起付标准是多少？", "查询待审批事项"));
    result.put("quickActions", List.of());
    return result;
  }

  private boolean isDomainQuestion(String question) {
    String q = normalize(question);
    return DOMAIN_TERMS.stream().map(AiQuestionService::normalize).anyMatch(q::contains);
  }

  private boolean inScope(String resource, String scope) {
    return switch (scope) {
      case "catalog" -> List.of("drugs", "diagnosisProjects", "serviceFacilities", "diseases").contains(resource);
      case "benefit" -> List.of("benefitParams", "drugs", "diagnosisProjects", "serviceFacilities").contains(resource);
      case "approval" -> List.of("visitApprovals", "specialApprovals", "people", "institutions", "drugs", "diagnosisProjects").contains(resource);
      case "people" -> List.of("people", "companies", "annualExpenses", "reimbursements").contains(resource);
      case "settlement" -> List.of("reimbursements", "people", "benefitParams", "drugs", "diagnosisProjects", "serviceFacilities").contains(resource);
      default -> true;
    };
  }

  private double confidence(List<Hit> hits) {
    if (hits.isEmpty()) return 0.46;
    return Math.min(0.96, Math.round((0.52 + hits.get(0).score() / 160.0) * 100.0) / 100.0);
  }

  private List<String> tokens(String question) {
    Set<String> tokens = new LinkedHashSet<>();
    String normalized = normalize(question);
    Matcher matcher = TOKEN_PATTERN.matcher(normalized);
    while (matcher.find()) {
      String token = matcher.group();
      if (token.length() >= 2) tokens.add(token);
    }
    for (String term : DOMAIN_TERMS) {
      String clean = normalize(term);
      if (normalized.contains(clean)) tokens.add(clean);
    }
    return new ArrayList<>(tokens);
  }

  private static boolean containsAny(String text, String... terms) {
    for (String term : terms) {
      if (text.contains(normalize(term))) return true;
    }
    return false;
  }

  private static String normalize(String value) {
    return str(value)
        .toLowerCase(Locale.ROOT)
        .replaceAll("[\\s\\p{Punct}，。！？；：、（）【】《》“”‘’￥]", "");
  }

  private static String firstNonBlank(String... values) {
    for (String value : values) {
      if (!value.isBlank()) return value;
    }
    return "";
  }

  private static String str(Object value) {
    return Objects.toString(value, "");
  }

  private static ResourceProfile profile(String resource, String label, String route, List<String> fields, Map<String, String> labels, List<String> cues) {
    return new ResourceProfile(resource, label, route, fields, labels, cues);
  }

  private static Map<String, String> labels(String... pairs) {
    Map<String, String> labels = new LinkedHashMap<>();
    for (int index = 0; index + 1 < pairs.length; index += 2) {
      labels.put(pairs[index], pairs[index + 1]);
    }
    return labels;
  }

  private record ResourceProfile(
      String resource,
      String label,
      String route,
      List<String> fields,
      Map<String, String> labels,
      List<String> cues
  ) {}

  private record Hit(ResourceProfile profile, Map<String, Object> row, int score) {}

  private record Intent(String key, String label) {}
}
