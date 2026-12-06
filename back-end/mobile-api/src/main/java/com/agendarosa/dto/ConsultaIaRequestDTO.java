package com.agendarosa.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * DTO de entrada para consultas em linguagem natural à Assistente Rosa (IA).
 * Permite informar opcionalmente o nome do cliente, coordenadas e o histórico recente
 * da conversa para manter o contexto entre as mensagens.
 */
public record ConsultaIaRequestDTO(
        @NotBlank(message = "Digite o que você procura ou sua dúvida para a Assistente Rosa.")
        @Size(max = 500, message = "A pergunta deve ter no máximo 500 caracteres.")
        String pergunta,

        String cidade,

        Double orcamentoMaximo,

        String nomeCliente,

        Double latitudeCliente,

        Double longitudeCliente,

        @Valid
        @Size(max = 12, message = "O histórico pode conter no máximo 12 mensagens recentes.")
        List<MensagemHistoricoIaDTO> historico
) {
    public ConsultaIaRequestDTO(String pergunta, String cidade, Double orcamentoMaximo) {
        this(pergunta, cidade, orcamentoMaximo, null, null, null, null);
    }

    public ConsultaIaRequestDTO(String pergunta, String cidade, Double orcamentoMaximo, String nomeCliente) {
        this(pergunta, cidade, orcamentoMaximo, nomeCliente, null, null, null);
    }

    public ConsultaIaRequestDTO(
            String pergunta,
            String cidade,
            Double orcamentoMaximo,
            String nomeCliente,
            Double latitudeCliente,
            Double longitudeCliente
    ) {
        this(pergunta, cidade, orcamentoMaximo, nomeCliente, latitudeCliente, longitudeCliente, null);
    }
}
