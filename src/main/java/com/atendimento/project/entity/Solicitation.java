package com.atendimento.project.entity;

import com.atendimento.project.entity.enums.Decision;
import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.exception.ApiException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "solicitations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Solicitation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SolicitationStatus status;

    @Column(nullable = false)
    private int currentStep;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ServiceType serviceType;

    @Column(length = 80)
    private String title;

    @Column(length = 1000)
    private String description;

    @Column(length = 8)
    private String cep;
    private String street;
    private String neighborhood;
    private String city;

    @Column(length = 2)
    private String state;

    @Column(length = 20)
    private String number;

    @Column(length = 100)
    private String complement;

    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private Priority priority;

    private LocalDate preferredDate;

    @Column(precision = 12, scale = 2)
    private BigDecimal estimatedValue;

    private Boolean termsAccepted;

    @Column(length = 1000)
    private String decisionComment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id")
    private User decidedBy;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime decidedAt;

    public Solicitation(User owner) {
        this.owner = owner;
        this.status = SolicitationStatus.DRAFT;
        this.currentStep = 0;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public void fillBasicData(ServiceType serviceType, String title, String description) {
        checkCanEditStep(1);
        this.serviceType = serviceType;
        this.title = title;
        this.description = description;
        completeStep(1);
    }

    public void fillAddress(String cep, String street, String neighborhood, String city,
                            String state, String number, String complement) {
        checkCanEditStep(2);
        this.cep = cep;
        this.street = street;
        this.neighborhood = neighborhood;
        this.city = city;
        this.state = state;
        this.number = number;
        this.complement = complement;
        completeStep(2);
    }

    public void fillConfirmation(Priority priority, LocalDate preferredDate,
                                 BigDecimal estimatedValue, Boolean termsAccepted) {
        checkCanEditStep(3);
        this.priority = priority;
        this.preferredDate = preferredDate;
        this.estimatedValue = estimatedValue;
        this.termsAccepted = termsAccepted;
        completeStep(3);
    }

    public void checkCanEditStep(int step) {
        if (status != SolicitationStatus.DRAFT) {
            throw ApiException.conflict("Só é possível editar solicitações com status DRAFT");
        }
        if (currentStep < step - 1) {
            throw ApiException.unprocessable("Conclua a etapa " + (step - 1) + " antes da etapa " + step);
        }
    }

    public void submit() {
        if (status != SolicitationStatus.DRAFT) {
            throw ApiException.conflict("Apenas solicitações com status DRAFT podem ser enviadas");
        }
        this.status = SolicitationStatus.SUBMITTED;
        this.submittedAt = LocalDateTime.now();
        this.updatedAt = this.submittedAt;
    }

    public void startReview() {
        if (status != SolicitationStatus.SUBMITTED) {
            throw ApiException.conflict("Apenas solicitações com status SUBMITTED podem entrar em análise");
        }
        this.status = SolicitationStatus.IN_REVIEW;
        this.updatedAt = LocalDateTime.now();
    }

    public void decide(Decision decision, String comment, User analyst) {
        if (status != SolicitationStatus.SUBMITTED && status != SolicitationStatus.IN_REVIEW) {
            throw ApiException.conflict("Apenas solicitações SUBMITTED ou IN_REVIEW podem receber decisão");
        }
        this.status = decision == Decision.APPROVE ? SolicitationStatus.APPROVED : SolicitationStatus.REJECTED;
        this.decisionComment = comment;
        this.decidedBy = analyst;
        this.decidedAt = LocalDateTime.now();
        this.updatedAt = this.decidedAt;
    }

    public boolean isOwnedBy(Long userId) {
        return owner.getId().equals(userId);
    }

    private void completeStep(int step) {
        this.currentStep = Math.max(this.currentStep, step);
        this.updatedAt = LocalDateTime.now();
    }
}
