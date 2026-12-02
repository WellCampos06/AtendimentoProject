package com.atendimento.project.controller;

import com.atendimento.project.dto.LoginRequest;
import com.atendimento.project.dto.RegisterRequest;
import com.atendimento.project.dto.TokenResponse;
import com.atendimento.project.dto.UserResponse;
import com.atendimento.project.service.AuthService;
import com.atendimento.project.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;
    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@RequestBody @Valid RegisterRequest request) {
        return userService.registerClient(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@RequestBody @Valid LoginRequest request) {
        return authService.login(request);
    }
}
