package com.kaif.rediscache.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kaif.rediscache.dto.ProductResponse;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class CacheService {

    private static final Logger log = LoggerFactory.getLogger(CacheService.class);
    private static final String PRODUCT_KEY_PREFIX = "product:";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Duration productTtl;

    public CacheService(StringRedisTemplate redisTemplate,
                        ObjectMapper objectMapper,
                        @Value("${app.cache.product-ttl-seconds}") long productTtlSeconds) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.productTtl = Duration.ofSeconds(productTtlSeconds);
    }

    public Optional<ProductResponse> getProduct(Long productId) {
        String key = productKey(productId);
        try {
            String cachedJson = redisTemplate.opsForValue().get(key);

            if (cachedJson == null) {
                log.info("Redis cache MISS for key={}", key);
                return Optional.empty();
            }

            ProductResponse productResponse = objectMapper.readValue(cachedJson, ProductResponse.class);
            log.info("Redis cache HIT for key={}", key);
            return Optional.of(productResponse);
        } catch (JsonProcessingException ex) {
            log.warn("Redis cache value for key={} could not be deserialized. Evicting bad value.", key, ex);
            redisTemplate.delete(key);
            return Optional.empty();
        } catch (DataAccessException ex) {
            log.warn("Redis read failed for key={}. Falling back to MySQL.", key, ex);
            return Optional.empty();
        }
    }

    public void cacheProduct(ProductResponse productResponse) {
        String key = productKey(productResponse.id());
        try {
            String productJson = objectMapper.writeValueAsString(productResponse);
            redisTemplate.opsForValue().set(key, productJson, productTtl);
            log.info("Stored key={} in Redis with ttl={} seconds", key, productTtl.toSeconds());
        } catch (JsonProcessingException ex) {
            log.warn("Product id={} could not be serialized for Redis cache", productResponse.id(), ex);
        } catch (DataAccessException ex) {
            log.warn("Redis write failed for key={}. MySQL remains the source of truth.", key, ex);
        }
    }

    public void deleteProduct(Long productId) {
        String key = productKey(productId);
        try {
            redisTemplate.delete(key);
            log.info("Invalidated Redis key={}", key);
        } catch (DataAccessException ex) {
            log.warn("Redis delete failed for key={}. MySQL delete/update has already been applied.", key, ex);
        }
    }

    public String productKey(Long productId) {
        return PRODUCT_KEY_PREFIX + productId;
    }
}
