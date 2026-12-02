package com.atendimento.project.service;

import com.atendimento.project.audit.Audit;
import com.atendimento.project.dto.CreateUserRequest;
import com.atendimento.project.dto.RegisterRequest;
import com.atendimento.project.dto.UserResponse;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.exception.ApiException;
import com.atendimento.project.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse registerClient(RegisterRequest request) {
        User user = save(request.name(), request.email(), request.password(), Role.CLIENT, Set.of());
        return UserResponse.from(user);
    }

    @Audit("CREATE_INTERNAL_USER")
    @Transactional
    public UserResponse createInternalUser(CreateUserRequest request) {
        if (request.role() == Role.CLIENT) {
            throw ApiException.unprocessable("Clientes devem se cadastrar por POST /auth/register");
        }

        Set<String> states = Set.of();
        if (request.role() == Role.ANALYST) {
            states = normalizeStates(request.coverageStates());
            if (states.isEmpty()) {
                throw ApiException.unprocessable("Informe ao menos uma UF em coverageStates para o ANALYST");
            }
        }

        User user = save(request.name(), request.email(), request.password(), request.role(), states);
        return UserResponse.from(user);
    }

    private User save(String name, String email, String rawPassword, Role role, Set<String> states) {
        String normalizedEmail = email.strip().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw ApiException.conflict("E-mail já cadastrado");
        }
        User user = new User(name.strip(), normalizedEmail, passwordEncoder.encode(rawPassword), role, states);
        return userRepository.save(user);
    }

    private Set<String> normalizeStates(Set<String> states) {
        if (states == null) {
            return Set.of();
        }
        return states.stream().map(s -> s.strip().toUpperCase()).collect(Collectors.toSet());
    }
}
