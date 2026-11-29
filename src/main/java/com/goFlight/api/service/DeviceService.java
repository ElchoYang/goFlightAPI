package com.goFlight.api.service;

import com.goFlight.api.dto.device.DeviceRegisterRequest;
import com.goFlight.api.entity.DeviceToken;
import com.goFlight.api.repository.DeviceTokenRepository;


import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceTokenRepository repository;

    /**
     * 幂等上报：同一个 deviceId 重复上报时更新 token（FCM/Expo token 会轮换），不会产生新行。
     * 若设备重装导致 deviceId 变了但 pushToken 没变，也复用旧的 token 行——
     * 同一个 pushToken 就是同一个投递地址，留两行会把同一条推送发两遍。
     */
    @Transactional
    public DeviceToken upsert(DeviceRegisterRequest request) {
        DeviceToken device = repository.findByDeviceId(request.deviceId())
                .or(() -> repository.findFirstByPushToken(request.pushToken()))
                .orElseGet(DeviceToken::new);

        device.setDeviceId(request.deviceId());
        device.setPushToken(request.pushToken());
        device.setPlatform(request.platform());
        device.setNativeToken(request.nativeToken());
        device.setAppVersion(request.appVersion());
        device.setEnabled(true); // 重新上报视为重新可用

        return repository.save(device);
    }

    @Transactional(readOnly = true)
    public List<DeviceToken> listEnabled() {
        return repository.findByEnabledTrue();
    }

    @Transactional(readOnly = true)
    public List<DeviceToken> listAll() {
        return repository.findAll();
    }

    @Transactional
    public void disable(String deviceId) {
        repository.findByDeviceId(deviceId).ifPresent(d -> {
            d.setEnabled(false);
            repository.save(d);
        });
    }

    /** 收到 DeviceNotRegistered 回执时调用，避免继续给失效 token 发 */
    @Transactional
    public void disableByPushToken(String pushToken) {
        repository.findFirstByPushToken(pushToken).ifPresent(d -> {
            d.setEnabled(false);
            repository.save(d);
        });
    }
}
