package com.atendimento.project.service;

import com.atendimento.project.TestData;
import com.atendimento.project.client.ViaCepClient;
import com.atendimento.project.dto.AddressRequest;
import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.entity.enums.ServiceType;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.exception.ApiException;
import com.atendimento.project.exception.IncompleteSolicitationException;
import com.atendimento.project.repository.SolicitationRepository;
import com.atendimento.project.repository.UserRepository;
import com.atendimento.project.search.SolicitationSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class SolicitationServiceTest {

    private final SolicitationRepository solicitationRepository = mock(SolicitationRepository.class);
    private final ViaCepClient viaCepClient = mock(ViaCepClient.class);
    private final SolicitationSearchService searchService = mock(SolicitationSearchService.class);

    private final SolicitationService service = new SolicitationService(
            solicitationRepository, mock(UserRepository.class), new SolicitationValidator(), viaCepClient, searchService);

    private final User owner = TestData.user(1L, Role.CLIENT);

    @BeforeEach
    void setUp() {
        when(solicitationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void clienteNaoAcessaSolicitacaoDeOutroCliente() {
        Solicitation s = TestData.completeDraft(owner, "SP");
        when(solicitationRepository.findById(10L)).thenReturn(Optional.of(s));

        assertThatThrownBy(() -> service.submit(10L, 99L))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void envioComEtapasPendentesRetornaListaDeErrosEMantemRascunho() {
        Solicitation s = new Solicitation(owner);
        ReflectionTestUtils.setField(s, "id", 10L);
        s.fillBasicData(ServiceType.INSTALLATION, "Instalar ar", "Instalação de ar condicionado split");
        when(solicitationRepository.findById(10L)).thenReturn(Optional.of(s));

        assertThatThrownBy(() -> service.submit(10L, owner.getId()))
                .isInstanceOfSatisfying(IncompleteSolicitationException.class,
                        e -> assertThat(e.getErrors()).isNotEmpty());
        assertThat(s.getStatus()).isEqualTo(SolicitationStatus.DRAFT);
        verify(searchService, never()).index(any());
    }

    @Test
    void envioDeRascunhoCompletoMudaStatusEIndexaNaBusca() {
        Solicitation s = TestData.completeDraft(owner, "SP");
        when(solicitationRepository.findById(10L)).thenReturn(Optional.of(s));

        var response = service.submit(10L, owner.getId());

        assertThat(response.status()).isEqualTo(SolicitationStatus.SUBMITTED);
        verify(searchService).index(s);
    }

    @Test
    void etapaDeEnderecoNaoConsultaViaCepSeEtapa1NaoFoiConcluida() {
        Solicitation s = new Solicitation(owner);
        when(solicitationRepository.findById(10L)).thenReturn(Optional.of(s));

        assertThatThrownBy(() -> service.updateAddress(10L, owner.getId(), new AddressRequest("01001-000", "1", null)))
                .isInstanceOf(ApiException.class);
        verify(viaCepClient, never()).findAddress(anyString());
    }
}
