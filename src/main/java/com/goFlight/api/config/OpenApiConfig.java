package com.goFlight.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String SECURITY_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI goFlightOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("goFlight Push API")
                        .version("1.0")
                        .description("""
                                goFlight 推送测试后端。

                                - 设备上报的是 **Expo Push Token**（`ExponentPushToken[...]`），不是 FCM/APNs 的 deviceToken；
                                  服务端存 token 是为了"发给谁"，客户端 deviceId 只是为了幂等替换与去重。
                                - 除换 token 接口外，所有 /api/** 都要 `Authorization: Bearer <jwt>`：
                                  先调 `POST /api/auth/token`（body 传 `{"apiKey":"dev-goflight-key"}`），
                                  再点右上角 **Authorize** 填入返回的 token。
                                - 所有发送接口都由服务端调用 https://exp.host/--/api/v2/push/send，客户端不再自己发推送。
                                - `status:"ok"` 只代表 Expo/FCM 已受理，是否到达要看 /api/push/receipts 回执。
                                """))
                .components(new Components().addSecuritySchemes(SECURITY_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("POST /api/auth/token 换取的 JWT，有效期默认 24 小时")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME));
    }
}
