package com.kaif.rediscache.service;

import static org.mockito.Mockito.verify;

import com.kaif.rediscache.repository.UserRepository;
import com.kaif.rediscache.security.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private UserDetailsService userDetailsService;

    @Mock
    private JwtService jwtService;

    @Mock
    private SessionService sessionService;

    @Test
    void logoutRevokesJwtSessionInRedis() {
        AuthService authService = new AuthService(
                userRepository, passwordEncoder, authenticationManager,
                userDetailsService, jwtService, sessionService, false);

        authService.logout("jwt-token");

        verify(sessionService).revokeToken("jwt-token");
    }
}
