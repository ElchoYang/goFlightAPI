package com.goFlight.api.controller;

import com.goFlight.api.dto.device.DeviceRegisterRequest;
import com.goFlight.api.dto.device.DeviceResponse;
import com.goFlight.api.service.DeviceService;


import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "设备", description = "推送 token 的注册与维护")
@RestController
@RequestMapping("/api/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;

    @Operation(summary = "上报设备推送 token（幂等）",
            description = "App 拿到 ExponentPushToken 后调用。同一 deviceId 重复调用只会更新 token，不会新增记录。")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DeviceResponse register(@Valid @RequestBody DeviceRegisterRequest request) {
        return DeviceResponse.from(deviceService.upsert(request));
    }

    @Operation(summary = "列出已启用的设备", description = "调试用：确认哪些设备会被 /api/push/test 命中")
    @GetMapping
    public List<DeviceResponse> list() {
        return deviceService.listAll().stream().map(DeviceResponse::from).toList();
    }

    @Operation(summary = "停用某台设备", description = "逻辑停用，不删数据；之后不再给它发推送")
    @DeleteMapping("/{deviceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@PathVariable String deviceId) {
        deviceService.disable(deviceId);
    }
}
