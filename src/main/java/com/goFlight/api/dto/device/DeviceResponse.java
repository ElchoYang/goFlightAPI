package com.goFlight.api.dto.device;

import com.goFlight.api.entity.DeviceToken;
import com.goFlight.api.entity.Platform;


import java.time.Instant;

/** 设备记录返回体（不直接暴露实体，避免以后加字段时改动面过大） */
public record DeviceResponse(
        Long id,
        String deviceId,
        String pushToken,
        String nativeToken,
        Platform platform,
        boolean enabled,
        String appVersion,
        Instant createdAt,
        Instant updatedAt
) {
    public static DeviceResponse from(DeviceToken d) {
        return new DeviceResponse(d.getId(), d.getDeviceId(), d.getPushToken(), d.getNativeToken(),
                d.getPlatform(), d.isEnabled(), d.getAppVersion(), d.getCreatedAt(), d.getUpdatedAt());
    }
}
