package com.kaif.rediscache;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.redis.core.StringRedisTemplate;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:rediscachetest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.data.redis.repositories.enabled=false",
        "app.jwt.secret=test-secret-key-that-is-long-enough-for-hmac-sha",
        "app.jwt.expiration-ms=3600000",
        "app.cache.product-ttl-seconds=60"
})
class RedisCacheServiceApplicationTests {

    @MockBean
    private StringRedisTemplate redisTemplate;

    @Test
    void contextLoads() {
        assertThat(redisTemplate).isNotNull();
    }
}
