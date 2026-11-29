package com.goFlight.api.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * 专门用于调用 Expo Push API 的 RestClient（Spring Boot 4 自带，无需额外 HTTP 客户端）。
 */
@Configuration
@RequiredArgsConstructor
public class ExpoPushConfig {

    private final ExpoPushProperties properties;

    @Bean("expoRestClient")
    public RestClient expoRestClient() {
        RestClient.Builder builder = RestClient.builder().baseUrl(properties.getBaseUrl());
        if (StringUtils.hasText(properties.getAccessToken())) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getAccessToken());
        }
        return builder.build();
    }
}
