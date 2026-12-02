package com.atendimento.project.controller;

import com.atendimento.project.dto.DecisionRequest;
import com.atendimento.project.dto.PageResponse;
import com.atendimento.project.dto.SolicitationResponse;
import com.atendimento.project.dto.SolicitationSearchFilter;
import com.atendimento.project.dto.SolicitationSummaryResponse;
import com.atendimento.project.service.AnalystService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/analyst/solicitations")
@RequiredArgsConstructor
public class AnalystController {
    private final AnalystService analystService;

    @GetMapping("/search")
    public PageResponse<SolicitationSummaryResponse> search(@AuthenticationPrincipal Jwt jwt,
                                                            SolicitationSearchFilter filter) {
        return analystService.search(userId(jwt), filter);
    }

    @GetMapping("/{id}")
    public SolicitationResponse findById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return analystService.findById(id, userId(jwt));
    }

    @PostMapping("/{id}/start")
    public SolicitationResponse start(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return analystService.startReview(id, userId(jwt));
    }

    @PostMapping("/{id}/decide")
    public SolicitationResponse decide(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                       @RequestBody @Valid DecisionRequest request) {
        return analystService.decide(id, userId(jwt), request);
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
