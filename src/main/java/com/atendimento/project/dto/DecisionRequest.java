package com.atendimento.project.dto;

import com.atendimento.project.entity.enums.Decision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @NotNull Decision decision,
        @NotBlank @Size(min = 10, max = 1000) String comment
) {
    public DecisionRequest {
        comment = comment == null ? null : comment.strip();
    }
}
