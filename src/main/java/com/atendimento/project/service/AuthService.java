package com.atendimento.project.service;

import com.atendimento.project.dto.LoginRequest;
import com.atendimento.project.dto.TokenResponse;
import com.atendimento.project.entity.User;
import com.atendimento.project.exception.ApiException;
import com.atendimento.project.repository.UserRepository;
import com.atendimento.project.security.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email().strip().toLowerCase())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> ApiException.unauthorized("E-mail ou senha inválidos"));
        return tokenService.generate(user);
    }
}
