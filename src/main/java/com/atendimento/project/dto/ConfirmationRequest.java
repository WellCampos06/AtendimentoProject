package com.atendimento.project.dto;

import com.atendimento.project.entity.enums.Priority;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ConfirmationRequest(
        @NotNull Priority priority,
        @NotNull @FutureOrPresent(message = "não pode estar no passado") LocalDate preferredDate,
        @NotNull @PositiveOrZero
        @Digits(integer = 10, fraction = 2, message = "deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal estimatedValue,
        @NotNull @AssertTrue(message = "os termos devem ser aceitos") Boolean termsAccepted
) {
    public static final BigDecimal MIN_VALUE_FOR_HIGH = new BigDecimal("100");

    @JsonIgnore
    @AssertTrue(message = "para prioridade HIGH o estimatedValue deve ser no mínimo 100")
    public boolean isEstimatedValueValidForPriority() {
        if (priority != Priority.HIGH || estimatedValue == null) {
            return true;
        }
        return estimatedValue.compareTo(MIN_VALUE_FOR_HIGH) >= 0;
    }
}
