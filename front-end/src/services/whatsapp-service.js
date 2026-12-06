import { request } from './api';

export const TIPO_LEMBRETE_VESPERA = 'VESPERA_1_DIA';
export const TIPO_LEMBRETE_1H30 = 'PRE_ATENDIMENTO_1H30';

/**
 * Gera o link direto de mapa sem parâmetros '?' (/maps/place/...) para evitar
 * erros de codificação (%3F / 404) ao abrir a partir do WhatsApp.
 */
export function gerarLinkGps(endereco = '', latitude = null, longitude = null) {
  if (latitude && longitude) {
    return `https://www.google.com/maps/place/${latitude},${longitude}`;
  }
  if (endereco && !endereco.toLowerCase().includes('consulte no aplicativo')) {
    return `https://www.google.com/maps/place/${encodeURIComponent(endereco)}`;
  }
  return 'https://www.google.com/maps';
}

/**
 * MENSAGEM 1: Lembrete de Véspera (1 dia antes, avisando sobre o agendamento de amanhã).
 * Informa: Nome da cliente, estabelecimento, serviço contratado e link direto de GPS.
 */
export function montarMensagemLembreteVespera({
  nomeCliente = 'Cliente',
  estabelecimentoNome = 'Estabelecimento Parceiro',
  nomeServico = 'Procedimento de Beleza',
  profissional = 'Especialista',
  dataAgendamento = 'Amanhã',
  horarioInicio = '10:00',
  enderecoEstabelecimento = 'Consulte no aplicativo Agenda Rosa',
  latitude = null,
  longitude = null,
  linkGps = null,
}) {
  const link = linkGps || gerarLinkGps(enderecoEstabelecimento, latitude, longitude);

  return [
    '🌸 *Agenda Rosa — Lembrete de Agendamento para Amanhã*',
    '',
    `Olá, *${nomeCliente}*! Tudo bem? ✨`,
    'Passando para lembrar que você tem um horário de autocuidado agendado para *amanhã*!',
    '',
    '📋 *Detalhes do seu Agendamento para Amanhã:*',
    `• *Estabelecimento:* ${estabelecimentoNome}`,
    `• *Serviço:* ${nomeServico}`,
    `• *Profissional:* ${profissional}`,
    `• *Data:* Amanhã (${dataAgendamento})`,
    `• *Horário:* às *${horarioInicio}*`,
    `• *Endereço:* ${enderecoEstabelecimento}`,
    `📍 *Como chegar (GPS):* ${link}`,
    '',
    '⏰ Também enviaremos um lembrete rápido *1 hora e 30 minutos antes* do seu horário amanhã para que você possa se programar com tranquilidade.',
    '',
    'Caso precise de qualquer informação ou ajuste de horário prévio, entre em contato pelo aplicativo. Até amanhã! 💖',
  ].join('\n');
}

/**
 * MENSAGEM 2: Lembrete de Pré-atendimento (1 hora e 30 minutos antes do início).
 * Informa: Nome da cliente, estabelecimento, serviço contratado e link direto de GPS.
 */
export function montarMensagemLembreteUmaHoraEMeia({
  nomeCliente = 'Cliente',
  estabelecimentoNome = 'Estabelecimento Parceiro',
  nomeServico = 'Procedimento de Beleza',
  profissional = 'Especialista',
  dataAgendamento = 'Hoje',
  horarioInicio = '14:30',
  enderecoEstabelecimento = 'Consulte no aplicativo Agenda Rosa',
  latitude = null,
  longitude = null,
  linkGps = null,
}) {
  const link = linkGps || gerarLinkGps(enderecoEstabelecimento, latitude, longitude);

  return [
    '🌸 *Agenda Rosa — Lembrete de Atendimento*',
    '',
    `Olá, *${nomeCliente}*! Tudo bem? ✨`,
    'Passando para lembrar que o seu momento de autocuidado está próximo: falta *1 hora e 30 minutos* para o seu atendimento!',
    '',
    '📋 *Resumo do seu Agendamento:*',
    `• *Estabelecimento:* ${estabelecimentoNome}`,
    `• *Serviço:* ${nomeServico}`,
    `• *Profissional:* ${profissional}`,
    `• *Data e Horário:* ${dataAgendamento} às *${horarioInicio}*`,
    `• *Endereço:* ${enderecoEstabelecimento}`,
    `📍 *Como chegar (GPS):* ${link}`,
    '',
    'Recomendamos chegar com 5 a 10 minutos de antecedência para realizar seu check-in com tranquilidade. Desejamos um excelente atendimento! 💖',
  ].join('\n');
}

/**
 * Mantém compatibilidade padrão.
 */
export function montarMensagemLembreteWhatsapp(dados = {}) {
  if (dados.tipoLembrete === TIPO_LEMBRETE_VESPERA || dados.tipo === 'VESPERA') {
    return montarMensagemLembreteVespera(dados);
  }
  return montarMensagemLembreteUmaHoraEMeia(dados);
}

/**
 * Formata telefone brasileiro para padrão internacional E.164 (55 + DDD + Número).
 */
export function formatarTelefoneWhatsapp(telefone = '') {
  const digitos = String(telefone || '').replace(/\D/g, '');
  if (!digitos) return '';
  if (digitos.startsWith('55') && digitos.length >= 12) {
    return digitos;
  }
  return `55${digitos}`;
}

/**
 * Mascara o telefone para exibição segura (LGPD), preservando apenas prefixo e 4 dígitos finais.
 */
export function mascararTelefoneWhatsapp(telefone = '') {
  const digitos = String(telefone || '').replace(/\D/g, '');
  if (!digitos) return '';
  if (digitos.length <= 4) return '****';
  if (digitos.length <= 8) {
    return `${'*'.repeat(digitos.length - 4)}${digitos.slice(-4)}`;
  }
  const prefixoLen = digitos.startsWith('55') ? 4 : 2;
  const prefixo = digitos.slice(0, prefixoLen);
  const sufixo = digitos.slice(-4);
  const meioLen = Math.max(4, digitos.length - prefixoLen - 4);
  return `${prefixo}${'*'.repeat(meioLen)}${sufixo}`;
}

/**
 * Gera a URL oficial wa.me do WhatsApp com a mensagem codificada.
 */
export function gerarLinkWhatsapp(telefone, mensagem) {
  const numeroE164 = formatarTelefoneWhatsapp(telefone);
  const textoCodificado = encodeURIComponent(mensagem || '')
    .replace(/\(/g, '%28')
    .replace(/\)/g, '%29');
  return numeroE164
    ? `https://wa.me/${numeroE164}?text=${textoCodificado}`
    : `https://wa.me/?text=${textoCodificado}`;
}

export const whatsappService = {
  /**
   * Dispara na API o lembrete (VESPERA ou PRE_ATENDIMENTO).
   */
  async dispararLembreteWhatsapp(agendamentoId, dadosFallback = {}, tipo = 'PRE_ATENDIMENTO') {
    try {
      if (agendamentoId) {
        return await request(`/estabelecimentos/whatsapp/lembrete/${agendamentoId}/disparar?tipo=${tipo}`, {
          method: 'POST',
        });
      }
    } catch (error) {
      // Fallback seguro local
    }

    const tipoFinal = tipo === 'VESPERA' ? TIPO_LEMBRETE_VESPERA : TIPO_LEMBRETE_1H30;
    const linkGps = dadosFallback.linkGps || gerarLinkGps(
      dadosFallback.enderecoEstabelecimento,
      dadosFallback.latitude,
      dadosFallback.longitude
    );

    const dadosComGps = { ...dadosFallback, linkGps };
    const mensagemFormatada = tipoFinal === TIPO_LEMBRETE_VESPERA
      ? montarMensagemLembreteVespera(dadosComGps)
      : montarMensagemLembreteUmaHoraEMeia(dadosComGps);

    const whatsappUrl = gerarLinkWhatsapp(dadosFallback.telefoneCliente, mensagemFormatada);

    return {
      agendamentoId: agendamentoId || 1,
      ...dadosComGps,
      telefoneCliente: mascararTelefoneWhatsapp(dadosFallback.telefoneCliente),
      tipoLembrete: tipoFinal,
      minutosRestantes: tipoFinal === TIPO_LEMBRETE_VESPERA ? 1440 : 90,
      mensagemFormatada,
      whatsappUrl,
      statusEnvio: 'PRONTO_PARA_ENVIO',
    };
  },

  /**
   * Lista os lembretes configurados dos agendamentos ativos do cliente autenticado (via JWT).
   */
  async listarMeusLembretes() {
    return request('/estabelecimentos/whatsapp/lembretes/meus', {
      method: 'GET',
    });
  },

  /**
   * Dispara os agendamentos ativos do cliente autenticado em blocos de texto separados para o WhatsApp
   * (silencioso via Meta Cloud API em produção, ou retornando os blocos/links em fallback local).
   */
  async enviarMeusAgendamentosWhatsapp() {
    return request('/estabelecimentos/whatsapp/lembretes/enviar-meus', {
      method: 'POST',
    });
  },
};
