package com.atendimento.project.search;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import com.atendimento.project.dto.PageResponse;
import com.atendimento.project.dto.SolicitationSearchFilter;
import com.atendimento.project.dto.SolicitationSummaryResponse;
import com.atendimento.project.entity.Solicitation;
import com.atendimento.project.entity.enums.SolicitationStatus;
import com.atendimento.project.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.IndexOperations;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class SolicitationSearchService {
    private static final Set<String> SORTABLE_FIELDS = Set.of("createdAt", "updatedAt", "preferredDate", "estimatedValue");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final ElasticsearchOperations operations;

    @EventListener(ApplicationReadyEvent.class)
    public void createIndexIfMissing() {
        try {
            IndexOperations index = operations.indexOps(SolicitationDocument.class);
            if (!index.exists()) {
                index.createWithMapping();
                log.info("Índice 'solicitations' criado no Elasticsearch");
            }
        } catch (Exception e) {
            log.warn("Não foi possível criar o índice no Elasticsearch: {}", e.getMessage());
        }
    }

    public void index(Solicitation solicitation) {
        try {
            operations.save(SolicitationDocument.from(solicitation));
        } catch (Exception e) {
            log.warn("Falha ao indexar a solicitação {}: {}", solicitation.getId(), e.getMessage());
        }
    }

    public PageResponse<SolicitationSummaryResponse> search(SolicitationSearchFilter filter, List<String> allowedStates) {
        NativeQuery query = NativeQuery.builder()
                .withQuery(q -> q.bool(buildQuery(filter, allowedStates)))
                .withPageable(PageRequest.of(filter.page(), filter.size(), parseSort(filter.sort())))
                .withTrackTotalHits(true)
                .build();

        SearchHits<SolicitationDocument> hits = operations.search(query, SolicitationDocument.class);

        List<SolicitationSummaryResponse> items = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .map(SolicitationSummaryResponse::from)
                .toList();
        return new PageResponse<>(items, filter.page(), filter.size(), hits.getTotalHits());
    }

    private BoolQuery buildQuery(SolicitationSearchFilter filter, List<String> allowedStates) {
        BoolQuery.Builder bool = new BoolQuery.Builder();

        bool.mustNot(m -> m.term(t -> t.field("status").value(SolicitationStatus.DRAFT.name())));

        if (filter.q() != null && !filter.q().isBlank()) {
            bool.must(m -> m.multiMatch(mm -> mm.query(filter.q()).fields("title", "description")));
        }

        if (filter.status() != null) {
            bool.filter(f -> f.term(t -> t.field("status").value(filter.status().name())));
        }
        if (filter.serviceType() != null) {
            bool.filter(f -> f.term(t -> t.field("serviceType").value(filter.serviceType().name())));
        }
        if (filter.priority() != null) {
            bool.filter(f -> f.term(t -> t.field("priority").value(filter.priority().name())));
        }

        if (allowedStates != null) {
            List<FieldValue> states = allowedStates.stream().map(FieldValue::of).toList();
            bool.filter(f -> f.terms(t -> t.field("state").terms(v -> v.value(states))));
        }

        if (filter.dateFrom() != null || filter.dateTo() != null) {
            bool.filter(f -> f.range(r -> r.date(d -> {
                d.field("createdAt");
                if (filter.dateFrom() != null) {
                    d.gte(filter.dateFrom().atStartOfDay().format(DATE_TIME));
                }
                if (filter.dateTo() != null) {
                    d.lte(filter.dateTo().atTime(23, 59, 59).format(DATE_TIME));
                }
                return d;
            })));
        }
        return bool.build();
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }
        String[] parts = sort.split(",");
        String field = parts[0].strip();
        if (!SORTABLE_FIELDS.contains(field)) {
            throw ApiException.unprocessable("Campo de ordenação inválido. Use um destes: " + SORTABLE_FIELDS);
        }
        boolean asc = parts.length > 1 && parts[1].strip().equalsIgnoreCase("asc");
        return Sort.by(asc ? Sort.Direction.ASC : Sort.Direction.DESC, field);
    }
}
