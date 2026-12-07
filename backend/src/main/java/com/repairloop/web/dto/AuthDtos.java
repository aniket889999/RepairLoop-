package com.repairloop.web.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import com.repairloop.domain.DeviceCategory;
import com.repairloop.domain.RepairCategory;
import com.repairloop.domain.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8-72 characters") String password,
            @Pattern(regexp = "^$|^[0-9+\\- ]{7,20}$", message = "is not a valid phone number") String phone,
            @NotNull Role role,
            // Technician-only fields
            @Size(max = 120) String businessName,
            @Size(max = 80) String city,
            Double latitude,
            Double longitude,
            Set<RepairCategory> skills,
            Set<DeviceCategory> deviceCategories,
            Integer yearsExperience,
            BigDecimal labourRate) {
    }

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record UserDto(Long id, String fullName, String email, String phone, Role role, boolean enabled,
                          LocalDateTime createdAt, Long technicianId) {
    }

    public record AuthResponse(String token, long expiresInSeconds, UserDto user) {
    }

    public record ForgotPasswordRequest(@NotBlank @Email String email) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 200) String token,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8-72 characters") String newPassword) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "must be 8-72 characters") String newPassword) {
    }

    public record MessageResponse(String message) {
    }

    /** Public client configuration. */
    public record ClientConfig(boolean demoMode, boolean emailEnabled) {
    }
}
