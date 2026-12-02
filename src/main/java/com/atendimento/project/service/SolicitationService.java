package com.atendimento.project.service;

import com.atendimento.project.audit.Audit;
import com.atendimento.project.client.ViaCepClient;
import com.atendimento.project.client.ViaCepResponse;
import com.atendimento.project.dto.AddressRequest;
import com.atendimento.project.dto.BasicDataRequest;
import com.atendimento.project.dto.ConfirmationRequest;
import com.atendimento.project.dto.ErrorResponse.FieldError;
import com.atendimento.project.dto.SolicitationResponse;
import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.User;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.exception.ApiException;
import com.atendimento.project.exception.IncompleteSolicitationException;
import com.atendimento.project.repository.SolicitationRepository;
import com.atendimento.project.repository.UserRepository;
import com.atendimento.project.search.SolicitationSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SolicitationService {
    private final SolicitationRepository solicitationRepository;
    private final UserRepository userRepository;
    private final SolicitationValidator validator;
    private final ViaCepClient viaCepClient;
    private final SolicitationSearchService searchService;

    @Transactional
    public SolicitationResponse create(Long clientId, BasicDataRequest request) {
        User owner = userRepository.findById(clientId)
                .orElseThrow(() -> ApiException.unauthorized("Usuário do token não existe mais"));

        Solicitation solicitation = new Solicitation(owner);
        solicitation.fillBasicData(request.serviceType(), request.title(), request.description());
        return saveAndIndex(solicitation);
    }

    @Transactional
    public SolicitationResponse updateBasicData(Long id, Long clientId, BasicDataRequest request) {
        Solicitation solicitation = findOwned(id, clientId);
        solicitation.fillBasicData(request.serviceType(), request.title(), request.description());
        return saveAndIndex(solicitation);
    }

    @Transactional
    public SolicitationResponse updateAddress(Long id, Long clientId, AddressRequest request) {
        Solicitation solicitation = findOwned(id, clientId);
        solicitation.checkCanEditStep(2);

        ViaCepResponse address = viaCepClient.findAddress(request.cepDigits());
        solicitation.fillAddress(request.cepDigits(), address.logradouro(), address.bairro(),
                address.localidade(), address.uf(), request.number(), request.complement());
        return saveAndIndex(solicitation);
    }

    @Transactional
    public SolicitationResponse updateConfirmation(Long id, Long clientId, ConfirmationRequest request) {
        Solicitation solicitation = findOwned(id, clientId);
        solicitation.fillConfirmation(request.priority(), request.preferredDate(),
                request.estimatedValue(), request.termsAccepted());
        return saveAndIndex(solicitation);
    }

    @Audit("SUBMIT_SOLICITATION")
    @Transactional
    public SolicitationResponse submit(Long id, Long clientId) {
        Solicitation solicitation = findOwned(id, clientId);
        if (solicitation.getStatus() != SolicitationStatus.DRAFT) {
            throw ApiException.conflict("Apenas solicitações com status DRAFT podem ser enviadas");
        }
        List<FieldError> errors = validator.validateForSubmit(solicitation);
        if (!errors.isEmpty()) {
            throw new IncompleteSolicitationException(errors);
        }
        solicitation.submit();
        return saveAndIndex(solicitation);
    }

    @Transactional(readOnly = true)
    public SolicitationResponse findById(Long id, Long clientId) {
        return SolicitationResponse.from(findOwned(id, clientId));
    }

    @Transactional(readOnly = true)
    public List<SolicitationResponse> findMine(Long clientId) {
        return solicitationRepository.findByOwnerIdOrderByCreatedAtDesc(clientId).stream()
                .map(SolicitationResponse::from)
                .toList();
    }

    private Solicitation findOwned(Long id, Long clientId) {
        Solicitation solicitation = solicitationRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Solicitação não encontrada: " + id));
        if (!solicitation.isOwnedBy(clientId)) {
            throw ApiException.forbidden("Você só pode acessar as suas próprias solicitações");
        }
        return solicitation;
    }

    private SolicitationResponse saveAndIndex(Solicitation solicitation) {
        solicitationRepository.save(solicitation);
        searchService.index(solicitation);
        return SolicitationResponse.from(solicitation);
    }
}
