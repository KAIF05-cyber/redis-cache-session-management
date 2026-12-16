package com.kaif.rediscache.service;

import com.kaif.rediscache.dto.AuthResponse;
import com.kaif.rediscache.dto.LoginRequest;
import com.kaif.rediscache.dto.RegisterRequest;
import com.kaif.rediscache.dto.UserResponse;
import com.kaif.rediscache.entity.Role;
import com.kaif.rediscache.entity.User;
import com.kaif.rediscache.exception.DuplicateResourceException;
import com.kaif.rediscache.repository.UserRepository;
import com.kaif.rediscache.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final SessionService sessionService;
    private final boolean allowAdminRegistration;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       UserDetailsService userDetailsService,
                       JwtService jwtService,
                       SessionService sessionService,
                       @Value("${app.security.allow-admin-registration:false}") boolean allowAdminRegistration) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
        this.sessionService = sessionService;
        this.allowAdminRegistration = allowAdminRegistration;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new DuplicateResourceException("Username is already taken");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new DuplicateResourceException("Email is already registered");
        }

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(resolveRole(request.role()));

        return UserResponse.from(userRepository.save(user));
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password())
        );

        UserDetails userDetails = userDetailsService.loadUserByUsername(request.username());
        String token = jwtService.generateToken(userDetails);
        sessionService.storeToken(token, userDetails.getUsername());
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMillis());
    }

    /**
     * Logs the user out by revoking the JWT session stored in Redis.
     * After this call the same token is no longer accepted, because
     * JwtAuthenticationFilter only authenticates tokens that are still
     * active in Redis (SessionService.isTokenActive).
     */
    public void logout(String token) {
        sessionService.revokeToken(token);
    }

    private Role resolveRole(Role requestedRole) {
        if (allowAdminRegistration && requestedRole != null) {
            return requestedRole;
        }
        return Role.USER;
    }
}
