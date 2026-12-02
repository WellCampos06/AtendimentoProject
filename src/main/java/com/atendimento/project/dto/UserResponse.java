package com.atendimento.project.dto;

import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Role;

import java.time.LocalDateTime;
import java.util.Set;

public record UserResponse(
        Long id,
        String name,
        String email,
        Role role,
        Set<String> coverageStates,
        LocalDateTime createdAt
) implements Identifiable {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                Set.copyOf(user.getCoverageStates()), user.getCreatedAt());
    }
}
