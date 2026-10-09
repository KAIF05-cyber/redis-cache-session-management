package com.kaif.rediscache.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.kaif.rediscache.dto.ProductResponse;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class CacheServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private ObjectMapper objectMapper;
    private CacheService cacheService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
        cacheService = new CacheService(redisTemplate, objectMapper, 300L);
    }

    @Test
    void getProductReturnsEmptyWhenRedisKeyIsMissing() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("product:1")).thenReturn(null);

        Optional<ProductResponse> result = cacheService.getProduct(1L);

        assertThat(result).isEmpty();
        verify(valueOperations).get("product:1");
    }

    @Test
    void getProductDeserializesCachedJson() throws Exception {
        ProductResponse response = productResponse();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("product:1")).thenReturn(objectMapper.writeValueAsString(response));

        Optional<ProductResponse> result = cacheService.getProduct(1L);

        assertThat(result).contains(response);
    }

    @Test
    void cacheProductStoresJsonWithConfiguredTtl() {
        ProductResponse response = productResponse();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        cacheService.cacheProduct(response);

        verify(valueOperations).set(
                org.mockito.ArgumentMatchers.eq("product:1"),
                org.mockito.ArgumentMatchers.contains("\"name\":\"Keyboard\""),
                org.mockito.ArgumentMatchers.eq(Duration.ofSeconds(300L))
        );
    }

    @Test
    void deleteProductDeletesProductKey() {
        cacheService.deleteProduct(1L);

        verify(redisTemplate).delete("product:1");
    }

    private ProductResponse productResponse() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 7, 20, 30);
        return new ProductResponse(
                1L,
                "Keyboard",
                "Mechanical keyboard",
                BigDecimal.valueOf(2499),
                "Accessories",
                10,
                now,
                now
        );
    }
}
