package com.medicalinsurance.center.store;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ResourceMetadata {
  private ResourceMetadata() {}

  public record Definition(String idKey, List<String> searchFields) {}

  public static final Map<String, Definition> DEFINITIONS = new LinkedHashMap<>();

  static {
    DEFINITIONS.put("drugs", new Definition("code", List.of("code", "name", "chargeCategory", "chargeLevel", "unit", "hospitalLevel", "spec", "tradeName", "validFlag", "needApproval", "specialFlag")));
    DEFINITIONS.put("diagnosisProjects", new Definition("code", List.of("code", "name", "chargeCategory", "chargeLevel")));
    DEFINITIONS.put("serviceFacilities", new Definition("code", List.of("code", "name", "chargeCategory")));
    DEFINITIONS.put("diseases", new Definition("code", List.of("code", "name", "diseaseType", "reimbursableFlag")));
    DEFINITIONS.put("institutions", new Definition("code", List.of("code", "name", "hospitalLevel", "category", "address")));
    DEFINITIONS.put("benefitParams", new Definition("id", List.of("medicalType", "personnelCategory", "hospitalLevel")));
    DEFINITIONS.put("visitApprovals", new Definition("approvalNo", List.of("approvalNo", "personId", "institutionCode", "status")));
    DEFINITIONS.put("specialApprovals", new Definition("approvalNo", List.of("approvalNo", "personId", "itemCode", "status")));
    DEFINITIONS.put("companies", new Definition("code", List.of("code", "name", "type", "address")));
    DEFINITIONS.put("people", new Definition("personId", List.of("personId", "name", "idNo", "companyName", "medicalCardNo")));
  }

  public static Optional<Definition> definition(String resource) {
    return Optional.ofNullable(DEFINITIONS.get(resource));
  }
}
