package com.atendimento.project.entity;

import com.atendimento.project.TestData;
import com.atendimento.project.entity.enums.Decision;
import com.atendimento.project.entity.enums.Priority;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SolicitationTest {
    private final User client = TestData.user(1L, Role.CLIENT);
    private final User analyst = TestData.user(2L, Role.ANALYST, "SP");

    @Test
    void etapaAtualAvancaConformeCadaEtapaEhConcluida() {
        Solicitation s = new Solicitation(client);
        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
        assertThat(s.getCurrentStep()).isZero();

        s.fillBasicData(ServiceType.INSPECTION, "Vistoria", "Vistoria completa do imóvel alugado");
        assertThat(s.getCurrentStep()).isEqualTo(1);

        s.fillAddress("01001000", "Rua", "Bairro", "Cidade", "SP", "1", null);
        assertThat(s.getCurrentStep()).isEqualTo(2);
    }

    @Test
    void editarEtapaAnteriorNaoFazEtapaAtualRetroceder() {
        Solicitation s = TestData.completeDraft(client, "SP");

        s.fillBasicData(ServiceType.INSPECTION, "Novo título", "Nova descrição com mais de vinte letras");

        assertThat(s.getCurrentStep()).isEqualTo(3);
    }

    @Test
    void naoPermitePularEtapas() {
        Solicitation s = new Solicitation(client);
        s.fillBasicData(ServiceType.INSPECTION, "Vistoria", "Vistoria completa do imóvel alugado");

        assertThatThrownBy(() -> s.fillConfirmation(Priority.LOW, LocalDate.now(), BigDecimal.ONE, true))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Conclua a etapa 2");
    }

    @Test
    void naoPermiteEditarAposEnvio() {
        Solicitation s = TestData.submitted(client, "SP");

        assertThatThrownBy(() -> s.fillBasicData(ServiceType.INSPECTION, "Outro", "Outra descrição qualquer aqui"))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void fluxoDeAnalisePassaDeEnviadaParaEmAnaliseEDepoisAprovada() {
        Solicitation s = TestData.submitted(client, "SP");

        s.startReview();
        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.IN_REVIEW);

        s.decide(Decision.APPROVE, "Tudo certo com o pedido", analyst);
        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.APPROVED);
        assertThat(s.getDecidedBy()).isEqualTo(analyst);
        assertThat(s.getDecidedAt()).isNotNull();
    }

    @Test
    void permiteDecidirDiretoDeEnviadaPoisIniciarAnaliseEhOpcional() {
        Solicitation s = TestData.submitted(client, "SP");

        s.decide(Decision.REJECT, "Endereço fora da área", analyst);

        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.REJECTED);
    }

    @Test
    void naoPermiteIniciarAnaliseNemDecidirRascunho() {
        Solicitation s = TestData.completeDraft(client, "SP");

        assertThatThrownBy(s::startReview).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> s.decide(Decision.APPROVE, "Comentário válido", analyst))
                .isInstanceOf(ApiException.class);
    }
}
