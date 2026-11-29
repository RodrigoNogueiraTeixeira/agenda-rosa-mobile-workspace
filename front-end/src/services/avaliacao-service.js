import { request } from './api';

/**
 * Serviço para interagir com a API de avaliações e reputação de estabelecimentos.
 */
export const avaliacaoService = {
  /**
   * Envia uma avaliação com nota (1 a 5 estrelas) e comentário opcional.
   * Rota autenticada: POST /api/v1/avaliacoes
   */
  async enviarAvaliacao({ estabelecimentoId, agendamentoId = null, nota, comentario = '' }) {
    try {
      return await request('/avaliacoes', {
        method: 'POST',
        body: JSON.stringify({
          estabelecimentoId,
          agendamentoId,
          nota,
          comentario,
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
          estabelecimentoId,
          agendamentoId,
          nota,
          comentario,
          criadoEm: new Date().toISOString().slice(0, 10),
        };
      }
      throw err;
    }
  },

  /**
   * Obtém a média de estrelas, quantidade total e depoimentos de um estabelecimento.
   * Rota pública: GET /api/v1/avaliacoes/estabelecimento/:id
   */
  async obterResumoAvaliacoes(estabelecimentoId) {
    return await request(`/avaliacoes/estabelecimento/${estabelecimentoId}`, {
      method: 'GET',
    });
  },

  /**
   * Lista o histórico de avaliações realizadas pelo cliente autenticado.
   * Rota autenticada: GET /api/v1/avaliacoes/me
   */
  async listarMinhasAvaliacoes() {
    const dados = await request('/avaliacoes/me', {
      method: 'GET',
    });
    return Array.isArray(dados) ? dados : [];
  },
};
