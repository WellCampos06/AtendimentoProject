package com.atendimento.project.service;

import com.atendimento.project.TestData;
import com.atendimento.project.dto.SolicitationSearchFilter;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.exception.ApiException;
import com.atendimento.project.repository.SolicitationRepository;
import com.atendimento.project.repository.UserRepository;
import com.atendimento.project.search.SolicitationSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

class AnalystServiceTest {
    private final SolicitationRepository solicitationRepository = mock(SolicitationRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final SolicitationSearchService searchService = mock(SolicitationSearchService.class);
    private final AnalystService service = new AnalystService(solicitationRepository, userRepository, searchService);

    private final User client = TestData.user(1L, Role.CLIENT);
    private final User analystSp = TestData.user(2L, Role.ANALYST, "SP");
    private final User admin = TestData.user(3L, Role.ADMIN);

    @Test
    void analistaNaoVeSolicitacaoForaDaSuaCobertura() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(analystSp));
        when(solicitationRepository.findById(10L)).thenReturn(Optional.of(TestData.submitted(client, "RJ")));

        assertThatThrownBy(() -> service.findById(10L, 2L))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void rascunhosNaoSaoVisiveisParaAnalistas() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(analystSp));
        when(solicitationRepository.findById(10L)).thenReturn(Optional.of(TestData.completeDraft(client, "SP")));

        assertThatThrownBy(() -> service.findById(10L, 2L))
                .isInstanceOf(ApiException.class)
                .extracting("status").isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void buscaSemEstadoUsaEstadosDeCoberturaDoAnalista() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(analystSp));

        service.search(2L, filter(null));

        verify(searchService).search(any(), eq(List.of("SP")));
    }

    @Test
    void buscaComEstadoForaDaCoberturaRetornaVazioSemConsultarElasticsearch() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(analystSp));

        var result = service.search(2L, filter("rj"));

        assertThat(result.items()).isEmpty();
        assertThat(result.total()).isZero();
        verifyNoInteractions(searchService);
    }

    @Test
    void adminBuscaEmTodosOsEstados() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(admin));

        service.search(3L, filter(null));

        verify(searchService).search(any(), isNull());
    }

    private SolicitationSearchFilter filter(String state) {
        return new SolicitationSearchFilter(null, null, null, null, state, null, null, null, null, null);
    }
}
