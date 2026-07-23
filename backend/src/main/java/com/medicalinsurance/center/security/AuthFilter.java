package com.medicalinsurance.center.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalinsurance.center.common.ApiResponse;
import com.medicalinsurance.center.common.AppException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthFilter extends OncePerRequestFilter {
  private final JwtService jwtService;
  private final ObjectMapper objectMapper;

  public AuthFilter(JwtService jwtService, ObjectMapper objectMapper) {
    this.jwtService = jwtService;
    this.objectMapper = objectMapper;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getServletPath();
    return !path.startsWith("/api/") || "/api/auth/login".equals(path);
  }

  @Override
  protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
      filterChain.doFilter(request, response);
      return;
    }

    String header = request.getHeader("Authorization");
    String token = header != null && header.startsWith("Bearer ") ? header.substring(7) : "";
    if (token.isBlank()) {
      unauthorized(response, "未登录或 token 已失效");
      return;
    }

    try {
      Map<String, Object> user = jwtService.verify(token);
      request.setAttribute("user", user);
      filterChain.doFilter(request, response);
    } catch (AppException error) {
      unauthorized(response, error.getMessage());
    }
  }

  private void unauthorized(HttpServletResponse response, String message) throws IOException {
    response.setStatus(401);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    objectMapper.writeValue(response.getWriter(), ApiResponse.error(401, message));
  }
}
