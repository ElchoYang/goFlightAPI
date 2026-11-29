package com.goFlight.api.dto.auth;

import jakarta.validation.constraints.NotBlank;

/** 换 token 的请求体：只带客户端 API Key */
public record TokenRequest(@NotBlank(message = "apiKey 不能为空") String apiKey) {
}
