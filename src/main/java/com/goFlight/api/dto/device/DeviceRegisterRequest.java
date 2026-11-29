package com.goFlight.api.dto.device;

import com.goFlight.api.entity.Platform;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 设备上报请求。
 * pushToken 必须是 Expo 格式；deviceId 建议用客户端安装实例 ID。
 */
public record DeviceRegisterRequest(

        @NotBlank(message = "deviceId 不能为空")
        @Size(max = 64, message = "deviceId 最长 64 字符")
        String deviceId,

        @NotBlank(message = "pushToken 不能为空")
        @Size(max = 255)
        @Pattern(regexp = "^(Exponent|Expo)PushToken\\[.*]$",
                message = "pushToken 必须形如 ExponentPushToken[xxxxxxxx]")
        String pushToken,

        @NotNull(message = "platform 不能为空（ANDROID / IOS）")
        Platform platform,

        @Size(max = 255, message = "nativeToken 最长 255 字符")
        String nativeToken,

        @Size(max = 32, message = "appVersion 最长 32 字符")
        String appVersion
) {
}
