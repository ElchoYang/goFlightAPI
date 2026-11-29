package com.goFlight.api.dto.push;

import java.util.List;

/** 发送结果：实际投出去的 target 数量 + Expo 返回的票据列表 */
public record PushResponse(
        int targets,
        List<PushTicket> tickets
) {
    public static PushResponse of(int targets, List<PushTicket> tickets) {
        return new PushResponse(targets, tickets);
    }
}
