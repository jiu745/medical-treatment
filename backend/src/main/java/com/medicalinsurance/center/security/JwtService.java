package com.medicalinsurance.center.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalinsurance.center.common.AppException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
  private final ObjectMapper objectMapper;
  private final byte[] secret;

  public JwtService(ObjectMapper objectMapper, @Value("${app.jwt-secret}") String secret) {
    this.objectMapper = objectMapper;
    this.secret = secret.getBytes(StandardCharsets.UTF_8);
  }

  public String sign(Map<String, Object> claims, Duration ttl) {
    try {
      Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
      Map<String, Object> payload = new LinkedHashMap<>(claims);
      long now = Instant.now().getEpochSecond();
      payload.put("iat", now);
      payload.put("exp", now + ttl.toSeconds());

      String headerPart = encode(objectMapper.writeValueAsBytes(header));
      String payloadPart = encode(objectMapper.writeValueAsBytes(payload));
      String unsigned = headerPart + "." + payloadPart;
      return unsigned + "." + encode(hmac(unsigned));
    } catch (Exception error) {
      throw new AppException(500, "生成 token 失败");
    }
  }

  public Map<String, Object> verify(String token) {
    try {
      String[] parts = token.split("\\.");
      if (parts.length != 3) throw new IllegalArgumentException("invalid jwt");

      String unsigned = parts[0] + "." + parts[1];
      byte[] expected = hmac(unsigned);
      byte[] actual = Base64.getUrlDecoder().decode(parts[2]);
      if (!MessageDigest.isEqual(expected, actual)) throw new IllegalArgumentException("bad signature");

      Map<String, Object> payload = objectMapper.readValue(
          Base64.getUrlDecoder().decode(parts[1]),
          new TypeReference<Map<String, Object>>() {}
      );
      long exp = ((Number) payload.getOrDefault("exp", 0)).longValue();
      if (exp < Instant.now().getEpochSecond()) throw new IllegalArgumentException("expired");
      payload.remove("iat");
      payload.remove("exp");
      return payload;
    } catch (Exception error) {
      throw new AppException(401, "未登录或 token 已失效");
    }
  }

  private String encode(byte[] bytes) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private byte[] hmac(String value) throws Exception {
    Mac mac = Mac.getInstance("HmacSHA256");
    mac.init(new SecretKeySpec(secret, "HmacSHA256"));
    return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
  }
}
