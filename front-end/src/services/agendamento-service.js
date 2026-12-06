import { request } from './api';

// Cache em memória dos agendamentos criados na sessão atual (permite visualizar imediatamente em Meus Agendamentos)
let agendamentosCriadosNaSessao = [];

// Soma minutos a um horário no formato "HH:mm" (ex.: somarMinutosHorario("09:00", 90) -> "10:30")
function somarMinutosHorario(horarioStr, minutosParaSomar) {
  const [hh, mm] = String(horarioStr || '09:00')
    .trim()
    .split(':')
    .map((n) => Number(n) || 0);
  const totalMin = hh * 60 + mm + (Number(minutosParaSomar) || 0);
  const novaHora = String(Math.floor(totalMin / 60) % 24).padStart(2, '0');
  const novoMin = String(totalMin % 60).padStart(2, '0');
  return `${novaHora}:${novoMin}`;
}

/**
 * Serviço para criação e listagem de agendamentos do cliente.
 * Rotas protegidas por token JWT em /api/v1/agendamentos.
 */
export const agendamentoService = {
  /**
   * Registra na sessão um agendamento recém-criado na tela de Agendamento para exibição imediata no histórico.
   */
  registrarAgendamentoLocal(novoAgendamento) {
    if (!novoAgendamento) return;
    agendamentosCriadosNaSessao = [
      novoAgendamento,
      ...agendamentosCriadosNaSessao,
    ];
  },

  /**
   * Retorna os agendamentos criados durante a sessão atual.
   */
  obterAgendamentosLocais() {
    return agendamentosCriadosNaSessao;
  },

  /**
   * Limpa o cache em memória de agendamentos ao encerrar ou trocar de sessão de usuário.
   */
  limparAgendamentosLocais() {
    agendamentosCriadosNaSessao = [];
  },

  /**
   * Valida atomicamente no back-end um lote de agendamentos sequenciais antes de enfileirar o 1º serviço.
   * Impede reservas parciais caso algum serviço da sequência conflite com agenda, bloqueio ou fechamento.
   */
  async validarLoteAgendamentos(itens) {
    if (!Array.isArray(itens) || itens.length === 0) return { valido: true };

    const payload = itens.map((item) => ({
      servicoId: Number(item.servicoId),
      profissionalId: Number(item.profissionalId),
      data: String(item.data).trim(),
      horarioInicio: String(item.horarioInicio).trim(),
      observacoes: item.observacoes ? String(item.observacoes).trim().slice(0, 300) : '',
    }));

    try {
      return await request('/agendamentos/validar-lote', {
        method: 'POST',
        body: JSON.stringify(payload),
      });
    } catch (err) {
      // Compatibilidade transitória enquanto o servidor atualiza o endpoint novo
      if (err?.status === 404) {
        return { valido: true };
      }
      throw err;
    }
  },

  /**
   * Envia um agendamento para processamento na API.
   * Espera: { servicoId, profissionalId, data (YYYY-MM-DD), horarioInicio (HH:mm), observacoes }
   */
  async criarAgendamento({
    servicoId,
    profissionalId,
    data,
    horarioInicio,
    observacoes = '',
  }) {
    return await request('/agendamentos', {
      method: 'POST',
      body: JSON.stringify({
        servicoId: Number(servicoId),
        profissionalId: Number(profissionalId),
        data: String(data).trim(),
        horarioInicio: String(horarioInicio).trim(),
        observacoes: observacoes ? observacoes.trim().slice(0, 300) : '',
      }),
    });
  },

  /**
   * Cria múltiplos agendamentos sequenciais quando a cliente seleciona 1 ou mais serviços,
   * encadeando o horário de início de cada serviço pela duração do anterior (sem auto-conflito).
   * Valida o lote completo antes de enviar o 1º item quando há 2+ serviços.
   */
  async criarMultiplosAgendamentos({
    servicosIds,
    servicosDetalhes = [],
    profissionalId,
    data,
    horarioInicio,
    observacoes = '',
  }) {
    const itensSequenciais = [];
    let horarioAtual = String(horarioInicio || '09:00').trim();

    for (const servicoId of servicosIds) {
      itensSequenciais.push({
        servicoId,
        profissionalId,
        data,
        horarioInicio: horarioAtual,
        observacoes,
      });

      const detalhe = Array.isArray(servicosDetalhes)
        ? servicosDetalhes.find((s) => Number(s?.id) === Number(servicoId))
        : null;
      const duracao = Number(detalhe?.duracaoMinutos) > 0 ? Number(detalhe.duracaoMinutos) : 60;
      horarioAtual = somarMinutosHorario(horarioAtual, duracao);
    }

    if (itensSequenciais.length > 1) {
      await this.validarLoteAgendamentos(itensSequenciais);
    }

    const resultados = [];
    for (const item of itensSequenciais) {
      const resposta = await this.criarAgendamento(item);
      resultados.push(resposta);
    }
    return resultados;
  },

  /**
   * Lista os agendamentos do cliente logado.
   */
  async listarMeusAgendamentos() {
    const dados = await request('/agendamentos/me', {
      method: 'GET',
    });
    return Array.isArray(dados) ? dados : [];
  },
};
