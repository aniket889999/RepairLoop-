package com.repairloop.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.repairloop.security.CurrentUser;
import com.repairloop.service.AuthService;
import com.repairloop.web.dto.AuthDtos.AuthResponse;
import com.repairloop.web.dto.AuthDtos.LoginRequest;
import com.repairloop.web.dto.AuthDtos.RegisterRequest;
import com.repairloop.web.dto.AuthDtos.UserDto;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return auth.register(req);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return auth.login(req);
    }

    @GetMapping("/me")
    public UserDto me() {
        return auth.me(CurrentUser.get().userId());
    }
}
