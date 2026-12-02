package com.atendimento.project.dto;

public record TokenResponse(
        String token,
        String type,
        long expiresInSeconds
) {
}
