package com.atendimento.project.client;

public record ViaCepResponse(
        String cep,
        String logradouro,
        String bairro,
        String localidade,
        String uf,
        String erro
) {
    public boolean notFound() {
        return "true".equalsIgnoreCase(erro);
    }
}
