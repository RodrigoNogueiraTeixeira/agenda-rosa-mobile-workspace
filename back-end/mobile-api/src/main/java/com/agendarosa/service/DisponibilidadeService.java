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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Serviço responsável por consolidar a disponibilidade real de horários de uma loja:
 * cruza horários de funcionamento (abertura/fechamento/intervalo), bloqueios pontuais da gestão web
 * e agendamentos ativos do profissional considerando a duração do serviço.
 */
@Service
public class DisponibilidadeService {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter TIME_PARSER = DateTimeFormatter.ofPattern("H:mm");
    private static final ZoneId ZONA_BRASIL = ZoneId.of("America/Sao_Paulo");
    private static final LocalTime ABERTURA_PADRAO = LocalTime.of(9, 0);
    private static final LocalTime FECHAMENTO_PADRAO = LocalTime.of(19, 0);
    private static final int PASSO_MINUTOS = 30;

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final ServicoRepository servicoRepository;
    private final HorarioFuncionamentoRepository horarioFuncionamentoRepository;
    private final BloqueioHorarioRepository bloqueioHorarioRepository;
    private final AgendamentoRepository agendamentoRepository;

    public DisponibilidadeService(
            EstabelecimentoRepository estabelecimentoRepository,
            ServicoRepository servicoRepository,
            HorarioFuncionamentoRepository horarioFuncionamentoRepository,
            BloqueioHorarioRepository bloqueioHorarioRepository,
            AgendamentoRepository agendamentoRepository
    ) {
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.servicoRepository = servicoRepository;
        this.horarioFuncionamentoRepository = horarioFuncionamentoRepository;
        this.bloqueioHorarioRepository = bloqueioHorarioRepository;
        this.agendamentoRepository = agendamentoRepository;
    }

    /**
     * Converte o dia da semana do Java (1=Segunda..7=Domingo) para o padrão da tabela compartilhada (0=Domingo..6=Sábado).
     */
    private int converterDiaSemana(LocalDate data) {
        int valorIso = data.getDayOfWeek().getValue();
        return valorIso == 7 ? 0 : valorIso;
    }

    /**
     * Faz parse tolerante de strings de horário ("HH:mm", "H:mm" ou "HH:mm:ss").
     */
    private LocalTime parseHorarioSeguro(String valor, LocalTime fallback) {
        if (valor == null || valor.isBlank()) {
            return fallback;
        }
        String limpo = valor.trim();
        int primeiroDoisPontos = limpo.indexOf(':');
        if (primeiroDoisPontos > 0) {
            int segundoDoisPontos = limpo.indexOf(':', primeiroDoisPontos + 1);
            if (segundoDoisPontos > 0) {
                limpo = limpo.substring(0, segundoDoisPontos);
            }
        }
        try {
            return LocalTime.parse(limpo, TIME_PARSER);
        } catch (Exception ex) {
            return fallback;
        }
    }

    /**
     * Verifica sobreposição entre dois intervalos [inicioA, fimA) e [inicioB, fimB).
     */
    private boolean sobrepoe(LocalTime inicioA, LocalTime fimA, LocalTime inicioB, LocalTime fimB) {
        return inicioA.isBefore(fimB) && fimA.isAfter(inicioB);
    }

    /**
     * Filtra bloqueios aplicáveis à loja inteira (profissionalId == null) ou ao profissional selecionado.
     */
    private List<BloqueioHorario> buscarBloqueiosAplicaveis(Integer empresaId, String dataStr, Integer profissionalId) {
        if (empresaId == null) {
            return Collections.emptyList();
        }
        List<BloqueioHorario> bloqueiosDia = bloqueioHorarioRepository.findByEmpresaIdAndDataBloqueio(empresaId, dataStr);
        return bloqueiosDia.stream()
                .filter(b -> b.getProfissionalId() == null
                        || (profissionalId != null && profissionalId.equals(b.getProfissionalId())))
                .toList();
    }

    /**
     * Retorna a grade de horários para uma loja, data, profissional e serviço,
     * classificando cada slot como DISPONIVEL, OCUPADO, BLOQUEADO, INTERVALO ou PASSADO.
     */
    @Transactional(readOnly = true)
    public DisponibilidadeDiaResponseDTO consultarDisponibilidade(
            Integer estabelecimentoId,
            String dataStr,
            Integer profissionalId,
            Integer servicoId
    ) {
        return consultarDisponibilidade(estabelecimentoId, dataStr, profissionalId, servicoId, null);
    }

    /**
     * Retorna a grade de horários para uma loja, data, profissional e serviço (ou duração total de múltiplos serviços),
     * classificando cada slot como DISPONIVEL, OCUPADO, BLOQUEADO, INTERVALO ou PASSADO.
     */
    @Transactional(readOnly = true)
    public DisponibilidadeDiaResponseDTO consultarDisponibilidade(
            Integer estabelecimentoId,
            String dataStr,
            Integer profissionalId,
            Integer servicoId,
            Integer duracaoMinutosInformada
    ) {
        Estabelecimento estabelecimento = estabelecimentoRepository.findById(estabelecimentoId)
                .orElseThrow(() -> new IllegalArgumentException("Estabelecimento não encontrado com o ID: " + estabelecimentoId));

        LocalDate data = LocalDate.parse(dataStr.trim());
        int diaSemana = converterDiaSemana(data);
        Integer empresaId = estabelecimento.getEmpresaId() != null
                ? estabelecimento.getEmpresaId()
                : estabelecimento.getId();

        int duracaoMinutos = 60;
        if (duracaoMinutosInformada != null && duracaoMinutosInformada > 0) {
            duracaoMinutos = duracaoMinutosInformada;
        } else if (servicoId != null) {
            duracaoMinutos = servicoRepository.findById(servicoId)
                    .map(Servico::getDuracaoMinutos)
                    .filter(d -> d != null && d > 0)
                    .orElse(60);
        }

        // 1. Verifica horário de funcionamento cadastrado na gestão web
        LocalTime abertura = ABERTURA_PADRAO;
        LocalTime fechamento = FECHAMENTO_PADRAO;
        LocalTime intervaloInicio = null;
        LocalTime intervaloFim = null;

        List<HorarioFuncionamento> horariosLoja = horarioFuncionamentoRepository.findByEmpresaId(empresaId);
        if (!horariosLoja.isEmpty()) {
            Optional<HorarioFuncionamento> horarioDiaOpt = horariosLoja.stream()
                    .filter(h -> h.getDiaSemana() != null && h.getDiaSemana() == diaSemana)
                    .findFirst();

            if (horarioDiaOpt.isEmpty() || horarioDiaOpt.get().getAbre() == null || horarioDiaOpt.get().getAbre() == 0) {
                return new DisponibilidadeDiaResponseDTO(
                        dataStr,
                        false,
                        null,
                        null,
                        "Estabelecimento fechado neste dia.",
                        Collections.emptyList()
                );
            }

            HorarioFuncionamento hf = horarioDiaOpt.get();
            abertura = parseHorarioSeguro(hf.getHorarioAbertura(), ABERTURA_PADRAO);
            fechamento = parseHorarioSeguro(hf.getHorarioFechamento(), FECHAMENTO_PADRAO);
            intervaloInicio = parseHorarioSeguro(hf.getIntervaloInicio(), null);
            intervaloFim = parseHorarioSeguro(hf.getIntervaloFim(), null);
        }

        // 2. Verifica bloqueios de horário cadastrados na gestão web para esta data
        List<BloqueioHorario> bloqueios = buscarBloqueiosAplicaveis(empresaId, dataStr, profissionalId);
        for (BloqueioHorario b : bloqueios) {
            boolean diaInteiro = (b.getHorarioInicio() == null || b.getHorarioInicio().isBlank())
                    || (b.getHorarioFim() == null || b.getHorarioFim().isBlank());
            if (diaInteiro) {
                String msg = (b.getMotivo() != null && !b.getMotivo().isBlank())
                        ? "Agenda bloqueada: " + b.getMotivo()
                        : "Agenda bloqueada neste dia pelo estabelecimento.";
                return new DisponibilidadeDiaResponseDTO(
                        dataStr,
                        false,
                        abertura.format(TIME_FORMATTER),
                        fechamento.format(TIME_FORMATTER),
                        msg,
                        Collections.emptyList()
                );
            }
        }

        // 3. Busca todos os agendamentos ativos do profissional neste dia (inclusive registros da web sem horario_fim)
        List<Agendamento> agendamentosDia = Collections.emptyList();
        if (profissionalId != null) {
            List<Agendamento> ativos = agendamentoRepository.findAtivosDoProfissionalNaData(profissionalId, dataStr);
            if (ativos != null && !ativos.isEmpty()) {
                agendamentosDia = ativos;
            } else {
                List<Agendamento> fallback = agendamentoRepository.buscarConflitos(profissionalId, dataStr, "00:00", "23:59");
                agendamentosDia = fallback != null ? fallback : Collections.emptyList();
            }
        }

        // 4. Monta a grade de horários respeitando abertura, fechamento, intervalo, bloqueios e agendamentos
        List<HorarioSlotDTO> slots = new ArrayList<>();
        LocalDateTime agora = LocalDateTime.now(ZONA_BRASIL);

        LocalTime cursor = abertura;
        while (cursor.isBefore(fechamento)) {
            LocalTime slotFim = cursor.plusMinutes(duracaoMinutos);
            boolean ultrapassaFechamento = !slotFim.isAfter(cursor) || slotFim.isAfter(fechamento);
            String horarioStr = cursor.format(TIME_FORMATTER);

            String status = "DISPONIVEL";
            String motivo = null;
            boolean disponivel = true;

            if (LocalDateTime.of(data, cursor).isBefore(agora)) {
                disponivel = false;
                status = "PASSADO";
                motivo = "Horário já passou";
            } else if (ultrapassaFechamento) {
                disponivel = false;
                status = "FORA_EXPEDIENTE";
                motivo = "Ultrapassa o horário de fechamento (" + fechamento.format(TIME_FORMATTER) + ")";
            } else if (intervaloInicio != null && intervaloFim != null
                    && sobrepoe(cursor, slotFim, intervaloInicio, intervaloFim)) {
                disponivel = false;
                status = "INTERVALO";
                motivo = "Intervalo do estabelecimento";
            } else {
                // Verifica bloqueio pontual
                for (BloqueioHorario b : bloqueios) {
                    LocalTime bIni = parseHorarioSeguro(b.getHorarioInicio(), null);
                    LocalTime bFim = parseHorarioSeguro(b.getHorarioFim(), null);
                    if (bIni != null && bFim != null && sobrepoe(cursor, slotFim, bIni, bFim)) {
                        disponivel = false;
                        status = "BLOQUEADO";
                        motivo = (b.getMotivo() != null && !b.getMotivo().isBlank())
                                ? b.getMotivo()
                                : "Horário bloqueado pela loja";
                        break;
                    }
                }

                // Se não está bloqueado, verifica se colide com agendamento ativo do profissional
                if (disponivel) {
                    for (Agendamento a : agendamentosDia) {
                        LocalTime aIni = parseHorarioSeguro(a.getHorarioInicio() != null ? a.getHorarioInicio() : a.getHorario(), null);
                        if (aIni == null) {
                            continue;
                        }
                        LocalTime aFim = parseHorarioSeguro(a.getHorarioFim(), null);
                        if (aFim == null) {
                            int duracaoExistente = (a.getServicoId() != null)
                                    ? servicoRepository.findById(a.getServicoId())
                                            .map(Servico::getDuracaoMinutos)
                                            .filter(d -> d != null && d > 0)
                                            .orElse(60)
                                    : 60;
                            aFim = aIni.plusMinutes(duracaoExistente);
                        }
                        if (sobrepoe(cursor, slotFim, aIni, aFim)) {
                            disponivel = false;
                            status = "OCUPADO";
                            motivo = "Horário já reservado";
                            break;
                        }
                    }
                }
            }

            slots.add(new HorarioSlotDTO(horarioStr, disponivel, status, motivo));

            LocalTime proximo = cursor.plusMinutes(PASSO_MINUTOS);
            if (!proximo.isAfter(cursor)) {
                break; // proteção contra virada de meia-noite
            }
            cursor = proximo;
        }

        long totalLivres = slots.stream().filter(HorarioSlotDTO::disponivel).count();
        String mensagem = totalLivres > 0
                ? totalLivres + (totalLivres == 1 ? " horário livre" : " horários livres")
                : "Todos os horários estão ocupados ou bloqueados nesta data.";

        return new DisponibilidadeDiaResponseDTO(
                dataStr,
                true,
                abertura.format(TIME_FORMATTER),
                fechamento.format(TIME_FORMATTER),
                intervaloInicio != null ? intervaloInicio.format(TIME_FORMATTER) : null,
                intervaloFim != null ? intervaloFim.format(TIME_FORMATTER) : null,
                mensagem,
                slots
        );
    }

    /**
     * Valida no ato do agendamento se a loja abre na data/horário solicitado e se não há bloqueio ativo.
     * Lança IllegalArgumentException (HTTP 409) em caso de violação.
     */
    @Transactional(readOnly = true)
    public void validarFuncionamentoEBloqueios(
            Integer empresaId,
            Integer profissionalId,
            LocalDate data,
            LocalTime horarioInicio,
            LocalTime horarioFim
    ) {
        if (empresaId == null) {
            return;
        }

        int diaSemana = converterDiaSemana(data);
        String dataStr = data.toString();

        // 1. Valida horário de funcionamento (somente se a empresa tiver horários cadastrados)
        List<HorarioFuncionamento> horariosLoja = horarioFuncionamentoRepository.findByEmpresaId(empresaId);
        if (!horariosLoja.isEmpty()) {
            Optional<HorarioFuncionamento> horarioDiaOpt = horariosLoja.stream()
                    .filter(h -> h.getDiaSemana() != null && h.getDiaSemana() == diaSemana)
                    .findFirst();

            if (horarioDiaOpt.isEmpty() || horarioDiaOpt.get().getAbre() == null || horarioDiaOpt.get().getAbre() == 0) {
                throw new IllegalArgumentException("O estabelecimento está fechado na data selecionada.");
            }

            HorarioFuncionamento hf = horarioDiaOpt.get();
            LocalTime abertura = parseHorarioSeguro(hf.getHorarioAbertura(), ABERTURA_PADRAO);
            LocalTime fechamento = parseHorarioSeguro(hf.getHorarioFechamento(), FECHAMENTO_PADRAO);

            if (horarioInicio.isBefore(abertura) || !horarioFim.isAfter(horarioInicio) || horarioFim.isAfter(fechamento)) {
                throw new IllegalArgumentException(
                        "Horário fora do funcionamento da loja (" + abertura.format(TIME_FORMATTER)
                                + " às " + fechamento.format(TIME_FORMATTER) + ")."
                );
            }

            LocalTime intervaloInicio = parseHorarioSeguro(hf.getIntervaloInicio(), null);
            LocalTime intervaloFim = parseHorarioSeguro(hf.getIntervaloFim(), null);
            if (intervaloInicio != null && intervaloFim != null
                    && sobrepoe(horarioInicio, horarioFim, intervaloInicio, intervaloFim)) {
                throw new IllegalArgumentException(
                        "Horário coincide com o intervalo do estabelecimento ("
                                + intervaloInicio.format(TIME_FORMATTER) + " às "
                                + intervaloFim.format(TIME_FORMATTER) + ")."
                );
            }
        }

        // 2. Valida bloqueios pontuais na tabela bloqueios_horarios
        List<BloqueioHorario> bloqueios = buscarBloqueiosAplicaveis(empresaId, dataStr, profissionalId);
        for (BloqueioHorario b : bloqueios) {
            boolean diaInteiro = (b.getHorarioInicio() == null || b.getHorarioInicio().isBlank())
                    || (b.getHorarioFim() == null || b.getHorarioFim().isBlank());
            if (diaInteiro) {
                String motivo = (b.getMotivo() != null && !b.getMotivo().isBlank())
                        ? " (" + b.getMotivo() + ")"
                        : "";
                throw new IllegalArgumentException("A agenda está bloqueada para esta data" + motivo + ".");
            }

            LocalTime bIni = parseHorarioSeguro(b.getHorarioInicio(), null);
            LocalTime bFim = parseHorarioSeguro(b.getHorarioFim(), null);
            if (bIni != null && bFim != null && sobrepoe(horarioInicio, horarioFim, bIni, bFim)) {
                String motivo = (b.getMotivo() != null && !b.getMotivo().isBlank())
                        ? " (" + b.getMotivo() + ")"
                        : "";
                throw new IllegalArgumentException(
                        "O horário solicitado está bloqueado pelo estabelecimento" + motivo + "."
                );
            }
        }
    }

    /**
     * Verifica com LocalTime (imune a diferenças de formato como "9:00" vs "09:00" ou horario_fim nulo)
     * se já existe qualquer agendamento ativo do profissional sobrepondo o intervalo [horarioInicio, horarioFim).
     */
    @Transactional(readOnly = true)
    public boolean existeConflitoAgendamento(
            Integer profissionalId,
            String dataStr,
            LocalTime horarioInicio,
            LocalTime horarioFim
    ) {
        if (profissionalId == null || dataStr == null || horarioInicio == null || horarioFim == null) {
            return false;
        }
        List<Agendamento> ativos = agendamentoRepository.findAtivosDoProfissionalNaData(profissionalId, dataStr);
        if (ativos == null || ativos.isEmpty()) {
            return false;
        }
        for (Agendamento a : ativos) {
            LocalTime aIni = parseHorarioSeguro(
                    a.getHorarioInicio() != null ? a.getHorarioInicio() : a.getHorario(),
                    null
            );
            if (aIni == null) {
                continue;
            }
            LocalTime aFim = parseHorarioSeguro(a.getHorarioFim(), null);
            if (aFim == null) {
                int duracaoExistente = (a.getServicoId() != null)
                        ? servicoRepository.findById(a.getServicoId())
                                .map(Servico::getDuracaoMinutos)
                                .filter(d -> d != null && d > 0)
                                .orElse(60)
                        : 60;
                aFim = aIni.plusMinutes(duracaoExistente);
            }
            if (sobrepoe(horarioInicio, horarioFim, aIni, aFim)) {
                return true;
            }
        }
        return false;
    }
}
