package com.kaif.rediscache.service;

import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);
    private static final String TOKEN_KEY_PREFIX = "auth:token:";

    private final StringRedisTemplate redisTemplate;
    private final Duration tokenTtl;

    public SessionService(StringRedisTemplate redisTemplate,
                          @Value("${app.jwt.expiration-ms}") long tokenExpirationMillis) {
        this.redisTemplate = redisTemplate;
        this.tokenTtl = Duration.ofMillis(tokenExpirationMillis);
    }

    public void storeToken(String token, String username) {
        redisTemplate.opsForValue().set(tokenKey(token), username, tokenTtl);
        log.info("Stored active JWT session for username={} in Redis", username);
    }

    public Optional<String> getUsernameForToken(String token) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(tokenKey(token)));
    }

    public boolean isTokenActive(String token) {
        return getUsernameForToken(token).isPresent();
    }

    public void revokeToken(String token) {
        redisTemplate.delete(tokenKey(token));
        log.info("Revoked JWT session in Redis");
    }

    public String tokenKey(String token) {
        return TOKEN_KEY_PREFIX + token;
    }
}
