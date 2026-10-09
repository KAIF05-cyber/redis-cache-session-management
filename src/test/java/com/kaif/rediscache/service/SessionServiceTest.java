package com.kaif.rediscache.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

@ExtendWith(MockitoExtension.class)
class SessionServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private SessionService sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new SessionService(redisTemplate, 1000L);
    }

    @Test
    void storeTokenCreatesRedisSessionWithExpiration() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);

        sessionService.storeToken("jwt-token", "kaif");

        verify(valueOperations).set(
                eq("auth:token:jwt-token"),
                eq("kaif"),
                eq(Duration.ofMillis(1000L))
        );
    }

    @Test
    void getUsernameForTokenReturnsUsernameWhenTokenExists() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("auth:token:jwt-token")).thenReturn("kaif");

        Optional<String> username = sessionService.getUsernameForToken("jwt-token");

        assertThat(username).contains("kaif");
    }

    @Test
    void isTokenActiveReturnsFalseWhenRedisEntryExpiredOrMissing() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("auth:token:expired-token")).thenReturn(null);

        boolean active = sessionService.isTokenActive("expired-token");

        assertThat(active).isFalse();
    }

    @Test
    void revokeTokenDeletesRedisSession() {
        sessionService.revokeToken("jwt-token");

        verify(redisTemplate).delete("auth:token:jwt-token");
    }
}
