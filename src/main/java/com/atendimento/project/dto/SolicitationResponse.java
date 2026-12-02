package com.atendimento.project.dto;

import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record SolicitationResponse(
        Long id,
        Long ownerId,
        SolicitationStatus status,
        int currentStep,
        ServiceType serviceType,
        String title,
        String description,
        String cep,
        String street,
        String neighborhood,
        String city,
        String state,
        String number,
        String complement,
        Priority priority,
        LocalDate preferredDate,
        BigDecimal estimatedValue,
        Boolean termsAccepted,
        String decisionComment,
        Long decidedById,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime submittedAt,
        LocalDateTime decidedAt
) implements Identifiable {
    public static SolicitationResponse from(Solicitation s) {
        return new SolicitationResponse(
                s.getId(), s.getOwner().getId(), s.getStatus(), s.getCurrentStep(),
                s.getServiceType(), s.getTitle(), s.getDescription(),
                s.getCep(), s.getStreet(), s.getNeighborhood(), s.getCity(), s.getState(), s.getNumber(), s.getComplement(),
                s.getPriority(), s.getPreferredDate(), s.getEstimatedValue(), s.getTermsAccepted(),
                s.getDecisionComment(), s.getDecidedBy() != null ? s.getDecidedBy().getId() : null,
                s.getCreatedAt(), s.getUpdatedAt(), s.getSubmittedAt(), s.getDecidedAt()
        );
    }
}
