package com.medicalinsurance.center.store;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ParameterizedPreparedStatementSetter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class StoreService {
  private static final List<String> COLLECTION_NAMES = List.of(
      "users",
      "drugs",
      "diagnosisProjects",
      "serviceFacilities",
      "diseases",
      "institutions",
      "benefitParams",
      "visitApprovals",
      "specialApprovals",
      "companies",
      "people",
      "annualExpenses",
      "reimbursements"
  );
  private static final List<String> SETTING_KEYS = List.of("dictionaries", "schema", "sourceMeta");

  private final JdbcTemplate jdbcTemplate;
  private final TransactionTemplate transactionTemplate;
  private final ObjectMapper objectMapper;

  public StoreService(JdbcTemplate jdbcTemplate, TransactionTemplate transactionTemplate, ObjectMapper objectMapper) {
    this.jdbcTemplate = jdbcTemplate;
    this.transactionTemplate = transactionTemplate;
    this.objectMapper = objectMapper;
  }

  @PostConstruct
  public void ensureStore() {
    ensureSchema();
    Integer total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM app_documents", Integer.class);
    if (total == null || total == 0) {
      writeStore(loadSeedStore());
    }
  }

  public synchronized Map<String, Object> readStore() {
    ensureSchema();
    Map<String, Object> store = emptyStore();

    List<Map<String, Object>> documents = jdbcTemplate.queryForList(
        "SELECT collection_name, document_id, document FROM app_documents ORDER BY collection_name, document_id"
    );
    for (Map<String, Object> row : documents) {
      String collection = valueToString(row.get("collection_name"));
      list(store, collection).add(parseMap(row.get("document")));
    }

    List<Map<String, Object>> settings = jdbcTemplate.queryForList("SELECT setting_key, document FROM app_settings");
    for (Map<String, Object> row : settings) {
      store.put(valueToString(row.get("setting_key")), parseAny(row.get("document")));
    }
    return store;
  }

  public synchronized <T> T mutateStore(Function<Map<String, Object>, T> mutator) {
    Map<String, Object> store = readStore();
    T result = mutator.apply(store);
    writeStore(store);
    return result;
  }

  public synchronized Map<String, Object> resetFromSeed() {
    Map<String, Object> store = loadSeedStore();
    writeStore(store);
    return store;
  }

  @SuppressWarnings("unchecked")
  public static List<Map<String, Object>> list(Map<String, Object> store, String collection) {
    Object value = store.computeIfAbsent(collection, key -> new ArrayList<Map<String, Object>>());
    if (value instanceof List<?>) return (List<Map<String, Object>>) value;
    List<Map<String, Object>> replacement = new ArrayList<>();
    store.put(collection, replacement);
    return replacement;
  }

  private void ensureSchema() {
    jdbcTemplate.execute("""
        CREATE TABLE IF NOT EXISTS app_documents (
          collection_name VARCHAR(64) NOT NULL,
          document_id VARCHAR(191) NOT NULL,
          document JSON NOT NULL,
          created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
          updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
          PRIMARY KEY (collection_name, document_id),
          INDEX idx_app_documents_collection (collection_name)
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
        """);
    jdbcTemplate.execute("""
        CREATE TABLE IF NOT EXISTS app_settings (
          setting_key VARCHAR(64) NOT NULL PRIMARY KEY,
          document JSON NOT NULL,
          updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
        """);
  }

  private void writeStore(Map<String, Object> store) {
    transactionTemplate.executeWithoutResult(status -> {
      jdbcTemplate.update("DELETE FROM app_documents");
      jdbcTemplate.update("DELETE FROM app_settings");

      List<DocumentRow> documents = new ArrayList<>();
      for (String collection : COLLECTION_NAMES) {
        List<Map<String, Object>> items = list(store, collection);
        for (int index = 0; index < items.size(); index++) {
          Map<String, Object> item = items.get(index);
          documents.add(new DocumentRow(collection, documentId(collection, item, index), toJson(item)));
        }
      }
      if (!documents.isEmpty()) {
        jdbcTemplate.batchUpdate(
            "INSERT INTO app_documents (collection_name, document_id, document) VALUES (?, ?, ?)",
            documents,
            500,
            new DocumentSetter()
        );
      }

      List<SettingRow> settings = new ArrayList<>();
      for (String key : SETTING_KEYS) {
        settings.add(new SettingRow(key, toJson(store.getOrDefault(key, Map.of()))));
      }
      jdbcTemplate.batchUpdate(
          "INSERT INTO app_settings (setting_key, document) VALUES (?, ?)",
          settings,
          100,
          (ps, row) -> {
            ps.setString(1, row.key());
            ps.setString(2, row.document());
          }
      );
    });
  }

  private Map<String, Object> emptyStore() {
    Map<String, Object> store = new LinkedHashMap<>();
    for (String collection : COLLECTION_NAMES) {
      store.put(collection, new ArrayList<Map<String, Object>>());
    }
    store.put("dictionaries", new LinkedHashMap<String, Object>());
    store.put("schema", new LinkedHashMap<String, Object>());
    store.put("sourceMeta", new LinkedHashMap<String, Object>());
    return store;
  }

  private Map<String, Object> loadSeedStore() {
    try (InputStream input = new ClassPathResource("data/store.json").getInputStream()) {
      return objectMapper.readValue(input, new TypeReference<Map<String, Object>>() {});
    } catch (Exception error) {
      Map<String, Object> store = emptyStore();
      list(store, "users").add(new LinkedHashMap<>(Map.of(
          "id", "u-admin",
          "username", "admin",
          "password", "admin123",
          "name", "张三丰",
          "role", "医保经办员",
          "department", "结算科"
      )));
      return store;
    }
  }

  private Map<String, Object> parseMap(Object value) {
    Object parsed = parseAny(value);
    if (parsed instanceof Map<?, ?> map) {
      Map<String, Object> result = new LinkedHashMap<>();
      for (Map.Entry<?, ?> entry : map.entrySet()) {
        result.put(String.valueOf(entry.getKey()), entry.getValue());
      }
      return result;
    }
    return new LinkedHashMap<>();
  }

  private Object parseAny(Object value) {
    try {
      if (value == null) return new LinkedHashMap<>();
      if (value instanceof byte[] bytes) {
        return objectMapper.readValue(bytes, Object.class);
      }
      if (value instanceof Map<?, ?> || value instanceof List<?>) {
        return value;
      }
      return objectMapper.readValue(String.valueOf(value), Object.class);
    } catch (Exception error) {
      return new LinkedHashMap<>();
    }
  }

  private String toJson(Object value) {
    try {
      return objectMapper.writeValueAsString(value);
    } catch (Exception error) {
      throw new IllegalStateException("JSON 序列化失败", error);
    }
  }

  private String documentId(String collection, Map<String, Object> item, int index) {
    if ("annualExpenses".equals(collection)) {
      return valueToString(item.get("personId")) + "-" + valueToString(item.get("year"));
    }
    String idKey = switch (collection) {
      case "users", "reimbursements" -> "id";
      default -> ResourceMetadata.definition(collection).map(ResourceMetadata.Definition::idKey).orElse("id");
    };
    String value = valueToString(item.get(idKey));
    return value.isBlank() ? collection + "-" + (index + 1) : value;
  }

  private static String valueToString(Object value) {
    return Objects.toString(value, "");
  }

  private record DocumentRow(String collection, String id, String document) {}
  private record SettingRow(String key, String document) {}

  private static class DocumentSetter implements ParameterizedPreparedStatementSetter<DocumentRow> {
    @Override
    public void setValues(PreparedStatement ps, DocumentRow row) throws SQLException {
      ps.setString(1, row.collection());
      ps.setString(2, row.id());
      ps.setString(3, row.document());
    }
  }
}
