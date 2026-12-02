package com.atendimento.project;

import com.atendimento.project.client.ViaCepClient;
import com.atendimento.project.client.ViaCepResponse;
import com.atendimento.project.repository.AuditLogRepository;
import com.atendimento.project.search.SolicitationSearchService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SolicitationFlowIntegrationTest {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @MockitoBean
    private ViaCepClient viaCepClient;

    @MockitoBean
    private SolicitationSearchService searchService;

    @Test
    void clienteCriaEEnviaSolicitacaoEAnalistaDoEstadoAprova() throws Exception {
        when(viaCepClient.findAddress("01001000"))
                .thenReturn(new ViaCepResponse("01001-000", "Praça da Sé", "Sé", "São Paulo", "SP", null));

        call(post("/auth/register"), null, """
                {"name":"Maria","email":"maria@email.com","password":"123456"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CLIENT"));
        String client = login("maria@email.com", "123456");

        String created = call(post("/solicitations"), client, """
                {"serviceType":"INSTALLATION","title":"Instalar ar","description":"Instalação de ar condicionado split"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.currentStep").value(1))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.id");

        call(post("/solicitations/" + id + "/submit"), client, null)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.fields[?(@.field == 'step2.cep')]").exists());

        call(put("/solicitations/" + id + "/address"), client, """
                {"cep":"01001-000","number":"12A"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SP"))
                .andExpect(jsonPath("$.currentStep").value(2));

        call(put("/solicitations/" + id + "/confirmation"), client, """
                {"priority":"HIGH","preferredDate":"%s","estimatedValue":150,"termsAccepted":true}"""
                .formatted(LocalDate.now().plusDays(7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStep").value(3));

        call(post("/solicitations/" + id + "/submit"), client, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        String admin = login("admin@teste.com", "admin123");
        call(post("/admin/users"), admin, """
                {"name":"Ana","email":"ana@email.com","password":"123456","role":"ANALYST","coverageStates":["SP"]}""")
                .andExpect(status().isCreated());
        call(post("/admin/users"), admin, """
                {"name":"Rui","email":"rui@email.com","password":"123456","role":"ANALYST","coverageStates":["RJ"]}""")
                .andExpect(status().isCreated());

        call(post("/admin/users"), client, """
                {"name":"X","email":"x@email.com","password":"123456","role":"ADMIN"}""")
                .andExpect(status().isForbidden());
        call(get("/analyst/solicitations/" + id), login("rui@email.com", "123456"), null)
                .andExpect(status().isForbidden());

        String analystSp = login("ana@email.com", "123456");
        call(post("/analyst/solicitations/" + id + "/start"), analystSp, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));
        call(post("/analyst/solicitations/" + id + "/decide"), analystSp, """
                {"decision":"APPROVE","comment":"Documentação conferida"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        verify(searchService, atLeastOnce()).index(any());
        assertThat(auditLogRepository.findAll())
                .extracting("action")
                .contains("SUBMIT_SOLICITATION", "CREATE_INTERNAL_USER", "START_REVIEW", "DECIDE_SOLICITATION");
    }

    private String login(String email, String password) throws Exception {
        String body = call(post("/auth/login"), null, """
                {"email":"%s","password":"%s"}""".formatted(email, password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private ResultActions call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String token, String json) throws Exception {
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }
}
