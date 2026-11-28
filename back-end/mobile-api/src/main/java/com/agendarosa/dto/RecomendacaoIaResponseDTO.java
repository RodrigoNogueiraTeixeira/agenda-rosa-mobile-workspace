package com.agendarosa.dto;

import java.util.List;

/**
 * DTO de saída com a recomendação gerada pela Assistente Rosa (IA),
 * incluindo dica de preparo pré-atendimento, estabelecimentos compatíveis,
 * proposta de agendamento aguardando confirmação e oferta de envio de agendamentos no WhatsApp.
 */
public record RecomendacaoIaResponseDTO(
        String respostaAssistente,
        String dicaPreAtendimento,
        String categoriaIdentificada,
        List<EstabelecimentoCardResponseDTO> estabelecimentosRecomendados,
        String motorUtilizado,
        PropostaAgendamentoIaDTO propostaAgendamento,
        Boolean ofereceEnvioWhatsappAgendamentos
) {
    public RecomendacaoIaResponseDTO(
            String respostaAssistente,
            String dicaPreAtendimento,
            String categoriaIdentificada,
            List<EstabelecimentoCardResponseDTO> estabelecimentosRecomendados,
            String motorUtilizado
    ) {
        this(
                respostaAssistente,
                dicaPreAtendimento,
                categoriaIdentificada,
                estabelecimentoListOrEmpty(estabelecimentosRecomendados),
                motorUtilizado,
                null,
                false
        );
    }

    public RecomendacaoIaResponseDTO(
            String respostaAssistente,
            String dicaPreAtendimento,
            String categoriaIdentificada,
            List<EstabelecimentoCardResponseDTO> estabelecimentosRecomendados,
            String motorUtilizado,
            PropostaAgendamentoIaDTO propostaAgendamento
    ) {
        this(
                respostaAssistente,
                dicaPreAtendimento,
                categoriaIdentificada,
                estabelecimentoListOrEmpty(estabelecimentosRecomendados),
                motorUtilizado,
                propostaAgendamento,
                false
        );
    }

    private static List<EstabelecimentoCardResponseDTO> estabelecimentoListOrEmpty(
            List<EstabelecimentoCardResponseDTO> lista
    ) {
        return lista != null ? lista : List.of();
    }
}
