package com.greenpulse.service;

import com.greenpulse.config.JwtService;
import com.greenpulse.dto.AuthDtos.*;
import com.greenpulse.model.Role;
import com.greenpulse.model.User;
import com.greenpulse.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       AuditLogService auditLogService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));

        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditLogService.log("USER_LOGIN_FAILED", "USER", request.username(), "Invalid credentials", "DENIED");
            throw new IllegalArgumentException("Invalid username or password");
        }

        String token = jwtService.generateToken(user);
        auditLogService.log("USER_LOGIN", "USER", String.valueOf(user.getId()), "Authenticated as " + user.getRole());
        return new AuthResponse(token, user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), user.getRole().name());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username().trim())) {
            throw new IllegalArgumentException("Username is already registered");
        }
        if (userRepository.existsByEmail(request.email().trim().toLowerCase())) {
            throw new IllegalArgumentException("Email is already registered");
        }

        Role role = Role.DEVELOPER;
        if (request.role() != null && !request.role().isBlank()) {
            try {
                role = Role.valueOf(request.role().trim().toUpperCase());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Unsupported role: " + request.role());
            }
        }

        User user = new User();
        user.setUsername(request.username().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setEnabled(true);

        User saved = userRepository.save(user);
        auditLogService.log("USER_REGISTERED", "USER", String.valueOf(saved.getId()), "Registered user " + saved.getUsername() + " with role " + saved.getRole());
        String token = jwtService.generateToken(saved);
        return new AuthResponse(token, saved.getId(), saved.getUsername(), saved.getEmail(), saved.getFullName(), saved.getRole().name());
    }

    public UserProfileResponse getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        return new UserProfileResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), user.getRole().name(), user.isEnabled());
    }

    public List<UserProfileResponse> listUsers() {
        return userRepository.findAll().stream()
                .map(u -> new UserProfileResponse(u.getId(), u.getUsername(), u.getEmail(), u.getFullName(), u.getRole().name(), u.isEnabled()))
                .toList();
    }
}
