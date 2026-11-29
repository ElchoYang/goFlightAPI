package com.goFlight.api.dto.push;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** 给"某台已注册设备"或"所有启用设备"发一条测试推送 */
public record PushTestRequest(

        @NotBlank(message = "title 不能为空")
        @Size(max = 100)
        String title,

        @NotBlank(message = "body 不能为空")
        @Size(max = 500)
        String body,

        /** 可选：指定 deviceId；为空则发给所有 enabled=true 的设备 */
        @Size(max = 64)
        String deviceId,

        /** 可选：数据负载，客户端点击通知后从 content.data 读取（例如 {"screen":"MyTripsTab"}） */
        Map<String, Object> data
) {
}
