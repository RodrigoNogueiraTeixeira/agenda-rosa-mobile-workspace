package com.agendarosa.dto;

/**
 * DTO com a proposta estruturada de agendamento montada pela Assistente Rosa (IA),
 * aguardando confirmação explícita da cliente antes de efetivar a reserva.
 */
public record PropostaAgendamentoIaDTO(
        Integer estabelecimentoId,
        String estabelecimentoNome,
        Integer servicoId,
        String servicoNome,
        Double precoServico,
        Integer duracaoMinutos,
        Integer profissionalId,
        String profissionalNome,
        String data,
        String horarioInicio,
        String statusProposta,
        String mensagemConfirmacao
) {
}
