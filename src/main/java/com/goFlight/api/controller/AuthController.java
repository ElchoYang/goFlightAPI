package com.goFlight.api.controller;

import com.goFlight.api.dto.auth.TokenRequest;
import com.goFlight.api.dto.auth.TokenResponse;
import com.goFlight.api.security.JwtService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * 演示用的"客户端凭证换 JWT"。
 * 真实项目里这一步应该是登录（账号密码 / OAuth2），返回的 JWT 里带用户 id；
 * 这里只验证"调用方持有 API Key"，JWT 的作用是让后续请求不必每次带 Key，并且到期自动失效。
 */
@Tag(name = "鉴权", description = "用 API Key 换 JWT，之后所有 /api/** 请求都带 Authorization: Bearer <token>")
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final JwtService jwtService;
    private final String apiKey;

    public AuthController(JwtService jwtService,
                          @Value("${app.auth.api-key}") String apiKey) {
        this.jwtService = jwtService;
        this.apiKey = apiKey;
    }

    @Operation(summary = "用 API Key 换 JWT",
            description = "请求体传 {\"apiKey\":\"...\"}；返回的 token 用于后续接口的 Bearer 鉴权。")
    @SecurityRequirements
    @PostMapping("/token")
    public ResponseEntity<?> token(@Valid @RequestBody TokenRequest request) {
        // 常量时间比较，避免通过响应时间猜 key
        boolean match = MessageDigest.isEqual(
                request.apiKey().getBytes(StandardCharsets.UTF_8),
                apiKey.getBytes(StandardCharsets.UTF_8));
        if (!match) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "status", 401,
                    "error", "INVALID_API_KEY",
                    "message", "apiKey 不正确"));
        }
        String token = jwtService.issue("goflight-client");
        return ResponseEntity.ok(new TokenResponse(token, "Bearer", jwtService.expiresInSeconds()));
    }

    @Operation(summary = "查看当前 token 的身份", description = "调试用：确认 Bearer token 是否生效")
    @GetMapping("/me")
    public Map<String, Object> me(Authentication authentication) {
        return Map.of(
                "subject", authentication.getName(),
                "authorities", authentication.getAuthorities().toString());
    }
}
