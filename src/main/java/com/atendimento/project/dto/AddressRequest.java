package com.atendimento.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}", message = "CEP deve ter 8 dígitos (ex.: 01001-000)") String cep,
        @NotBlank @Size(min = 1, max = 20) String number,
        @Size(max = 100) String complement
) {
    public AddressRequest {
        cep = cep == null ? null : cep.strip();
        number = number == null ? null : number.strip();
        complement = complement == null || complement.isBlank() ? null : complement.strip();
    }

    public String cepDigits() {
        return cep.replace("-", "");
    }
}
