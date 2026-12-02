package com.atendimento.project.service;

import com.atendimento.project.audit.Audit;
import com.atendimento.project.dto.DecisionRequest;
import com.atendimento.project.dto.PageResponse;
import com.atendimento.project.dto.SolicitationResponse;
import com.atendimento.project.dto.SolicitationSearchFilter;
import com.atendimento.project.dto.SolicitationSummaryResponse;
import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.Role;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.exception.ApiException;
import com.atendimento.project.repository.SolicitationRepository;
import com.atendimento.project.repository.UserRepository;
import com.atendimento.project.search.SolicitationSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AnalystService {
    private final SolicitationRepository solicitationRepository;
    private final UserRepository userRepository;
    private final SolicitationSearchService searchService;

    @Transactional(readOnly = true)
    public SolicitationResponse findById(Long id, Long analystId) {
        return SolicitationResponse.from(findVisible(id, loadUser(analystId)));
    }

    @Audit("START_REVIEW")
    @Transactional
    public SolicitationResponse startReview(Long id, Long analystId) {
        Solicitation solicitation = findVisible(id, loadUser(analystId));
        solicitation.startReview();
        return saveAndIndex(solicitation);
    }

    @Audit("DECIDE_SOLICITATION")
    @Transactional
    public SolicitationResponse decide(Long id, Long analystId, DecisionRequest request) {
        User analyst = loadUser(analystId);
        Solicitation solicitation = findVisible(id, analyst);
        solicitation.decide(request.decision(), request.comment(), analyst);
        return saveAndIndex(solicitation);
    }

    @Transactional(readOnly = true)
    public PageResponse<SolicitationSummaryResponse> search(Long analystId, SolicitationSearchFilter filter) {
        User user = loadUser(analystId);
        String state = filter.state();

        List<String> allowedStates;
        if (user.getRole() == Role.ADMIN) {
            allowedStates = state != null ? List.of(state) : null;
        } else if (state != null) {
            if (!user.covers(state)) {
                return PageResponse.empty(filter.page(), filter.size());
            }
            allowedStates = List.of(state);
        } else {
            allowedStates = List.copyOf(user.getCoverageStates());
        }
        return searchService.search(filter, allowedStates);
    }

    private Solicitation findVisible(Long id, User user) {
        Solicitation solicitation = solicitationRepository.findById(id)
                .filter(s -> s.getStatus() != SolicitationStatus.DRAFT)
                .orElseThrow(() -> ApiException.notFound("Solicitação não encontrada: " + id));
        if (!user.covers(solicitation.getState())) {
            throw ApiException.forbidden("A UF " + solicitation.getState() + " não está no seu coverage");
        }
        return solicitation;
    }

    private User loadUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Usuário do token não existe mais"));
    }

    private SolicitationResponse saveAndIndex(Solicitation solicitation) {
        solicitationRepository.save(solicitation);
        searchService.index(solicitation);
        return SolicitationResponse.from(solicitation);
    }
}
