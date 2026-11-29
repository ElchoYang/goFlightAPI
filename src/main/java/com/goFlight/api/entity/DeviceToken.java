package com.goFlight.api.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 一台设备的推送目标记录。
 *
 * <p>为什么主键式的东西是 {@code deviceId} 而不是 token：
 * pushToken（ExponentPushToken）会随"清除数据 / 重装 / FCM token 轮换 / 换设备"而变化，
 * 如果拿 token 当唯一键，同一个安装会被写成多行；而 deviceId 由客户端安装实例生成，相对稳定。
 * 所以：deviceId 用来"认人"，pushToken 用来"发信"，两者都要存。
 */
@Entity
@Table(
        name = "device_token",
        uniqueConstraints = @UniqueConstraint(name = "uk_device_token_device_id", columnNames = "device_id"),
        indexes = {
                @Index(name = "idx_device_token_push_token", columnList = "push_token"),
                @Index(name = "idx_device_token_enabled", columnList = "enabled")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 客户端安装实例 ID（RN 端生成后持久化），同一台机器重装会变 */
    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    /** ExponentPushToken[...]，服务端发推送时用的地址 */
    @Column(name = "push_token", nullable = false, length = 255)
    private String pushToken;

    /** 可选：FCM / APNs 原生 token。只有将来绕过 Expo 直连 FCM/APNs 时才用得到，平时留空即可 */
    @Column(name = "native_token", length = 255)
    private String nativeToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Platform platform;

    /** 收到 DeviceNotRegistered 等错误时置 false，不再给它发 */
    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "app_version", length = 32)
    private String appVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
