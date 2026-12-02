package com.atendimento.project.service;

import com.atendimento.project.TestData;
import com.atendimento.project.dto.ErrorResponse.FieldError;
import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.entity.enums.ServiceType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SolicitationValidatorTest {

    private final SolicitationValidator validator = new SolicitationValidator();
    private final User client = TestData.user(1L, Role.CLIENT);

    @Test
    void solicitacaoCompletaNaoTemErros() {
        assertThat(validator.validateForSubmit(TestData.completeDraft(client, "SP"))).isEmpty();
    }

    @Test
    void listaCamposFaltantesDasEtapasNaoConcluidas() {
        Solicitation s = new Solicitation(client);
        s.fillBasicData(ServiceType.INSTALLATION, "Instalar ar", "Instalação de ar condicionado split");

        List<String> fields = validator.validateForSubmit(s).stream().map(FieldError::field).toList();

        assertThat(fields)
                .contains("step2.cep", "step2.number", "step3.priority", "step3.termsAccepted")
                .noneMatch(f -> f.startsWith("step1."));
    }

    @Test
    void prioridadeAltaExigeValorEstimadoMinimoDe100() {
        Solicitation s = TestData.completeDraft(client, "SP");
        s.fillConfirmation(Priority.HIGH, LocalDate.now().plusDays(1), new BigDecimal("99.99"), true);

        assertThat(validator.validateForSubmit(s))
                .containsExactly(new FieldError("step3.estimatedValue", "para prioridade HIGH deve ser no mínimo 100"));
    }

    @Test
    void dataPreferidaQueJaPassouEhRejeitadaNoEnvio() {
        Solicitation s = TestData.completeDraft(client, "SP");
        s.fillConfirmation(Priority.LOW, LocalDate.now().minusDays(1), BigDecimal.TEN, true);

        assertThat(validator.validateForSubmit(s))
                .extracting(FieldError::field)
                .containsExactly("step3.preferredDate");
    }
}
