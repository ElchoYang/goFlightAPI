package com.goFlight.api.dto.push;

import java.util.Map;

/**
 * 一条 Expo 推送消息（对应 https://exp.host/--/api/v2/push/send 的单条结构）。
 * 注意 channelId 是 Android 专用：不传会落到 expo 的 fallback 渠道，横幅/声音不可控。
 */
public record ExpoMessage(
        String to,
        String title,
        String body,
        String channelId,
        String sound,
        Integer badge,
        Map<String, Object> data
) {
}
