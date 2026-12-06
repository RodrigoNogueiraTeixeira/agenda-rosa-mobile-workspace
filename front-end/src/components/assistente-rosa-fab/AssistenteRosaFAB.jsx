import React, { useState, useEffect, useRef } from 'react';
import {
  SafeAreaView,
  View,
  Text,
  TouchableOpacity,
  Modal,
  ScrollView,
  TextInput,
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Linking,
  useWindowDimensions,
} from 'react-native';
import { Feather, MaterialCommunityIcons } from '@expo/vector-icons';
import { theme } from '../../styles/theme';
import { styles } from './styles';
import {
  iaService,
  prepararHistoricoRecente,
  isConfirmacaoAgendamento,
  isCancelamentoProposta,
  extrairPrimeiroNome,
} from '../../services/ia-service';
import { agendamentoService } from '../../services/agendamento-service';

// Perguntas frequentes de envio em 1 toque (conforme protótipo)
const PERGUNTAS_FREQUENTES = [
  {
    id: 'remarcar',
    icone: 'calendar',
    rotulo: 'Como remarcar agendamento?',
    pergunta: 'Como remarcar agendamento?',
  },
  {
    id: 'pagamento',
    icone: 'credit-card',
    rotulo: 'Quais formas de pagamento?',
    pergunta: 'Quais formas de pagamento?',
  },
  {
    id: 'avaliados',
    icone: 'star',
    rotulo: 'Salões mais bem avaliados',
    pergunta: 'Quais são os salões mais bem avaliados?',
  },
  {
    id: 'meus-horarios',
    icone: 'clock',
    rotulo: 'Meus agendamentos',
    pergunta: 'Quais são os meus próximos agendamentos?',
  },
];

// Atalhos rápidos exibidos acima do campo de digitação
const ATALHOS_RAPIDOS = [
  {
    id: 'atalho-agendamentos',
    icone: 'calendar',
    rotulo: 'Meus agendamentos',
    pergunta: 'Quero saber meus agendamentos',
  },
  {
    id: 'atalho-agendar-ia',
    icone: 'zap',
    rotulo: 'Agendar pela IA',
    pergunta: 'Quero marcar um agendamento hoje',
  },
  {
    id: 'atalho-localizacao',
    icone: 'map-pin',
    rotulo: 'Salões próximos',
    pergunta: 'Quais salões parceiros estão mais próximos de mim?',
  },
];

function formatarHoraAtual(date = new Date()) {
  const h = String(date.getHours()).padStart(2, '0');
  const m = String(date.getMinutes()).padStart(2, '0');
  return `${h}:${m}`;
}

function formatarMoeda(valor) {
  const num = Number(valor);
  if (Number.isNaN(num)) return 'R$ 0,00';
  return `R$ ${num.toFixed(2).replace('.', ',')}`;
}

function formatarDataCurta(dataIso) {
  if (!dataIso) return '';
  const texto = String(dataIso).trim();
  if (/^\d{4}-\d{2}-\d{2}$/.test(texto)) {
    const [ano, mes, dia] = texto.split('-');
    return `${dia}/${mes}/${ano}`;
  }
  return texto;
}

function perguntaRelacionadaAReserva(texto = '') {
  const norm = String(texto || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
  return (
    norm.includes('pagar') ||
    norm.includes('pagamento') ||
    norm.includes('pix') ||
    norm.includes('meu agendamento') ||
    norm.includes('meus agendamentos') ||
    norm.includes('proximos agendamentos') ||
    norm.includes('minha reserva') ||
    norm.includes('remarcar')
  );
}

function perguntaPedeProximidade(texto = '') {
  const norm = String(texto || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
  return (
    norm.includes('perto') ||
    norm.includes('proxim') ||
    norm.includes('distancia') ||
    norm.includes('regiao')
  );
}

function obterCoordenadasCliente() {
  return new Promise((resolve) => {
    if (
      typeof navigator === 'undefined' ||
      !navigator.geolocation ||
      typeof navigator.geolocation.getCurrentPosition !== 'function'
    ) {
      resolve({ latitude: null, longitude: null });
      return;
    }

    navigator.geolocation.getCurrentPosition(
      (pos) => {
        resolve({
          latitude: pos?.coords?.latitude ?? null,
          longitude: pos?.coords?.longitude ?? null,
        });
      },
      () => resolve({ latitude: null, longitude: null }),
      { enableHighAccuracy: false, timeout: 2500, maximumAge: 60000 }
    );
  });
}

function criarMensagemBoasVindas(nomeCompleto, horario) {
  const primeiroNome = extrairPrimeiroNome(nomeCompleto);
  return {
    id: 1,
    remetente: 'rosa',
    horario,
    texto: primeiroNome
      ? `Olá, ${primeiroNome}! Posso consultar seus horários, tirar dúvidas sobre serviços estéticos e agilizar pagamentos. Em que posso te ajudar agora?`
      : 'Olá! Posso consultar horários, tirar dúvidas sobre serviços estéticos e recomendar salões parceiros. Em que posso te ajudar agora?',
    dica: null,
    lojas: [],
    agendamentoRelacionado: null,
  };
}

export default function AssistenteRosaFAB({
  currentUser,
  onSelecionarLoja,
  onIrParaAgendamentos,
}) {
  const { width: windowWidth, height: windowHeight } = useWindowDimensions();
  const isTabletOrDesktop = windowWidth >= 768;

  const [chatAberto, setChatAberto] = useState(false);
  const [mensagemInput, setMensagemInput] = useState('');
  const [carregando, setCarregando] = useState(false);
  const [propostaPendente, setPropostaPendente] = useState(null);
  const [confirmandoProposta, setConfirmandoProposta] = useState(false);
  const [aguardandoEnvioWhatsapp, setAguardandoEnvioWhatsapp] = useState(false);
  const [enviandoWhatsapp, setEnviandoWhatsapp] = useState(false);
  const [horaInicioSessao, setHoraInicioSessao] = useState(() =>
    formatarHoraAtual()
  );

  const [mensagens, setMensagens] = useState(() => [
    criarMensagemBoasVindas(currentUser?.nome, formatarHoraAtual()),
  ]);

  const scrollViewRef = useRef(null);

  // Atualiza a saudação inicial quando o usuário faz login/logout
  useEffect(() => {
    const agora = formatarHoraAtual();
    setHoraInicioSessao(agora);
    setPropostaPendente(null);
    setAguardandoEnvioWhatsapp(false);
    setMensagens([criarMensagemBoasVindas(currentUser?.nome, agora)]);
  }, [currentUser?.email, currentUser?.nome]);

  function handleReiniciarConversa() {
    const agora = formatarHoraAtual();
    setHoraInicioSessao(agora);
    setPropostaPendente(null);
    setAguardandoEnvioWhatsapp(false);
    setMensagemInput('');
    setMensagens([criarMensagemBoasVindas(currentUser?.nome, agora)]);
  }

  async function buscarAgendamentoAtivoDoCliente() {
    if (!currentUser) return null;

    const locais = agendamentoService?.obterAgendamentosLocais
      ? agendamentoService.obterAgendamentosLocais()
      : [];

    let remotos = [];
    if (agendamentoService?.listarMeusAgendamentos) {
      remotos = await agendamentoService
        .listarMeusAgendamentos()
        .catch(() => []);
    }

    const todos = [
      ...(Array.isArray(locais) ? locais : []),
      ...(Array.isArray(remotos) ? remotos : []),
    ];

    // Prioriza agendamento pendente de pagamento; se não houver, retorna o próximo confirmado
    const pendente = todos.find((item) => {
      const st = String(item?.status || '').toUpperCase();
      return st.includes('AGUARDANDO') || st.includes('PENDENTE');
    });
    if (pendente) return pendente;

    return (
      todos.find((item) => {
        const st = String(item?.status || '').toUpperCase();
        return !st.includes('CANCELAD') && !st.includes('CONCLUID');
      }) || null
    );
  }

  async function handleConfirmarProposta(proposta = propostaPendente) {
    if (!proposta || confirmandoProposta) return;

    setConfirmandoProposta(true);
    try {
      const agendamentoCriado =
        await iaService.confirmarAgendamentoAssistido(proposta);
      setPropostaPendente(null);

      const nomeProfissional =
        agendamentoCriado?.nomeProfissional || proposta.profissionalNome;
      const statusTexto = agendamentoCriado?.status || 'Aguardando Pagamento';
      setMensagens((prev) => [
        ...prev,
        {
          id: Date.now() + 2,
          remetente: 'rosa',
          horario: formatarHoraAtual(),
          texto:
            `Agendamento confirmado com sucesso!\n` +
            `• Estabelecimento: ${proposta.estabelecimentoNome}\n` +
            `• Serviço: ${proposta.servicoNome}\n` +
            `• Profissional: ${nomeProfissional}\n` +
            `• Data e horário: ${formatarDataCurta(proposta.data)} às ${proposta.horarioInicio}\n` +
            `• Status: ${statusTexto}`,
          agendamentoRelacionado: {
            id: agendamentoCriado?.id || proposta.servicoId,
            estabelecimentoNome: proposta.estabelecimentoNome,
            nomeServico: proposta.servicoNome,
            nomeProfissional,
            data: proposta.data,
            horarioInicio: proposta.horarioInicio,
            status: statusTexto,
            total: proposta.precoServico,
          },
        },
      ]);
    } catch (error) {
      setMensagens((prev) => [
        ...prev,
        {
          id: Date.now() + 2,
          remetente: 'rosa',
          horario: formatarHoraAtual(),
          texto:
            error?.message ||
            'Não consegui finalizar o agendamento agora. Verifique se você está autenticada e tente novamente.',
        },
      ]);
    } finally {
      setConfirmandoProposta(false);
    }
  }

  function handleCancelarProposta() {
    setPropostaPendente(null);
    setMensagens((prev) => [
      ...prev,
      {
        id: Date.now() + 2,
        remetente: 'rosa',
        horario: formatarHoraAtual(),
        texto:
          'Tudo bem! Não confirmei esse horário. Se quiser consultar outro dia, horário ou salão, é só me falar.',
      },
    ]);
  }

  async function handleEnviarAgendamentosWhatsapp() {
    if (enviandoWhatsapp) return;

    setEnviandoWhatsapp(true);
    try {
      const enviados = await iaService.enviarMeusAgendamentosWhatsapp(
        currentUser?.email || ''
      );
      const listaEnviados = Array.isArray(enviados) ? enviados : [];
      const total = listaEnviados.length;
      const linkFallback = listaEnviados.find(
        (b) => b?.whatsappUrl && b?.statusEnvio !== 'ENVIADO_CLOUD_API'
      )?.whatsappUrl;
      setAguardandoEnvioWhatsapp(false);

      if (linkFallback) {
        Linking.openURL(linkFallback).catch(() => {});
      }

      setMensagens((prev) => [
        ...prev,
        {
          id: Date.now() + 3,
          remetente: 'rosa',
          horario: formatarHoraAtual(),
          texto:
            total > 0
              ? `Pronto! Enviei ${total} bloco(s) separado(s) com seus agendamentos e o link do mapa para o seu WhatsApp.`
              : 'Não encontrei agendamentos ativos na sua conta para enviar no momento.',
        },
      ]);
    } catch (error) {
      setMensagens((prev) => [
        ...prev,
        {
          id: Date.now() + 3,
          remetente: 'rosa',
          horario: formatarHoraAtual(),
          texto:
            error?.message ||
            'Não consegui enviar seus agendamentos para o WhatsApp agora. Tente novamente em instantes.',
        },
      ]);
    } finally {
      setEnviandoWhatsapp(false);
    }
  }

  function handleRecusarEnvioWhatsapp() {
    setAguardandoEnvioWhatsapp(false);
    setMensagens((prev) => [
      ...prev,
      {
        id: Date.now() + 3,
        remetente: 'rosa',
        horario: formatarHoraAtual(),
        texto:
          'Sem problemas! Quando quiser receber seus agendamentos no WhatsApp, é só pedir.',
      },
    ]);
  }

  async function enviarPergunta(textoBruto) {
    const textoLimpo = String(textoBruto || '').trim();
    if (!textoLimpo || carregando || confirmandoProposta || enviandoWhatsapp) {
      return;
    }

    const historicoRecente = prepararHistoricoRecente(
      mensagens.filter((msg) => msg.id !== 1)
    );

    const novaMsgCliente = {
      id: Date.now(),
      remetente: 'cliente',
      horario: formatarHoraAtual(),
      texto: textoLimpo,
    };

    setMensagens((prev) => [...prev, novaMsgCliente]);
    setMensagemInput('');

    // Confirmação ou recusa por texto de proposta de agendamento pendente
    if (propostaPendente && isConfirmacaoAgendamento(textoLimpo)) {
      await handleConfirmarProposta(propostaPendente);
      return;
    }

    if (propostaPendente && isCancelamentoProposta(textoLimpo)) {
      handleCancelarProposta();
      return;
    }

    // Confirmação ou recusa por texto de envio para WhatsApp
    if (aguardandoEnvioWhatsapp && isConfirmacaoAgendamento(textoLimpo)) {
      await handleEnviarAgendamentosWhatsapp();
      return;
    }

    if (aguardandoEnvioWhatsapp && isCancelamentoProposta(textoLimpo)) {
      handleRecusarEnvioWhatsapp();
      return;
    }

    setCarregando(true);

    try {
      const deveBuscarReserva = perguntaRelacionadaAReserva(textoLimpo);
      const coords = perguntaPedeProximidade(textoLimpo)
        ? await obterCoordenadasCliente()
        : { latitude: null, longitude: null };

      const [resposta, reservaEncontrada] = await Promise.all([
        iaService.consultarAssistente({
          pergunta: textoLimpo,
          nomeCliente: currentUser?.nome || null,
          latitude: coords.latitude,
          longitude: coords.longitude,
          historico: historicoRecente,
        }),
        deveBuscarReserva
          ? buscarAgendamentoAtivoDoCliente()
          : Promise.resolve(null),
      ]);

      const proposta = resposta.propostaAgendamento || null;
      const ofereceWhatsapp = Boolean(
        resposta.ofereceEnvioWhatsappAgendamentos
      );
      setPropostaPendente(proposta);
      setAguardandoEnvioWhatsapp(ofereceWhatsapp);

      const novaMsgRosa = {
        id: Date.now() + 1,
        remetente: 'rosa',
        horario: formatarHoraAtual(),
        texto: resposta.respostaAssistente,
        dica: resposta.dicaPreAtendimento,
        lojas: resposta.estabelecimentosRecomendados || [],
        proposta,
        ofereceWhatsapp,
        agendamentoRelacionado: reservaEncontrada,
      };

      setMensagens((prev) => [...prev, novaMsgRosa]);
    } catch {
      setMensagens((prev) => [
        ...prev,
        {
          id: Date.now() + 1,
          remetente: 'rosa',
          horario: formatarHoraAtual(),
          texto:
            'Desculpe, tive uma instabilidade momentânea. Pode tentar enviar sua dúvida novamente?',
        },
      ]);
    } finally {
      setCarregando(false);
    }
  }

  function handleEnviarMensagemInput() {
    enviarPergunta(mensagemInput);
  }

  function handleAbrirMeusAgendamentos() {
    if (!isTabletOrDesktop) {
      setChatAberto(false);
    }
    if (onIrParaAgendamentos) {
      onIrParaAgendamentos();
    }
  }

  // Renderiza o conteúdo interno do chat (compartilhado entre tela cheia mobile e widget tablet/web)
  function renderConteudoChat() {
    return (
      <>
        {/* CABEÇALHO DO CHAT */}
        <View
          style={[
            styles.headerCard,
            !isTabletOrDesktop && styles.headerCardMobile,
          ]}
        >
          <View style={styles.headerLeft}>
            <View style={styles.botAvatarLarge}>
              <MaterialCommunityIcons
                name="robot-happy-outline"
                size={23}
                color={theme.colors.white}
              />
              <View style={styles.botAvatarOnlineBadge} />
            </View>

            <View style={{ flex: 1 }}>
              <View style={styles.headerTitleRow}>
                <Text style={styles.headerTitle}>Rosa IA</Text>
                <View style={styles.assistantTag}>
                  <Text style={styles.assistantTagText}>Assistente</Text>
                </View>
              </View>

              <View style={styles.headerStatusRow}>
                <View style={styles.headerOnlineDot} />
                <Text style={styles.headerSubtitle}>
                  Online · Pronta para ajudar
                </Text>
              </View>
            </View>
          </View>

          {/* Ações do cabeçalho: Mobile tem botão voltar (<); Tablet/Web tem reiniciar + fechar (x) */}
          <View style={styles.headerActions}>
            {isTabletOrDesktop ? (
              <>
                <TouchableOpacity
                  style={styles.headerIconBtn}
                  onPress={handleReiniciarConversa}
                  accessibilityLabel="Reiniciar conversa com Rosa IA"
                  hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
                >
                  <Feather name="rotate-ccw" size={15} color="#4B5563" />
                </TouchableOpacity>
                <TouchableOpacity
                  style={styles.headerIconBtn}
                  onPress={() => setChatAberto(false)}
                  accessibilityLabel="Fechar chat Rosa IA"
                  hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
                >
                  <Feather name="x" size={18} color="#374151" />
                </TouchableOpacity>
              </>
            ) : (
              <TouchableOpacity
                style={styles.headerBackBtn}
                onPress={() => setChatAberto(false)}
                accessibilityLabel="Fechar chat Rosa IA"
                hitSlop={{ top: 8, bottom: 8, left: 8, right: 8 }}
              >
                <Feather name="chevron-left" size={20} color="#334155" />
              </TouchableOpacity>
            )}
          </View>
        </View>

        {/* FAIXA DE PERGUNTAS FREQUENTES */}
        <View style={styles.faqSection}>
          {!isTabletOrDesktop && (
            <View style={styles.faqHeaderRow}>
              <Text style={styles.faqHeaderLabel}>PERGUNTAS FREQUENTES</Text>
              <View style={styles.faqTapHintRow}>
                <MaterialCommunityIcons
                  name="gesture-tap"
                  size={13}
                  color={theme.colors.primary}
                />
                <Text style={styles.faqTapHintText}>Toque para enviar</Text>
              </View>
            </View>
          )}

          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={styles.faqScrollContent}
          >
            {PERGUNTAS_FREQUENTES.map((faq) => (
              <TouchableOpacity
                key={faq.id}
                style={styles.faqChip}
                onPress={() => enviarPergunta(faq.pergunta)}
                disabled={carregando}
                activeOpacity={0.75}
              >
                <Feather
                  name={faq.icone}
                  size={13}
                  color={theme.colors.primary}
                />
                <Text style={styles.faqChipText}>{faq.rotulo}</Text>
              </TouchableOpacity>
            ))}
          </ScrollView>
        </View>

        {/* ÁREA DE MENSAGENS */}
        <ScrollView
          ref={scrollViewRef}
          style={styles.messagesScroll}
          contentContainerStyle={styles.messagesContent}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
          onContentSizeChange={() =>
            scrollViewRef.current?.scrollToEnd?.({ animated: true })
          }
        >
          {/* Separador de Data/Hora da Sessão */}
          <View style={styles.datePillWrapper}>
            <View style={styles.datePill}>
              <Text style={styles.datePillText}>
                Hoje · {horaInicioSessao}
              </Text>
            </View>
          </View>

          {mensagens.map((msg) => {
            if (msg.remetente === 'cliente') {
              return (
                <View key={msg.id} style={styles.clienteWrapper}>
                  <View style={styles.bubbleCliente}>
                    <Text style={styles.bubbleClienteText}>{msg.texto}</Text>
                  </View>
                  <View style={styles.clienteMetaRow}>
                    <Text style={styles.msgTimeRight}>
                      {msg.horario || horaInicioSessao}
                    </Text>
                    <MaterialCommunityIcons
                      name="check-all"
                      size={13}
                      color={theme.colors.primary}
                    />
                  </View>
                </View>
              );
            }

            // Mensagem da Assistente Rosa IA
            const reserva = msg.agendamentoRelacionado;
            const statusReservaUpper = String(
              reserva?.status || ''
            ).toUpperCase();
            const isReservaPendente =
              statusReservaUpper.includes('AGUARDANDO') ||
              statusReservaUpper.includes('PENDENTE');

            return (
              <View key={msg.id} style={styles.rosaRow}>
                <View
                  style={[
                    styles.rosaMiniAvatar,
                    isTabletOrDesktop && styles.rosaMiniAvatarDesktop,
                  ]}
                >
                  <MaterialCommunityIcons
                    name="robot-happy-outline"
                    size={15}
                    color={
                      isTabletOrDesktop
                        ? theme.colors.white
                        : theme.colors.primary
                    }
                  />
                </View>

                <View style={styles.rosaColumn}>
                  <View style={styles.bubbleRosa}>
                    <Text style={styles.bubbleRosaText}>{msg.texto}</Text>

                    {/* Dica Pré-Atendimento */}
                    {msg.dica ? (
                      <View style={styles.tipBox}>
                        <Text style={styles.tipTitle}>Dica da Rosa</Text>
                        <Text style={styles.tipText}>{msg.dica}</Text>
                      </View>
                    ) : null}
                  </View>

                  {/* Card Rico de Agendamento Localizado do Cliente (igual ao protótipo) */}
                  {reserva ? (
                    <View style={styles.bookingCard}>
                      <View style={styles.bookingTopRow}>
                        <View style={styles.bookingBadgeRow}>
                          <View
                            style={[
                              styles.bookingStatusBadge,
                              !isReservaPendente &&
                                styles.bookingStatusBadgeConfirmed,
                            ]}
                          >
                            <Text
                              style={[
                                styles.bookingStatusText,
                                !isReservaPendente &&
                                  styles.bookingStatusTextConfirmed,
                              ]}
                            >
                              {isReservaPendente ? 'Pendente' : 'Confirmado'}
                            </Text>
                          </View>
                          {reserva.id ? (
                            <Text style={styles.bookingCodeText}>
                              #AR-{reserva.id}
                            </Text>
                          ) : null}
                        </View>

                        {reserva.total != null ? (
                          <Text style={styles.bookingPriceText}>
                            {formatarMoeda(reserva.total)}
                          </Text>
                        ) : null}
                      </View>

                      <Text style={styles.bookingServiceTitle}>
                        {reserva.nomeServico || 'Atendimento agendado'}
                      </Text>

                      <View style={styles.bookingStoreRow}>
                        <MaterialCommunityIcons
                          name="storefront-outline"
                          size={14}
                          color="#6B7280"
                        />
                        <Text
                          numberOfLines={1}
                          style={styles.bookingStoreName}
                        >
                          {reserva.estabelecimentoNome || 'Estabelecimento'}
                        </Text>
                      </View>

                      <View style={styles.bookingMetaBox}>
                        <View style={styles.bookingMetaItem}>
                          <Feather
                            name="calendar"
                            size={12}
                            color={theme.colors.primary}
                          />
                          <Text style={styles.bookingMetaText}>
                            {formatarDataCurta(reserva.data)} ·{' '}
                            {reserva.horarioInicio || '14:00'}
                          </Text>
                        </View>

                        {reserva.nomeProfissional ? (
                          <View style={styles.bookingMetaItem}>
                            <Feather
                              name="user"
                              size={12}
                              color={theme.colors.primary}
                            />
                            <Text style={styles.bookingMetaText}>
                              {reserva.nomeProfissional}
                            </Text>
                          </View>
                        ) : null}
                      </View>

                      {onIrParaAgendamentos ? (
                        <TouchableOpacity
                          style={styles.bookingPrimaryBtn}
                          onPress={handleAbrirMeusAgendamentos}
                          activeOpacity={0.85}
                        >
                          <Feather
                            name="external-link"
                            size={13}
                            color={theme.colors.white}
                          />
                          <Text style={styles.bookingPrimaryBtnText}>
                            {isReservaPendente
                              ? 'Ir para Pagamento'
                              : 'Ver em Meus Agendamentos'}
                          </Text>
                        </TouchableOpacity>
                      ) : null}
                    </View>
                  ) : null}

                  {/* Card de Confirmação de Agendamento Assistido */}
                  {msg.proposta &&
                  propostaPendente &&
                  propostaPendente.servicoId === msg.proposta.servicoId &&
                  propostaPendente.horarioInicio ===
                    msg.proposta.horarioInicio ? (
                    <View style={styles.proposalBox}>
                      <Text style={styles.proposalTitle}>
                        Confirmar Agendamento Assistido
                      </Text>
                      <Text style={styles.proposalText}>
                        {msg.proposta.estabelecimentoNome} ·{' '}
                        {msg.proposta.servicoNome}
                      </Text>
                      <Text style={styles.proposalSubtext}>
                        {msg.proposta.profissionalNome} ·{' '}
                        {formatarDataCurta(msg.proposta.data)} às{' '}
                        {msg.proposta.horarioInicio}
                      </Text>

                      <View style={styles.proposalActionsRow}>
                        <TouchableOpacity
                          style={styles.proposalConfirmBtn}
                          onPress={() => handleConfirmarProposta(msg.proposta)}
                          disabled={confirmandoProposta}
                        >
                          <Text style={styles.proposalConfirmBtnText}>
                            {confirmandoProposta
                              ? 'Confirmando...'
                              : 'Confirmar Agendamento'}
                          </Text>
                        </TouchableOpacity>

                        <TouchableOpacity
                          style={styles.proposalCancelBtn}
                          onPress={handleCancelarProposta}
                          disabled={confirmandoProposta}
                        >
                          <Text style={styles.proposalCancelBtnText}>
                            Cancelar
                          </Text>
                        </TouchableOpacity>
                      </View>
                    </View>
                  ) : null}

                  {/* Card de Envio dos Agendamentos para o WhatsApp */}
                  {msg.ofereceWhatsapp && aguardandoEnvioWhatsapp ? (
                    <View style={styles.whatsappBox}>
                      <Text style={styles.whatsappTitle}>
                        Enviar resumo dos agendamentos no WhatsApp?
                      </Text>
                      <View style={styles.proposalActionsRow}>
                        <TouchableOpacity
                          style={styles.whatsappConfirmBtn}
                          onPress={handleEnviarAgendamentosWhatsapp}
                          disabled={enviandoWhatsapp}
                        >
                          <Text style={styles.proposalConfirmBtnText}>
                            {enviandoWhatsapp
                              ? 'Enviando...'
                              : 'Enviar no WhatsApp'}
                          </Text>
                        </TouchableOpacity>
                        <TouchableOpacity
                          style={styles.proposalCancelBtn}
                          onPress={handleRecusarEnvioWhatsapp}
                          disabled={enviandoWhatsapp}
                        >
                          <Text style={styles.proposalCancelBtnText}>
                            Agora não
                          </Text>
                        </TouchableOpacity>
                      </View>
                    </View>
                  ) : null}

                  {/* Lojas Recomendadas pela Rosa IA */}
                  {Array.isArray(msg.lojas) && msg.lojas.length > 0 ? (
                    <View style={styles.storeCardList}>
                      {msg.lojas.map((loja) => (
                        <TouchableOpacity
                          key={loja.id}
                          style={styles.storeRecCard}
                          onPress={() => {
                            setChatAberto(false);
                            if (onSelecionarLoja) onSelecionarLoja(loja);
                          }}
                          activeOpacity={0.8}
                        >
                          <View style={styles.storeRecInfo}>
                            <Text
                              numberOfLines={1}
                              style={styles.storeRecName}
                            >
                              {loja.nome}
                            </Text>
                            <Text
                              numberOfLines={1}
                              style={styles.storeRecLocation}
                            >
                              {loja.bairro} · {loja.cidade}
                            </Text>
                          </View>
                          <View style={styles.storeRecActionPill}>
                            <Text style={styles.storeRecActionText}>
                              Agendar
                            </Text>
                          </View>
                        </TouchableOpacity>
                      ))}
                    </View>
                  ) : null}

                  <Text style={styles.msgTimeLeft}>
                    {msg.horario || horaInicioSessao}
                  </Text>
                </View>
              </View>
            );
          })}

          {carregando ? (
            <View style={styles.rosaRow}>
              <View
                style={[
                  styles.rosaMiniAvatar,
                  isTabletOrDesktop && styles.rosaMiniAvatarDesktop,
                ]}
              >
                <MaterialCommunityIcons
                  name="robot-happy-outline"
                  size={15}
                  color={
                    isTabletOrDesktop
                      ? theme.colors.white
                      : theme.colors.primary
                  }
                />
              </View>
              <View
                style={[
                  styles.bubbleRosa,
                  { flexDirection: 'row', alignItems: 'center', gap: 8 },
                ]}
              >
                <ActivityIndicator size="small" color={theme.colors.primary} />
                <Text style={styles.bubbleRosaText}>
                  Rosa IA está digitando...
                </Text>
              </View>
            </View>
          ) : null}
        </ScrollView>

        {/* RODAPÉ: ATALHOS + CAMPO DE MENSAGEM E BOTÃO ENVIAR */}
        <View
          style={[
            styles.footerContainer,
            isTabletOrDesktop && styles.footerContainerDesktop,
          ]}
        >
          <ScrollView
            horizontal
            showsHorizontalScrollIndicator={false}
            contentContainerStyle={styles.quickShortcutsScroll}
          >
            {ATALHOS_RAPIDOS.map((atalho) => (
              <TouchableOpacity
                key={atalho.id}
                style={styles.shortcutPill}
                onPress={() => enviarPergunta(atalho.pergunta)}
                disabled={carregando}
                activeOpacity={0.75}
              >
                <Feather
                  name={atalho.icone}
                  size={11}
                  color={theme.colors.primary}
                />
                <Text style={styles.shortcutPillText}>{atalho.rotulo}</Text>
              </TouchableOpacity>
            ))}
          </ScrollView>

          <View style={styles.inputBarRow}>
            <View style={styles.textInputWrapper}>
              <TextInput
                style={styles.chatInput}
                placeholder="Digite sua dúvida aqui..."
                placeholderTextColor="#9CA3AF"
                value={mensagemInput}
                onChangeText={setMensagemInput}
                onSubmitEditing={handleEnviarMensagemInput}
                returnKeyType="send"
              />
            </View>

            <TouchableOpacity
              style={[
                styles.sendButton,
                isTabletOrDesktop && styles.sendButtonDesktop,
                (!mensagemInput.trim() || carregando) &&
                  styles.sendButtonDisabled,
              ]}
              onPress={handleEnviarMensagemInput}
              disabled={!mensagemInput.trim() || carregando}
              accessibilityLabel="Enviar mensagem para Rosa IA"
              accessibilityRole="button"
              activeOpacity={0.85}
            >
              <Feather name="send" size={17} color={theme.colors.white} />
            </TouchableOpacity>
          </View>
        </View>
      </>
    );
  }

  const alturaWidgetTablet = Math.max(440, Math.min(580, windowHeight - 175));

  return (
    <>
      {/* MODO TABLET / WEB DESKTOP (>= 768px): Widget lateral flutuante */}
      {isTabletOrDesktop && chatAberto ? (
        <View
          style={[
            styles.desktopWidgetContainer,
            { height: alturaWidgetTablet },
          ]}
        >
          {renderConteudoChat()}
        </View>
      ) : null}

      {/* MODO CELULAR (< 768px): Tela cheia ocupando 100% */}
      {!isTabletOrDesktop ? (
        <Modal
          visible={chatAberto}
          animationType="slide"
          transparent={false}
          onRequestClose={() => setChatAberto(false)}
        >
          <SafeAreaView style={styles.mobileFullscreenRoot}>
            <KeyboardAvoidingView
              behavior={Platform.OS === 'ios' ? 'padding' : undefined}
              style={{ flex: 1 }}
            >
              {renderConteudoChat()}
            </KeyboardAvoidingView>
          </SafeAreaView>
        </Modal>
      ) : null}

      {/* ÍCONE FLUTUANTE DO AGENTE DE IA (FAB) */}
      <View
        style={[
          styles.fabWrapper,
          isTabletOrDesktop && styles.fabWrapperDesktop,
        ]}
      >
        {isTabletOrDesktop ? (
          <TouchableOpacity
            style={styles.availablePill}
            onPress={() => setChatAberto((prev) => !prev)}
            activeOpacity={0.85}
          >
            <View style={styles.availableDot} />
            <Text style={styles.availablePillText}>Rosa IA disponível</Text>
          </TouchableOpacity>
        ) : null}

        <TouchableOpacity
          style={styles.fabButton}
          onPress={() => setChatAberto((prev) => !prev)}
          activeOpacity={0.85}
          accessibilityLabel="Abrir chat com Rosa IA"
          accessibilityRole="button"
        >
          <MaterialCommunityIcons
            name="star-four-points"
            size={24}
            color={theme.colors.white}
          />
          <MaterialCommunityIcons
            name="star-four-points"
            size={11}
            color="#FCE7EE"
            style={styles.fabSparkleSmall}
          />
          <View style={styles.fabStatusDot} />
        </TouchableOpacity>
      </View>
    </>
  );
}
