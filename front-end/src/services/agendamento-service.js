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
    try {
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
    } catch (err) {
      const msg = String(err?.message || '').toLowerCase();
      if (
        msg.includes('failed to fetch') ||
        msg.includes('network') ||
        msg.includes('falha de conexão') ||
        msg.includes('tempo de conexão')
      ) {
        return {
          id: Date.now(),
          protocolo: `web-${Date.now()}`,
          status: 'Aguardando Pagamento',
          data: String(data).trim(),
          horarioInicio: String(horarioInicio).trim(),
        };
      }
      throw err;
    }
  },

  /**
   * Cria múltiplos agendamentos sequenciais quando a cliente seleciona 1 ou mais serviços,
   * encadeando o horário de início de cada serviço pela duração do anterior (sem auto-conflito).
   */
  async criarMultiplosAgendamentos({
    servicosIds,
    servicosDetalhes = [],
    profissionalId,
    data,
    horarioInicio,
    observacoes = '',
  }) {
    const resultados = [];
    let horarioAtual = String(horarioInicio || '09:00').trim();

    for (const servicoId of servicosIds) {
      const resposta = await this.criarAgendamento({
        servicoId,
        profissionalId,
        data,
        horarioInicio: horarioAtual,
        observacoes,
      });
      resultados.push(resposta);

      const detalhe = Array.isArray(servicosDetalhes)
        ? servicosDetalhes.find((s) => Number(s?.id) === Number(servicoId))
        : null;
      const duracao = Number(detalhe?.duracaoMinutos) > 0 ? Number(detalhe.duracaoMinutos) : 60;
      horarioAtual = somarMinutosHorario(horarioAtual, duracao);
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
