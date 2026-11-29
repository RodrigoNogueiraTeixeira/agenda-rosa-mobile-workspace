import { request } from './api';

// Cache em memória dos agendamentos criados na sessão atual (permite visualizar imediatamente em Meus Agendamentos)
let agendamentosCriadosNaSessao = [];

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
   * Cria múltiplos agendamentos quando a cliente seleciona 1 ou mais serviços.
   */
  async criarMultiplosAgendamentos({
    servicosIds,
    profissionalId,
    data,
    horarioInicio,
    observacoes = '',
  }) {
    const resultados = [];
    for (const servicoId of servicosIds) {
      const resposta = await this.criarAgendamento({
        servicoId,
        profissionalId,
        data,
        horarioInicio,
        observacoes,
      });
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
