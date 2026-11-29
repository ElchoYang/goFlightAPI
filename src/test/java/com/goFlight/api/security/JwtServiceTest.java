package com.goFlight.api.security;

import com.goFlight.api.config.JwtProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** 不启动 Spring 上下文，专测签发/校验的边界 */
class JwtServiceTest {

    private JwtService service(long ttlMs) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("unit-test-secret-key-must-be-32-bytes-long!");
        properties.setExpirationMs(ttlMs);
        return new JwtService(properties);
    }

    @Test
    void issueThenParseReturnsSubject() {
        JwtService jwtService = service(60_000);
        Optional<Claims> claims = jwtService.parse(jwtService.issue("client-a"));
        assertThat(claims).isPresent();
        assertThat(claims.get().getSubject()).isEqualTo("client-a");
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = service(60_000).issue("client-a");
        assertThat(service(60_000).parse(token + "x")).isEmpty();
    }

    @Test
    void wrongSecretIsRejected() {
        String token = service(60_000).issue("client-a");
        JwtProperties other = new JwtProperties();
        other.setSecret("another-secret-key-also-at-least-32-bytes!");
        other.setExpirationMs(60_000);
        assertThat(new JwtService(other).parse(token)).isEmpty();
    }
}
