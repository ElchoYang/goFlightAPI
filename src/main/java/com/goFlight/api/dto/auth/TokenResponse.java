package com.goFlight.api.dto.auth;

/** 换 token 的响应：token + 类型 + 有效期（秒） */
public record TokenResponse(String token, String tokenType, long expiresIn) {
}
