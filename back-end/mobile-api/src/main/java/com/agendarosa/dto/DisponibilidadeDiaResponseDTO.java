package com.agendarosa.dto;

import java.util.List;

/**
 * Resposta consolidada de disponibilidade de horários de uma loja em uma data específica,
 * considerando horário de funcionamento, intervalo, bloqueios e agendamentos ativos do profissional.
 */
public record DisponibilidadeDiaResponseDTO(
        String data,
        boolean aberto,
        String horarioAbertura,
        String horarioFechamento,
        String intervaloInicio,
        String intervaloFim,
        String mensagem,
        List<HorarioSlotDTO> horarios
) {
    public DisponibilidadeDiaResponseDTO(
            String data,
            boolean aberto,
            String horarioAbertura,
            String horarioFechamento,
            String mensagem,
            List<HorarioSlotDTO> horarios
    ) {
        this(data, aberto, horarioAbertura, horarioFechamento, null, null, mensagem, horarios);
    }
}
