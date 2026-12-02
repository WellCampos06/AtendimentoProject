package com.atendimento.project.controller;

import com.atendimento.project.dto.AddressRequest;
import com.atendimento.project.dto.BasicDataRequest;
import com.atendimento.project.dto.ConfirmationRequest;
import com.atendimento.project.dto.SolicitationResponse;
import com.atendimento.project.service.SolicitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/solicitations")
@RequiredArgsConstructor
public class SolicitationController {
    private final SolicitationService solicitationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SolicitationResponse create(@AuthenticationPrincipal Jwt jwt,
                                       @RequestBody @Valid BasicDataRequest request) {
        return solicitationService.create(userId(jwt), request);
    }

    @GetMapping
    public List<SolicitationResponse> findMine(@AuthenticationPrincipal Jwt jwt) {
        return solicitationService.findMine(userId(jwt));
    }

    @GetMapping("/{id}")
    public SolicitationResponse findById(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return solicitationService.findById(id, userId(jwt));
    }

    @PutMapping("/{id}/basic-data")
    public SolicitationResponse updateBasicData(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                @RequestBody @Valid BasicDataRequest request) {
        return solicitationService.updateBasicData(id, userId(jwt), request);
    }

    @PutMapping("/{id}/address")
    public SolicitationResponse updateAddress(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                              @RequestBody @Valid AddressRequest request) {
        return solicitationService.updateAddress(id, userId(jwt), request);
    }

    @PutMapping("/{id}/confirmation")
    public SolicitationResponse updateConfirmation(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                                   @RequestBody @Valid ConfirmationRequest request) {
        return solicitationService.updateConfirmation(id, userId(jwt), request);
    }

    @PostMapping("/{id}/submit")
    public SolicitationResponse submit(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return solicitationService.submit(id, userId(jwt));
    }

    private Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
