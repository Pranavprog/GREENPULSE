package com.greenpulse.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank String username,
            @NotBlank String password
    ) {}

    public record RegisterRequest(
            @NotBlank @Size(min = 3, max = 80) String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Size(min = 6, max = 100) String password,
            String role
    ) {}

    public record AuthResponse(
            String token,
            Long userId,
            String username,
            String email,
            String fullName,
            String role
    ) {}

    public record UserProfileResponse(
            Long id,
            String username,
            String email,
            String fullName,
            String role,
            boolean enabled
    ) {}
}
