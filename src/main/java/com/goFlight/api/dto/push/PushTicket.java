package com.goFlight.api.dto.push;

import java.util.Map;

/**
 * Expo 返回的推送票据。
 * status=ok 只表示"已受理"，是否送达要看回执（receipts）。
 */
public record PushTicket(
        String id,
        String status,
        String message,
        Map<String, Object> details
) {
}
