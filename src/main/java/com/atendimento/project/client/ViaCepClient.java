package com.atendimento.project.client;

import com.atendimento.project.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Component
public class ViaCepClient {
    private final RestClient restClient;

    public ViaCepClient(RestClient.Builder builder, @Value("${app.viacep.url}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    public ViaCepResponse findAddress(String cep) {
        ViaCepResponse response;
        try {
            response = restClient.get()
                    .uri("/{cep}/json/", cep)
                    .retrieve()
                    .body(ViaCepResponse.class);
        } catch (HttpClientErrorException e) {
            throw ApiException.unprocessable("CEP inválido: " + cep);
        } catch (RestClientException e) {
            throw ApiException.serviceUnavailable("Serviço de CEP indisponível no momento. Tente novamente.");
        }

        if (response == null || response.notFound()) {
            throw ApiException.unprocessable("CEP não encontrado: " + cep);
        }
        return response;
    }
}
