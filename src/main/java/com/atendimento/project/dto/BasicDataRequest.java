package com.atendimento.project.dto;

import com.atendimento.project.entity.enums.ServiceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BasicDataRequest(
        @NotNull ServiceType serviceType,
        @NotBlank @Size(min = 3, max = 80) String title,
        @NotBlank @Size(min = 20, max = 1000) String description
) {
    public BasicDataRequest {
        title = title == null ? null : title.strip();
        description = description == null ? null : description.strip();
    }
}
