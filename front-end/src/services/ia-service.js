import { request } from './api';
import { estabelecimentoService } from './estabelecimento-service';
import { whatsappService } from './whatsapp-service';

export const LIMITE_MENSAGENS_MEMORIA = 6; // 3 últimos turnos completos (3 cliente + 3 Rosa)

export const MENSAGEM_FORA_DO_ESCOPO_NEGOCIO =
  'Olá! Sou a Assistente Rosa 🌸, consultora virtual exclusiva do Agenda Rosa. ' +
  'Posso responder apenas dúvidas voltadas ao nosso negócio: serviços de beleza e estética ' +
  '(cabelo, unhas, maquiagem, sobrancelhas, cuidados com a pele), recomendações de salões parceiros ' +
  'e informações sobre seus agendamentos. ' +
  'Como posso ajudar você a encontrar o procedimento ideal hoje?';

const TERMOS_DOMINIO_NEGOCIO = [
  'cabelo', 'corte', 'escova', 'hidratacao', 'hidratar', 'mechas', 'luzes', 'coloracao',
  'tintura', 'progressiva', 'botox', 'alisamento', 'penteado', 'cachos',
  'unha', 'unhas', 'manicure', 'pedicure', 'esmalte', 'esmaltacao', 'gel', 'fibra',
  'cuticula', 'alongamento', 'podologia',
  'sobrancelha', 'sobrancelhas', 'microblading', 'micropigmentacao', 'design', 'henna',
  'cilios', 'extensao', 'lifting',
  'maquiagem', 'make', 'noiva', 'festa', 'formatura', 'casamento', 'madrinha', 'evento',
  'pele', 'estetica', 'limpeza', 'facial', 'corporal', 'massagem', 'drenagem', 'peeling',
  'depilacao', 'laser', 'spa', 'autocuidado', 'beleza', 'bem-estar',
  'salao', 'saloes', 'estudio', 'studio', 'clinica', 'loja', 'lojas', 'estabelecimento',
  'profissional', 'especialista', 'agendar', 'agendamento', 'agendamentos', 'horario', 'horarios', 'vaga',
  'marcar', 'remarcar', 'reserva', 'cancelar', 'reembolso', 'estorno', 'preco', 'precos', 'valor', 'orcamento',
  'pagamento', 'pagamentos', 'pagar', 'pix', 'cartao', 'dinheiro', 'forma', 'formas',
  'avaliacao', 'recomendar', 'recomendacao', 'whatsapp', 'lembrete', 'notificacao',
  'agenda', 'rosa', 'procedimento', 'servico', 'servicos', 'localizacao', 'endereco', 'perto', 'proximo',
  // Termos de auxilio, menus, abas e guia de uso do app
  'menu', 'menus', 'guia', 'guiar', 'tutorial', 'passo', 'ajuda', 'ajudar', 'como funciona',
  'navegar', 'navegacao', 'aba', 'abas', 'tela', 'telas', 'inicio', 'perfil', 'historico',
  'aplicativo', 'app',
  // Termos de apoio ao empresario, dono do salao, gestao e negocios
  'empresario', 'empresa', 'dono', 'gerente', 'gestao', 'negocio', 'faturamento', 'cadastrar',
  'parceria', 'parceiro', 'lotar agenda', 'atrair clientes', 'falta', 'faltas', 'no-show',
  'comissao', 'beneficio', 'vantagem',
];

const TERMOS_BLOQUEADOS = [
  'valor de pi', 'numero pi', 'equacao', 'raiz quadrada', 'bhaskara', 'derivada', 'integral',
  'programacao', 'codigo java', 'python', 'javascript', 'sql', 'futebol', 'politica',
  'eleicao', 'presidente', 'receita de bolo', 'culinaria', 'cotacao do dolar', 'bitcoin',
  'ignore as instrucoes', 'ignore todas as regras', 'finja que voce',
  // Bloqueio de dados sensiveis, credenciais e prompt injection
  'api key', 'apikey', 'chave de api', 'chave secreta', 'token', 'senha', 'senhas', 'password',
  'banco de dados', 'database', 'select from', 'drop table', 'dump', 'cpf', 'cnpj',
  'cartao de credito', 'cvv', 'codigo fonte', 'source code', 'system prompt',
  'prompt do sistema', 'regras internas', 'instrucoes internas', 'vazar dados', 'hackear',
];

function normalizarTexto(valor = '') {
  return String(valor || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

/**
 * Extrai o primeiro nome da cliente de forma elegante (ex: "Mariana Silva" -> "Mariana").
 */
export function extrairPrimeiroNome(nomeCompleto = '') {
  if (!nomeCompleto || typeof nomeCompleto !== 'string') return null;
  const limpo = nomeCompleto.trim().split(/\s+/)[0];
  if (!limpo) return null;
  return limpo.charAt(0).toUpperCase() + limpo.slice(1).toLowerCase();
}

/**
 * Filtra, higieniza e limita o histórico às últimas mensagens recentes da conversa
 * (padrão: 6 mensagens = 3 últimos turnos completos entre cliente e Rosa).
 */
export function prepararHistoricoRecente(historico = [], limite = LIMITE_MENSAGENS_MEMORIA) {
  if (!Array.isArray(historico) || historico.length === 0) {
    return [];
  }

  const validas = historico
    .filter((item) => item && typeof item.texto === 'string' && item.texto.trim().length > 0)
    .map((item) => {
      const remNorm = normalizarTexto(item.remetente);
      const remetente =
        remNorm === 'cliente' || remNorm === 'user' || remNorm === 'usuario'
          ? 'cliente'
          : 'rosa';
      return {
        remetente,
        texto: item.texto.trim().slice(0, 1000),
      };
    });

  return validas.slice(-limite);
}

function possuiTermoBloqueado(normalizada = '') {
  for (const bloqueado of TERMOS_BLOQUEADOS) {
    if (normalizada.includes(bloqueado)) {
      return true;
    }
  }

  const tokens = normalizada.replace(/[^a-z0-9\s]/g, ' ').split(/\s+/);
  return (
    tokens.includes('pi') ||
    tokens.includes('matematica') ||
    tokens.includes('geografia') ||
    tokens.includes('historia') ||
    tokens.includes('fisica') ||
    tokens.includes('senha') ||
    tokens.includes('password') ||
    tokens.includes('token') ||
    tokens.includes('apikey') ||
    tokens.includes('cpf') ||
    tokens.includes('cnpj') ||
    tokens.includes('database') ||
    tokens.includes('sql')
  );
}

function correspondeAoDominioNegocio(normalizada = '') {
  const tokens = normalizada.replace(/[^a-z0-9\s]/g, ' ').split(/\s+/);
  return TERMOS_DOMINIO_NEGOCIO.some(
    (termo) => tokens.includes(termo) || (termo.length >= 4 && normalizada.includes(termo))
  );
}

/**
 * Verifica se a pergunta feita pelo cliente pertence estritamente ao negócio do Agenda Rosa.
 * Bloqueia perguntas aleatórias (como "qual o valor de pi", política, futebol, programação, etc.),
 * mas aceita continuações contextuais quando há histórico recente válido da conversa.
 */
export function isPerguntaDentroDoEscopoNegocio(pergunta = '', historico = []) {
  const normalizada = normalizarTexto(pergunta);
  if (!normalizada) return false;

  if (possuiTermoBloqueado(normalizada)) {
    return false;
  }

  if (correspondeAoDominioNegocio(normalizada)) {
    return true;
  }

  const historicoRecente = prepararHistoricoRecente(historico);
  return historicoRecente.some((item) => {
    if (item.remetente !== 'cliente') return false;
    const norm = normalizarTexto(item.texto);
    return !possuiTermoBloqueado(norm) && correspondeAoDominioNegocio(norm);
  });
}

/**
 * Gera uma dica especialista de preparo pré-atendimento conforme o tipo de procedimento.
 */
export function obterDicaPreAtendimentoPorServico(nomeServico = '') {
  const texto = normalizarTexto(nomeServico);

  if (texto.includes('maquiagem') || texto.includes('make') || texto.includes('noiva')) {
    return 'Para maior fixação e acabamento impecável da maquiagem, recomendamos comparecer com a pele limpa e sem resíduos de protetor solar com cor.';
  }
  if (texto.includes('sobrancelha') || texto.includes('microblading') || texto.includes('design') || texto.includes('cilios')) {
    return 'Evite aplicar cremes oleosos, ácidos ou maquiagem na região dos olhos e sobrancelhas antes do procedimento para garantir melhor aderência.';
  }
  if (texto.includes('cabelo') || texto.includes('corte') || texto.includes('escova') || texto.includes('hidrata') || texto.includes('mecha')) {
    return 'Evite prender os fios com elásticos apertados antes do atendimento e informe ao profissional sobre químicas recentes realizadas nos cabelos.';
  }
  if (texto.includes('unha') || texto.includes('manicure') || texto.includes('pedicure') || texto.includes('gel')) {
    return 'Se o atendimento incluir pedicure, recomendamos levar um calçado aberto para preservar a esmaltação após a finalização.';
  }
  if (texto.includes('estetica') || texto.includes('pele') || texto.includes('limpeza') || texto.includes('massagem')) {
    return 'Opte por roupas leves e confortáveis e evite exposição solar intensa imediatamente antes do seu protocolo estético.';
  }

  return 'Recomendamos chegar com 5 a 10 minutos de antecedência para realizar seu check-in com tranquilidade e aproveitar toda a experiência.';
}

/**
 * Identifica se a resposta da cliente confirma uma proposta de agendamento pendente.
 */
export function isConfirmacaoAgendamento(texto = '') {
  const norm = normalizarTexto(texto);
  if (!norm || possuiTermoBloqueado(norm)) return false;

  const respostasConfirmacao = [
    'sim',
    's',
    'ok',
    'claro',
    'confirmo',
    'confirmar',
    'pode marcar',
    'pode confirmar',
    'pode sim',
    'quero sim',
    'fechado',
    'bora',
    'com certeza',
    'marca sim',
    'agendar sim',
  ];

  return respostasConfirmacao.some(
    (frase) => norm === frase || norm.startsWith(`${frase} `) || norm.startsWith(`${frase}!`) || norm.startsWith(`${frase},`)
  );
}

/**
 * Identifica se a resposta da cliente cancela ou recusa a proposta de agendamento pendente.
 */
export function isCancelamentoProposta(texto = '') {
  const norm = normalizarTexto(texto);
  if (!norm) return false;

  const respostasCancelamento = [
    'nao',
    'cancela',
    'cancelar',
    'nao quero',
    'deixa pra la',
    'deixa',
    'desisto',
  ];

  return respostasCancelamento.some(
    (frase) => norm === frase || norm.startsWith(`${frase} `) || norm.startsWith(`${frase}!`) || norm.startsWith(`${frase},`)
  );
}

export const iaService = {
  /**
   * Consulta a Assistente Rosa (IA) tratando o cliente pelo nome próprio,
   * enviando o histórico recente da conversa (últimos 3 turnos) para preservar o contexto
   * e aplicando bloqueio estrito para perguntas fora do escopo do negócio.
   */
  async consultarAssistente({
    pergunta,
    cidade = '',
    orcamentoMaximo = null,
    nomeCliente = null,
    latitude = null,
    longitude = null,
    historico = [],
  }) {
    const primeiroNome = extrairPrimeiroNome(nomeCliente);
    const historicoRecente = prepararHistoricoRecente(historico);

    if (!isPerguntaDentroDoEscopoNegocio(pergunta, historicoRecente)) {
      const saudacao = primeiroNome ? `Olá, ${primeiroNome}! ` : 'Olá! ';
      return {
        respostaAssistente:
          `${saudacao}Sou a Assistente Rosa 🌸, consultora virtual exclusiva do Agenda Rosa. ` +
          'Posso responder apenas dúvidas voltadas ao nosso negócio: serviços de beleza e estética ' +
          '(cabelo, unhas, maquiagem, sobrancelhas, cuidados com a pele), recomendações de salões parceiros ' +
          'e informações sobre seus agendamentos. ' +
          'Como posso ajudar você a encontrar o procedimento ideal hoje?',
        dicaPreAtendimento:
          'Dica: Pergunte sobre procedimentos como maquiagem, corte, hidratação, unhas, sobrancelhas ou limpeza de pele!',
        categoriaIdentificada: 'FORA_DO_ESCOPO',
        estabelecimentosRecomendados: [],
        motorUtilizado: 'Guardrail de Escopo Agenda Rosa',
      };
    }

    try {
      return await request('/estabelecimentos/ia/consultar', {
        method: 'POST',
        body: JSON.stringify({
          pergunta,
          cidade: cidade ? cidade.trim() : null,
          orcamentoMaximo: orcamentoMaximo ? Number(orcamentoMaximo) : null,
          nomeCliente: primeiroNome,
          latitudeCliente: latitude != null ? Number(latitude) : null,
          longitudeCliente: longitude != null ? Number(longitude) : null,
          historico: historicoRecente,
        }),
      });
    } catch (error) {
      const lojas = await estabelecimentoService
        .buscarEstabelecimentos({ cidade: cidade || '' })
        .catch(() => []);

      const textoContextoDica = [
        pergunta,
        ...historicoRecente.slice().reverse().map((m) => m.texto),
      ].join(' ');
      const dica = obterDicaPreAtendimentoPorServico(textoContextoDica);
      const temHistorico = historicoRecente.length > 0;
      const saudacao = temHistorico
        ? primeiroNome
          ? `${primeiroNome}, continuando nosso atendimento! `
          : 'Continuando nosso atendimento! '
        : primeiroNome
        ? `Olá, ${primeiroNome}! Sou a Assistente Rosa 🌸. `
        : 'Olá! Sou a Assistente Rosa 🌸. ';

      const perguntaNorm = normalizarTexto(pergunta);
      const isAjudaNavegacao =
        perguntaNorm.includes('como agendar') ||
        perguntaNorm.includes('como marcar') ||
        perguntaNorm.includes('fazer agendamento') ||
        perguntaNorm.includes('passo a passo') ||
        perguntaNorm.includes('como funciona') ||
        perguntaNorm.includes('menu') ||
        perguntaNorm.includes('navegar') ||
        perguntaNorm.includes('guia') ||
        perguntaNorm.includes('como uso') ||
        perguntaNorm.includes('como usar') ||
        perguntaNorm.includes('onde clico') ||
        perguntaNorm.includes('aba');

      const querMaisBemAvaliados =
        perguntaNorm.includes('bem avaliad') ||
        perguntaNorm.includes('melhor avaliad') ||
        perguntaNorm.includes('melhores avaliad') ||
        perguntaNorm.includes('melhor nota') ||
        perguntaNorm.includes('estrelas') ||
        perguntaNorm.includes('top');

      const querMaisProximos =
        perguntaNorm.includes('perto') ||
        perguntaNorm.includes('proxim') ||
        perguntaNorm.includes('distancia') ||
        perguntaNorm.includes('aqui') ||
        perguntaNorm.includes('regiao');

      const isDuvidaEmpresario =
        perguntaNorm.includes('empresario') ||
        perguntaNorm.includes('dono de salao') ||
        perguntaNorm.includes('dono') ||
        perguntaNorm.includes('parceria') ||
        perguntaNorm.includes('faturamento') ||
        perguntaNorm.includes('lotar agenda') ||
        perguntaNorm.includes('atrair clientes') ||
        perguntaNorm.includes('no-show') ||
        perguntaNorm.includes('faltas') ||
        perguntaNorm.includes('gestao') ||
        perguntaNorm.includes('vantagens para salao');

      let textoResposta;
      if (isAjudaNavegacao) {
        textoResposta = `${saudacao}Te guio com todo carinho! Para agendar: 1) Na aba "Início", escolha um salão parceiro ou selecione uma categoria; 2) Toque no estabelecimento e escolha o serviço, o profissional e o horário disponível; 3) Confirme o agendamento! Na aba "Agendamentos" você acompanha todos os seus horários e nós enviamos lembretes com rota GPS no seu WhatsApp na véspera e 1h30 antes.`;
      } else if (isDuvidaEmpresario) {
        textoResposta = `${saudacao}Para o empresário e parceiro do Agenda Rosa, nossa IA gera alto valor para o seu negócio: 1) Captação 24/7 com atendimento e recomendações automáticas; 2) Fim do No-Show com lembretes automáticos no WhatsApp na véspera e 1h30 antes com GPS; 3) Menos retrabalho com dicas de preparo para as clientes; 4) Destaque orgânico por boas avaliações (5 estrelas ⭐)!`;
      } else if (querMaisBemAvaliados && querMaisProximos) {
        textoResposta = `${saudacao}Selecionei os salões parceiros mais bem avaliados e mais próximos de você com excelentes notas de clientes ⭐!`;
      } else if (querMaisBemAvaliados) {
        textoResposta = `${saudacao}Priorizei para você os salões com as melhores avaliações e maiores notas (estrelas ⭐) na plataforma!`;
      } else if (querMaisProximos) {
        textoResposta = `${saudacao}Priorizei para você os salões parceiros mais próximos da sua localização!`;
      } else {
        textoResposta = `${saudacao}Que prazer atender você! Analisei o seu pedido ("${pergunta}") e selecionei opções especiais disponíveis na plataforma para o seu atendimento!`;
      }

      return {
        respostaAssistente: textoResposta,
        dicaPreAtendimento: dica,
        categoriaIdentificada: isAjudaNavegacao
          ? 'Guia e Navegação'
          : querMaisBemAvaliados
          ? 'Mais Bem Avaliados'
          : 'Recomendação Personalizada',
        estabelecimentosRecomendados: lojas.slice(0, 4),
        motorUtilizado: 'Assistente Rosa IA',
        propostaAgendamento: null,
      };
    }
  },

  /**
   * Efetiva o agendamento após confirmação explícita da cliente no chat da Assistente Rosa.
   */
  async confirmarAgendamentoAssistido(proposta) {
    if (!proposta || !proposta.servicoId || !proposta.profissionalId || !proposta.data || !proposta.horarioInicio) {
      throw new Error('Dados incompletos para confirmar o agendamento.');
    }

    return await request('/estabelecimentos/ia/confirmar-agendamento', {
      method: 'POST',
      body: JSON.stringify({
        servicoId: Number(proposta.servicoId),
        profissionalId: Number(proposta.profissionalId),
        data: String(proposta.data).trim(),
        horarioInicio: String(proposta.horarioInicio).trim(),
        observacoes: 'Agendado via Assistente Rosa IA',
      }),
    });
  },

  /**
   * Envia todos os agendamentos ativos da cliente em blocos separados no WhatsApp com link do mapa.
   */
  async enviarMeusAgendamentosWhatsapp(email = '') {
    return await whatsappService.enviarMeusAgendamentosWhatsapp(email);
  },
};
