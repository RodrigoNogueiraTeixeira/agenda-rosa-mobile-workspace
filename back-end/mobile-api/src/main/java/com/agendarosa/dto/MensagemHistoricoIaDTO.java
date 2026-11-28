package com.agendarosa.dto;

import jakarta.validation.constraints.Size;

/**
 * Representa uma mensagem recente no histórico da conversa com a Assistente Rosa (IA),
 * utilizada para preservar o contexto entre turnos de atendimento.
 */
public record MensagemHistoricoIaDTO(
        @Size(max = 20, message = "O remetente deve ter no máximo 20 caracteres.")
        String remetente,

        @Size(max = 1000, message = "A mensagem do histórico deve ter no máximo 1000 caracteres.")
        String texto
) {
}
