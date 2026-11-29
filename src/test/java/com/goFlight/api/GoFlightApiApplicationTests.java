package com.goFlight.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** 用 dev(H2) profile 启动上下文，确认 JPA / RestClient / springdoc 装配没问题 */
@SpringBootTest
@ActiveProfiles("dev")
class GoFlightApiApplicationTests {

    @Test
    void contextLoads() {
    }
}
