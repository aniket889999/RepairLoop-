package com.repairloop.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.repairloop.config.AppProperties;
import com.repairloop.security.CurrentUser;
import com.repairloop.service.AuthService;
import com.repairloop.service.EmailService;
import com.repairloop.web.dto.AuthDtos.AuthResponse;
import com.repairloop.web.dto.AuthDtos.ChangePasswordRequest;
import com.repairloop.web.dto.AuthDtos.ClientConfig;
import com.repairloop.web.dto.AuthDtos.ForgotPasswordRequest;
import com.repairloop.web.dto.AuthDtos.LoginRequest;
import com.repairloop.web.dto.AuthDtos.MessageResponse;
import com.repairloop.web.dto.AuthDtos.RegisterRequest;
import com.repairloop.web.dto.AuthDtos.ResetPasswordRequest;
import com.repairloop.web.dto.AuthDtos.UserDto;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService auth;
    private final EmailService email;
    private final AppProperties props;

    public AuthController(AuthService auth, EmailService email, AppProperties props) {
        this.auth = auth;
        this.email = email;
        this.props = props;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in (rate limited per IP; accounts lock after repeated failures)")
    public AuthResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return auth.login(req, http.getRemoteAddr());
    }

    @GetMapping("/me")
    public UserDto me() {
        return auth.me(CurrentUser.get().userId());
    }

    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke every token of the current user (sign out on all devices)")
    public void logoutAll() {
        auth.logoutEverywhere(CurrentUser.get().userId());
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password; other devices are signed out and a new token is returned")
    public AuthResponse changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        return auth.changePassword(CurrentUser.get().userId(), req);
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Email a one-time password-reset link (same response whether or not the email exists)")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest req, HttpServletRequest http) {
        auth.requestPasswordReset(req, http.getRemoteAddr());
        return new MessageResponse("If an account exists for that email, a reset link is on its way.");
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Set a new password using a reset link token")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest req, HttpServletRequest http) {
        auth.resetPassword(req, http.getRemoteAddr());
        return new MessageResponse("Your password has been reset. You can sign in now.");
    }

    @GetMapping("/config")
    @Operation(summary = "Public client settings (demo mode, email availability)")
    public ClientConfig config() {
        return new ClientConfig(props.seed().demoData(), email.isConfigured());
    }
}
