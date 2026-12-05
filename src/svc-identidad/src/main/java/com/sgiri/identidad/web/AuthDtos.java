package com.sgiri.identidad.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Email String username,
            @NotBlank String password) {
    }

    public record RefreshRequest(String refreshToken) {
    }

    public record TokenPair(String accessToken, String refreshToken, String tokenType,
                            long expiresIn, long refreshExpiresIn) {
    }

    public record UserResponse(String id, String username, String fullName, String role,
                               boolean active, List<String> permissions) {
    }

    public record ForgotRequest(@NotBlank @Email String email) {
    }

    public record ResetRequest(@NotBlank String token,
                               @NotBlank @Size(min = 12) String newPassword) {
    }
}
