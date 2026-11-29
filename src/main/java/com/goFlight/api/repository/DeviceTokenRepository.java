package com.goFlight.api.repository;

import com.goFlight.api.entity.DeviceToken;


import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, Long> {

    Optional<DeviceToken> findByDeviceId(String deviceId);

    List<DeviceToken> findByEnabledTrue();

    Optional<DeviceToken> findFirstByPushToken(String pushToken);
}
