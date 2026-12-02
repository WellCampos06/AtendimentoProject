package com.atendimento.project.exception;

import com.atendimento.project.dto.ErrorResponse.FieldError;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

@Getter
public class IncompleteSolicitationException extends ApiException {
    private final List<FieldError> errors;

    public IncompleteSolicitationException(List<FieldError> errors) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "A solicitação não pode ser enviada: há campos ou etapas pendentes");
        this.errors = errors;
    }
}
