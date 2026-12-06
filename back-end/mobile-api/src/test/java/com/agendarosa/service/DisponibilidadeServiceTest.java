package com.agendarosa.service;

import com.agendarosa.dto.DisponibilidadeDiaResponseDTO;
import com.agendarosa.dto.HorarioSlotDTO;
import com.agendarosa.model.Agendamento;
import com.agendarosa.model.BloqueioHorario;
import com.agendarosa.model.Estabelecimento;
import com.agendarosa.model.HorarioFuncionamento;
import com.agendarosa.model.Servico;
import com.agendarosa.repository.AgendamentoRepository;
import com.agendarosa.repository.BloqueioHorarioRepository;
import com.agendarosa.repository.EstabelecimentoRepository;
import com.agendarosa.repository.HorarioFuncionamentoRepository;
import com.agendarosa.repository.ServicoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários para o DisponibilidadeService")
class DisponibilidadeServiceTest {

    @Mock
    private EstabelecimentoRepository estabelecimentoRepository;

    @Mock
    private ServicoRepository servicoRepository;

    @Mock
    private HorarioFuncionamentoRepository horarioFuncionamentoRepository;

    @Mock
    private BloqueioHorarioRepository bloqueioHorarioRepository;

    @Mock
    private AgendamentoRepository agendamentoRepository;

    @InjectMocks
    private DisponibilidadeService disponibilidadeService;

    @Test
    @DisplayName("Deve marcar loja como fechada quando o dia da semana não abre na tabela horarios_funcionamento")
    void consultarDisponibilidade_DomingoFechado_DeveRetornarAbertoFalse() {
        LocalDate proximoDomingo = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.SUNDAY));
        Estabelecimento loja = new Estabelecimento();
        loja.setId(1);
        loja.setEmpresaId(1);

        // Loja abre apenas de segunda (1) a sábado (6)
        HorarioFuncionamento segunda = new HorarioFuncionamento(1, 1, 1, 1, "09:00", "19:00", null, null);

        when(estabelecimentoRepository.findById(1)).thenReturn(Optional.of(loja));
        when(horarioFuncionamentoRepository.findByEmpresaId(1)).thenReturn(List.of(segunda));

        DisponibilidadeDiaResponseDTO resp = disponibilidadeService.consultarDisponibilidade(
                1, proximoDomingo.toString(), 5, null
        );

        assertFalse(resp.aberto());
        assertTrue(resp.horarios().isEmpty());
        assertTrue(resp.mensagem().toLowerCase().contains("fechado"));
    }

    @Test
    @DisplayName("Deve marcar horários ocupados por agendamento, bloqueados pela loja e intervalo corretamente")
    void consultarDisponibilidade_ComOcupadoEBloqueioEIntervalo() {
        LocalDate proximaSegunda = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String dataStr = proximaSegunda.toString();

        Estabelecimento loja = new Estabelecimento();
        loja.setId(1);
        loja.setEmpresaId(1);

        Servico servico = new Servico();
        servico.setId(10);
        servico.setDuracaoMinutos(60);

        HorarioFuncionamento segunda = new HorarioFuncionamento(1, 1, 1, 1, "09:00", "15:00", "12:00", "13:00");

        BloqueioHorario bloqueio = new BloqueioHorario(1, 1, null, null, dataStr, "13:00", "14:00", "Reunião interna", null);

        Agendamento agendado = new Agendamento();
        agendado.setId(99);
        agendado.setProfissionalId(5);
        agendado.setHorarioInicio("09:00");
        agendado.setHorarioFim("10:00");

        when(estabelecimentoRepository.findById(1)).thenReturn(Optional.of(loja));
        when(servicoRepository.findById(10)).thenReturn(Optional.of(servico));
        when(horarioFuncionamentoRepository.findByEmpresaId(1)).thenReturn(List.of(segunda));
        when(bloqueioHorarioRepository.findByEmpresaIdAndDataBloqueio(1, dataStr)).thenReturn(List.of(bloqueio));
        when(agendamentoRepository.buscarConflitos(5, dataStr, "00:00", "23:59")).thenReturn(List.of(agendado));

        DisponibilidadeDiaResponseDTO resp = disponibilidadeService.consultarDisponibilidade(
                1, dataStr, 5, 10
        );

        assertTrue(resp.aberto());
        assertEquals("09:00", resp.horarioAbertura());
        assertEquals("15:00", resp.horarioFechamento());

        HorarioSlotDTO slot0900 = resp.horarios().stream().filter(h -> "09:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1000 = resp.horarios().stream().filter(h -> "10:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1200 = resp.horarios().stream().filter(h -> "12:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1300 = resp.horarios().stream().filter(h -> "13:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1400 = resp.horarios().stream().filter(h -> "14:00".equals(h.horario())).findFirst().orElseThrow();

        assertFalse(slot0900.disponivel());
        assertEquals("OCUPADO", slot0900.status());

        assertTrue(slot1000.disponivel());
        assertEquals("DISPONIVEL", slot1000.status());

        assertFalse(slot1200.disponivel());
        assertEquals("INTERVALO", slot1200.status());

        assertFalse(slot1300.disponivel());
        assertEquals("BLOQUEADO", slot1300.status());

        assertTrue(slot1400.disponivel());
        assertEquals("DISPONIVEL", slot1400.status());
    }

    @Test
    @DisplayName("Deve lançar exceção ao validar agendamento em horário bloqueado pela gestão web")
    void validarFuncionamentoEBloqueios_HorarioBloqueado_DeveLancarExcecao() {
        LocalDate proximaSegunda = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String dataStr = proximaSegunda.toString();

        HorarioFuncionamento segunda = new HorarioFuncionamento(1, 1, 1, 1, "09:00", "19:00", null, null);
        BloqueioHorario bloqueio = new BloqueioHorario(2, 1, 5, "Camila", dataStr, "14:00", "16:00", "Curso externo", null);

        when(horarioFuncionamentoRepository.findByEmpresaId(1)).thenReturn(List.of(segunda));
        when(bloqueioHorarioRepository.findByEmpresaIdAndDataBloqueio(1, dataStr)).thenReturn(List.of(bloqueio));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                disponibilidadeService.validarFuncionamentoEBloqueios(1, 5, proximaSegunda, LocalTime.of(14, 0), LocalTime.of(15, 0))
        );

        assertTrue(ex.getMessage().contains("bloqueado"));
        assertTrue(ex.getMessage().contains("Curso externo"));
    }

    @Test
    @DisplayName("Deve permitir agendamento quando a empresa não possui horários cadastrados e não há bloqueios")
    void validarFuncionamentoEBloqueios_SemHorariosCadastrados_DevePermitir() {
        LocalDate amanha = LocalDate.now().plusDays(1);
        when(horarioFuncionamentoRepository.findByEmpresaId(99)).thenReturn(Collections.emptyList());
        when(bloqueioHorarioRepository.findByEmpresaIdAndDataBloqueio(99, amanha.toString())).thenReturn(Collections.emptyList());

        assertDoesNotThrow(() ->
                disponibilidadeService.validarFuncionamentoEBloqueios(99, 43, amanha, LocalTime.of(14, 0), LocalTime.of(14, 30))
        );
    }

    @Test
    @DisplayName("Deve marcar 09:00 como OCUPADO para serviço de 2 horas quando 10:00 já está ocupado")
    void consultarDisponibilidade_Servico2HorasCom10hOcupado_DeveBloquear09h() {
        LocalDate proximaSegunda = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String dataStr = proximaSegunda.toString();

        Estabelecimento loja = new Estabelecimento();
        loja.setId(1);
        loja.setEmpresaId(1);

        HorarioFuncionamento segunda = new HorarioFuncionamento(1, 1, 1, 1, "09:00", "15:00", null, null);

        // Agendamento existente ocupando das 10:00 às 11:00 (simulando registro da web sem horarioFim preenchido)
        Agendamento ocupado10h = new Agendamento();
        ocupado10h.setId(55);
        ocupado10h.setProfissionalId(5);
        ocupado10h.setHorario("10:00");
        ocupado10h.setHorarioInicio("10:00");
        ocupado10h.setHorarioFim(null);

        when(estabelecimentoRepository.findById(1)).thenReturn(Optional.of(loja));
        when(horarioFuncionamentoRepository.findByEmpresaId(1)).thenReturn(List.of(segunda));
        when(bloqueioHorarioRepository.findByEmpresaIdAndDataBloqueio(1, dataStr)).thenReturn(Collections.emptyList());
        when(agendamentoRepository.findAtivosDoProfissionalNaData(5, dataStr)).thenReturn(List.of(ocupado10h));

        DisponibilidadeDiaResponseDTO resp = disponibilidadeService.consultarDisponibilidade(
                1, dataStr, 5, null, 120
        );

        HorarioSlotDTO slot0900 = resp.horarios().stream().filter(h -> "09:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot0930 = resp.horarios().stream().filter(h -> "09:30".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1000 = resp.horarios().stream().filter(h -> "10:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1100 = resp.horarios().stream().filter(h -> "11:00".equals(h.horario())).findFirst().orElseThrow();

        assertFalse(slot0900.disponivel(), "09:00 deve ficar bloqueado para serviço de 2h quando 10:00 está ocupado");
        assertEquals("OCUPADO", slot0900.status());
        assertFalse(slot0930.disponivel());
        assertFalse(slot1000.disponivel());
        assertTrue(slot1100.disponivel(), "11:00 às 13:00 está livre após o término das 11:00");

        assertTrue(disponibilidadeService.existeConflitoAgendamento(
                5, dataStr, LocalTime.of(9, 0), LocalTime.of(11, 0)
        ));
    }

    @Test
    @DisplayName("Deve exibir horários próximos ao fechamento como FORA_EXPEDIENTE em vez de omiti-los e retornar intervalo no DTO")
    void consultarDisponibilidade_ProximoAoFechamento_DeveMarcarForaExpediente() {
        LocalDate proximaSegunda = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        String dataStr = proximaSegunda.toString();

        Estabelecimento loja = new Estabelecimento();
        loja.setId(25);
        loja.setEmpresaId(22);

        HorarioFuncionamento segunda = new HorarioFuncionamento(121, 22, 1, 1, "15:00", "19:00", "16:00", "16:30");

        when(estabelecimentoRepository.findById(25)).thenReturn(Optional.of(loja));
        when(horarioFuncionamentoRepository.findByEmpresaId(22)).thenReturn(List.of(segunda));
        when(bloqueioHorarioRepository.findByEmpresaIdAndDataBloqueio(22, dataStr)).thenReturn(Collections.emptyList());
        when(agendamentoRepository.findAtivosDoProfissionalNaData(5, dataStr)).thenReturn(Collections.emptyList());
        when(agendamentoRepository.buscarConflitos(5, dataStr, "00:00", "23:59")).thenReturn(Collections.emptyList());

        DisponibilidadeDiaResponseDTO resp = disponibilidadeService.consultarDisponibilidade(
                25, dataStr, 5, null, 120
        );

        assertTrue(resp.aberto());
        assertEquals("16:00", resp.intervaloInicio());
        assertEquals("16:30", resp.intervaloFim());

        HorarioSlotDTO slot1700 = resp.horarios().stream().filter(h -> "17:00".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1730 = resp.horarios().stream().filter(h -> "17:30".equals(h.horario())).findFirst().orElseThrow();
        HorarioSlotDTO slot1800 = resp.horarios().stream().filter(h -> "18:00".equals(h.horario())).findFirst().orElseThrow();

        assertTrue(slot1700.disponivel(), "17:00 às 19:00 cabe exatamente até o fechamento");
        assertFalse(slot1730.disponivel(), "17:30 às 19:30 ultrapassa fechamento às 19:00");
        assertEquals("FORA_EXPEDIENTE", slot1730.status());
        assertTrue(slot1730.motivo().contains("19:00"));
        assertFalse(slot1800.disponivel());
        assertEquals("FORA_EXPEDIENTE", slot1800.status());
    }
}
