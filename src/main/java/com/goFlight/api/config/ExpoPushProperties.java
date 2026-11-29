package com.goFlight.api.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Expo Push API 的配置。
 * 生产环境建议在 Expo 控制台开启 "Enhanced Security"，并在这里配置 accessToken（Bearer），
 * 这样即使推送 token 泄露，别人也无法代替你的项目发推送。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app.expo.push")
public class ExpoPushProperties {

    /** https://exp.host 或 https://exp.host/--/api/v2 的前缀，默认官方地址 */
    private String baseUrl = "https://exp.host";

    /** 可选。Expo 项目的推送 access token，留空表示不带 Authorization */
    private String accessToken;
}
