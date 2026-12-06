package com.agendarosa.dto;

/**
 * Representa um slot de horário exibido na tela de agendamento, indicando se está livre,
 * ocupado por outro agendamento, bloqueado pela loja/profissional ou fora do expediente.
 */
public record HorarioSlotDTO(
        String horario,
        boolean disponivel,
        String status,
        String motivo
) {}
