package com.atendimento.project.service;

import com.atendimento.project.dto.ConfirmationRequest;
import com.atendimento.project.dto.ErrorResponse.FieldError;
import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.enums.Priority;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
public class SolicitationValidator {
    private static final String REQUIRED = "campo obrigatório";

    public List<FieldError> validateForSubmit(Solicitation s) {
        List<FieldError> errors = new ArrayList<>();

        required(errors, "step1.serviceType", s.getServiceType());
        required(errors, "step1.title", s.getTitle());
        required(errors, "step1.description", s.getDescription());

        required(errors, "step2.cep", s.getCep());
        required(errors, "step2.city", s.getCity());
        required(errors, "step2.state", s.getState());
        required(errors, "step2.number", s.getNumber());

        required(errors, "step3.priority", s.getPriority());
        required(errors, "step3.preferredDate", s.getPreferredDate());
        required(errors, "step3.estimatedValue", s.getEstimatedValue());

        if (s.getPreferredDate() != null && s.getPreferredDate().isBefore(LocalDate.now())) {
            errors.add(new FieldError("step3.preferredDate", "não pode estar no passado"));
        }
        if (s.getEstimatedValue() != null && s.getEstimatedValue().compareTo(BigDecimal.ZERO) < 0) {
            errors.add(new FieldError("step3.estimatedValue", "deve ser maior ou igual a 0"));
        }
        if (!Boolean.TRUE.equals(s.getTermsAccepted())) {
            errors.add(new FieldError("step3.termsAccepted", "os termos devem ser aceitos"));
        }
        if (s.getPriority() == Priority.HIGH && s.getEstimatedValue() != null
                && s.getEstimatedValue().compareTo(ConfirmationRequest.MIN_VALUE_FOR_HIGH) < 0) {
            errors.add(new FieldError("step3.estimatedValue", "para prioridade HIGH deve ser no mínimo 100"));
        }
        return errors;
    }

    private void required(List<FieldError> errors, String field, Object value) {
        if (value == null) {
            errors.add(new FieldError(field, REQUIRED));
        }
    }
}
