package com.atendimento.project.dto;

import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.search.SolicitationDocument;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SolicitationSummaryResponse(
        Long id,
        String title,
        ServiceType serviceType,
        SolicitationStatus status,
        Priority priority,
        String city,
        String state,
        Double estimatedValue,
        LocalDate preferredDate,
        LocalDateTime createdAt
) {
    public static SolicitationSummaryResponse from(SolicitationDocument d) {
        return new SolicitationSummaryResponse(d.getId(), d.getTitle(), d.getServiceType(), d.getStatus(),
                d.getPriority(), d.getCity(), d.getState(), d.getEstimatedValue(), d.getPreferredDate(), d.getCreatedAt());
    }
}
