package com.goFlight.api.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置（对应 application.properties 里的 app.jwt.*）。
 * secret 必须 >= 32 字节，HS256 才有足够强度；production 请换成环境变量注入，不要进仓库。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {

    private String secret = "change-me-please-32-chars-minimum-secret-key";

    /** token 有效期，毫秒 */
    private long expirationMs = 86_400_000L;

    /** token 里记录的客户端标识（换 token 的那个人/那台机器） */
    private String issuer = "goFlightAPI";
}
