package com.repairloop.service;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.repairloop.common.ApiException;
import com.repairloop.domain.Role;
import com.repairloop.domain.Technician;
import com.repairloop.domain.User;
import com.repairloop.repository.TechnicianRepository;
import com.repairloop.repository.UserRepository;
import com.repairloop.security.JwtService;
import com.repairloop.web.dto.AuthDtos.AuthResponse;
import com.repairloop.web.dto.AuthDtos.LoginRequest;
import com.repairloop.web.dto.AuthDtos.RegisterRequest;
import com.repairloop.web.dto.AuthDtos.UserDto;

@Service
public class AuthService {

    private final UserRepository users;
    private final TechnicianRepository technicians;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthService(UserRepository users, TechnicianRepository technicians, PasswordEncoder encoder,
                       JwtService jwt) {
        this.users = users;
        this.technicians = technicians;
        this.encoder = encoder;
        this.jwt = jwt;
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

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest req) {
        User user = users.findByEmailIgnoreCase(req.email().trim())
                .filter(u -> encoder.matches(req.password(), u.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (!user.isEnabled()) {
            throw ApiException.forbidden("This account has been disabled by an administrator");
        }
        return new AuthResponse(jwt.issue(user), jwt.ttlSeconds(), me(user));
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
