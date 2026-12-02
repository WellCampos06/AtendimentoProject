package com.atendimento.project.dto;

import com.atendimento.project.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record CreateUserRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Email @Size(max = 150) String email,
        @NotBlank @Size(min = 6, max = 100) String password,
        @NotNull Role role,
        Set<@Pattern(regexp = "[A-Za-z]{2}", message = "cada UF deve ter 2 letras") String> coverageStates
) {
}
