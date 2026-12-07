package com.repairloop.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.config.AppProperties;
import com.repairloop.domain.PasswordResetToken;
import com.repairloop.domain.Role;
import com.repairloop.domain.Technician;
import com.repairloop.domain.User;
import com.repairloop.repository.PasswordResetTokenRepository;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.security.JwtService;
import com.repairloop.security.RateLimiter;
import com.repairloop.web.dto.AuthDtos.AuthResponse;
import com.repairloop.web.dto.AuthDtos.ChangePasswordRequest;
import com.repairloop.web.dto.AuthDtos.ForgotPasswordRequest;
import com.repairloop.web.dto.AuthDtos.ResetPasswordRequest;
import com.repairloop.web.dto.AuthDtos.LoginRequest;
import com.repairloop.web.dto.AuthDtos.RegisterRequest;
import com.repairloop.web.dto.AuthDtos.UserDto;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final TechnicianRepository technicians;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final PasswordResetTokenRepository resetTokens;
    private final RateLimiter rateLimiter;
    private final EmailService email;
    private final AppProperties props;
    private final AppProperties.Security sec;
    /** Hash of a random string, checked when the email is unknown so both paths cost the same. */
    private final String dummyHash;

    public AuthService(UserRepository users, TechnicianRepository technicians, PasswordEncoder encoder,
                       JwtService jwt, PasswordResetTokenRepository resetTokens, RateLimiter rateLimiter,
                       EmailService email, AppProperties props) {
        this.users = users;
        this.technicians = technicians;
        this.encoder = encoder;
        this.jwt = jwt;
        this.resetTokens = resetTokens;
        this.rateLimiter = rateLimiter;
        this.email = email;
        this.props = props;
        this.sec = props.security();
        this.dummyHash = encoder.encode(randomToken());
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() == Role.ADMIN) {
            throw ApiException.forbidden("Admin accounts cannot be self-registered");
        }
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPhone(req.phone());
        user.setRole(req.role());
        user.setPasswordHash(encoder.encode(req.password()));
        users.save(user);

        Long technicianId = null;
        if (req.role() == Role.TECHNICIAN) {
            Technician t = new Technician();
            t.setUser(user);
            t.setBusinessName(req.businessName() == null || req.businessName().isBlank()
                    ? user.getFullName() + " Repairs" : req.businessName().trim());
            t.setCity(req.city());
            t.setLatitude(req.latitude());
            t.setLongitude(req.longitude());
            t.setYearsExperience(req.yearsExperience() == null ? 0 : req.yearsExperience());
            t.setLabourRate(req.labourRate() == null ? BigDecimal.valueOf(500) : req.labourRate());
            if (req.skills() != null && !req.skills().isEmpty()) {
                t.setSkills(EnumSet.copyOf(req.skills()));
            }
            if (req.deviceCategories() != null && !req.deviceCategories().isEmpty()) {
                t.setDeviceCategories(EnumSet.copyOf(req.deviceCategories()));
            }
            technicianId = technicians.save(t).getId();
        }
        return new AuthResponse(jwt.issue(user), jwt.ttlSeconds(), DtoMapper.user(user, technicianId));
    }

    /**
     * Signs a user in. Attempts are rate limited per client IP, and an account is locked for
     * a while after too many consecutive wrong passwords. Failed attempts must be persisted,
     * so the transaction is not rolled back when the login is rejected.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest req, String clientIp) {
        rateLimiter.check("login:" + clientIp, sec.loginAttemptsPerIp(), Duration.ofMinutes(sec.rateWindowMinutes()));
        LocalDateTime now = LocalDateTime.now();
        User user = users.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        if (user == null) {
            encoder.matches(req.password(), dummyHash);     // same work as a real check: no timing oracle
            throw invalidCredentials();
        }
        if (user.isLocked(now)) {
            throw new ApiException(HttpStatus.LOCKED, "Too many failed sign-in attempts. This account is locked until "
                    + user.getLockedUntil().withNano(0).toLocalTime() + " (server time). You can also reset your password.");
        }
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            int failures = user.getFailedLoginAttempts() + 1;
            if (failures >= sec.maxFailedLogins()) {
                user.setLockedUntil(now.plusMinutes(sec.lockMinutes()));
                user.setFailedLoginAttempts(0);
                log.warn("Account {} locked for {} minutes after {} failed sign-ins", user.getId(), sec.lockMinutes(),
                        failures);
            } else {
                user.setFailedLoginAttempts(failures);
            }
            throw invalidCredentials();
        }
        if (!user.isEnabled()) {
            throw ApiException.forbidden("This account has been disabled by an administrator");
        }
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        return new AuthResponse(jwt.issue(user), jwt.ttlSeconds(), me(user));
    }

    /** Revokes every token issued to the user so far (sign out on all devices). */
    @Transactional
    public void logoutEverywhere(Long userId) {
        load(userId).revokeTokens();
    }

    /** Changes the password, signs out other devices and returns a fresh token for this one. */
    @Transactional
    public AuthResponse changePassword(Long userId, ChangePasswordRequest req) {
        User user = load(userId);
        if (!encoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("The current password is incorrect");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw ApiException.badRequest("The new password must be different from the current one");
        }
        user.setPasswordHash(encoder.encode(req.newPassword()));
        user.revokeTokens();
        users.flush();
        email.send(user.getEmail(), "Your RepairLoop password was changed", passwordChangedBody(user));
        return new AuthResponse(jwt.issue(user), jwt.ttlSeconds(), me(user));
    }

    /**
     * Emails a one-time reset link. The response never reveals whether the address is
     * registered. Only a hash of the token is stored, and older links stop working.
     */
    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest req, String clientIp) {
        rateLimiter.check("reset:" + clientIp, sec.resetRequestsPerIp(), Duration.ofMinutes(sec.rateWindowMinutes()));
        users.findByEmailIgnoreCase(req.email().trim()).filter(User::isEnabled).ifPresent(user -> {
            LocalDateTime now = LocalDateTime.now();
            resetTokens.invalidateAllForUser(user.getId(), now);
            String token = randomToken();
            PasswordResetToken t = new PasswordResetToken();
            t.setUser(user);
            t.setTokenHash(sha256(token));
            t.setExpiresAt(now.plusMinutes(sec.resetTokenMinutes()));
            resetTokens.save(t);
            String link = props.publicUrl().replaceAll("/+$", "") + "/reset-password?token=" + token;
            email.send(user.getEmail(), "Reset your RepairLoop password", """
                    Hi %s,

                    We received a request to reset your RepairLoop password. Open this link to choose a new one:

                    %s

                    The link works once and expires in %d minutes. If you did not ask for this, ignore this email;                     your password stays the same.

                    — RepairLoop""".formatted(user.getFullName(), link, sec.resetTokenMinutes()));
        });
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void resetPassword(ResetPasswordRequest req, String clientIp) {
        rateLimiter.check("reset:" + clientIp, sec.resetRequestsPerIp() * 2, Duration.ofMinutes(sec.rateWindowMinutes()));
        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken t = resetTokens.findByTokenHash(sha256(req.token().trim()))
                .filter(x -> x.isUsable(now))
                .orElseThrow(() -> ApiException.badRequest("This reset link is invalid or has expired. Request a new one."));
        User user = t.getUser();
        t.setUsedAt(now);
        user.setPasswordHash(encoder.encode(req.newPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.revokeTokens();
        email.send(user.getEmail(), "Your RepairLoop password was changed", passwordChangedBody(user));
    }

    private static String passwordChangedBody(User user) {
        return """
                Hi %s,

                The password of your RepairLoop account was just changed, and you were signed out on other devices.
                If this was not you, reset your password immediately and contact support.

                — RepairLoop""".formatted(user.getFullName());
    }

    private User load(Long userId) {
        return users.findById(userId).orElseThrow(() -> ApiException.notFound("User", userId));
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Transactional(readOnly = true)
    public UserDto me(Long userId) {
        return me(users.findById(userId).orElseThrow(() -> ApiException.notFound("User", userId)));
    }

    private UserDto me(User user) {
        Long techId = user.getRole() == Role.TECHNICIAN
                ? technicians.findByUserId(user.getId()).map(Technician::getId).orElse(null) : null;
        return DtoMapper.user(user, techId);
    }
}
