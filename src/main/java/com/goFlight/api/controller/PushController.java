package com.goFlight.api.controller;

import com.goFlight.api.dto.push.ExpoMessage;
import com.goFlight.api.dto.push.PushResponse;
import com.goFlight.api.dto.push.PushSendRequest;
import com.goFlight.api.dto.push.PushTestRequest;
import com.goFlight.api.dto.push.ReceiptRequest;
import com.goFlight.api.entity.DeviceToken;
import com.goFlight.api.repository.DeviceTokenRepository;
import com.goFlight.api.service.ExpoPushService;


import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "推送", description = "服务端统一发起推送（客户端不再自己 POST Expo）")
@RestController
@RequestMapping("/api/push")
@RequiredArgsConstructor
public class PushController {

    private final ExpoPushService pushService;
    private final DeviceTokenRepository deviceTokenRepository;

    @Operation(summary = "给已注册设备发一条测试推送",
            description = "不传 deviceId 时发给所有 enabled 设备。Android 固定使用 default 渠道（importance=MAX）。")
    @PostMapping("/test")
    public PushResponse test(@Valid @RequestBody PushTestRequest request) {
        List<DeviceToken> targets = resolveTargets(request.deviceId());
        List<ExpoMessage> messages = targets.stream()
                .map(device -> new ExpoMessage(
                        device.getPushToken(),
                        request.title(),
                        request.body(),
                        "default",
                        "default",
                        null,
                        request.data()))
                .toList();

        return PushResponse.of(messages.size(), pushService.send(messages));
    }

    @Operation(summary = "按 token 直接发（调试用）",
            description = "不查设备表，适合 Postman 里临时验证某个 token 是否有效。")
    @PostMapping("/send")
    public PushResponse send(@Valid @RequestBody PushSendRequest request) {
        String channelId = (request.channelId() == null || request.channelId().isBlank())
                ? "default" : request.channelId();

        List<ExpoMessage> messages = request.to().stream()
                .map(token -> new ExpoMessage(token, request.title(), request.body(),
                        channelId, "default", null, request.data()))
                .toList();

        return PushResponse.of(messages.size(), pushService.send(messages));
    }

    @Operation(summary = "查询送达回执",
            description = "Expo 建议票据产生后至少等一段时间再查；回执里的 DeviceNotRegistered 表示 token 已失效。")
    @PostMapping("/receipts")
    public Map<String, Object> receipts(@Valid @RequestBody ReceiptRequest request) {
        return pushService.getReceipts(request.ids());
    }

    private List<DeviceToken> resolveTargets(String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            List<DeviceToken> enabled = deviceTokenRepository.findByEnabledTrue();
            if (enabled.isEmpty()) {
                throw new IllegalArgumentException("没有已注册设备，先调用 POST /api/devices 上报 pushToken");
            }
            return enabled;
        }

        DeviceToken device = deviceTokenRepository.findByDeviceId(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("设备不存在: " + deviceId));
        if (!device.isEnabled()) {
            throw new IllegalArgumentException("设备已停用: " + deviceId);
        }
        return List.of(device);
    }
}
