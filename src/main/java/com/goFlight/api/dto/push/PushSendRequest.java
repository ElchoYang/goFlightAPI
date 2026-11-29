package com.goFlight.api.dto.push;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

/** 直接按 token 发（调试 / 跨项目联调用），不依赖设备表 */
public record PushSendRequest(

        @NotEmpty(message = "to 不能为空")
        @Size(max = 100, message = "单次最多 100 个 token")
        List<@NotBlank @Size(max = 255) String> to,

        @NotBlank(message = "title 不能为空")
        @Size(max = 100)
        String title,

        @NotBlank(message = "body 不能为空")
        @Size(max = 500)
        String body,

        /** Android 渠道，建议固定传 default */
        @Size(max = 64)
        String channelId,

        Map<String, Object> data
) {
}
