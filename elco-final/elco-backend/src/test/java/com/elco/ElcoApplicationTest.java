package com.elco;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class ElcoApplicationTest {
    @Test
    void contextLoads() {
        // Spring context loads successfully
    }
}
