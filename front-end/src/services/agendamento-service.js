import { request } from './api';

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
