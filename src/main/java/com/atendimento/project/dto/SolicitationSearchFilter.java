package com.atendimento.project.dto;

import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record SolicitationSearchFilter(
        String q,
        SolicitationStatus status,
        ServiceType serviceType,
        Priority priority,
        String state,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
        Integer page,
        Integer size,
        String sort
) {
    public static final int DEFAULT_SIZE = 10;
    public static final int MAX_SIZE = 100;

    public SolicitationSearchFilter {
        page = page == null || page < 0 ? 0 : page;
        size = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        state = state == null || state.isBlank() ? null : state.strip().toUpperCase();
    }
}
