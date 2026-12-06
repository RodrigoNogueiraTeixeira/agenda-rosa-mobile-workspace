import { StyleSheet, Platform } from 'react-native';
import { theme } from '../../styles/theme';

export const styles = StyleSheet.create({
  // =========================================================================
  // BOTÃO FLUTUANTE (FAB) — Mobile e Tablet/Web
  // =========================================================================
  fabWrapper: {
    position: 'absolute',
    bottom: Platform.OS === 'android' ? 74 : 78,
    right: 16,
    zIndex: 9990,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  fabWrapperDesktop: {
    right: 24,
    bottom: 78,
  },
  availablePill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: theme.colors.white,
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: 20,
    borderWidth: 1,
    borderColor: '#FCE7EE',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.08,
    shadowRadius: 6,
    elevation: 4,
  },
  availableDot: {
    width: 8,
    height: 8,
    borderRadius: 4,
    backgroundColor: '#10B981',
  },
  availablePillText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#374151',
  },
  fabButton: {
    width: 56,
    height: 56,
    borderRadius: 28,
    backgroundColor: '#C2185B',
    alignItems: 'center',
    justifyContent: 'center',
    shadowColor: '#C2185B',
    shadowOffset: { width: 0, height: 6 },
    shadowOpacity: 0.35,
    shadowRadius: 10,
    elevation: 8,
    position: 'relative',
  },
  fabSparkleSmall: {
    position: 'absolute',
    top: 12,
    right: 12,
  },
  fabStatusDot: {
    position: 'absolute',
    top: 2,
    right: 2,
    width: 12,
    height: 12,
    borderRadius: 6,
    backgroundColor: '#F8BBD0',
    borderWidth: 2,
    borderColor: theme.colors.white,
  },

  // =========================================================================
  // CONTAINERS DO CHAT: TELA CHEIA (MOBILE) E WIDGET LATERAL (TABLET/WEB)
  // =========================================================================
  mobileFullscreenRoot: {
    flex: 1,
    backgroundColor: '#F8F7FA',
  },
  desktopWidgetContainer: {
    position: 'absolute',
    right: 24,
    bottom: 146,
    width: 392,
    maxWidth: '92%',
    backgroundColor: '#F8F7FA',
    borderRadius: 22,
    borderWidth: 1,
    borderColor: '#F3E3EA',
    overflow: 'hidden',
    zIndex: 9995,
    shadowColor: '#1F2937',
    shadowOffset: { width: 0, height: 12 },
    shadowOpacity: 0.18,
    shadowRadius: 24,
    elevation: 14,
  },

  // =========================================================================
  // CABEÇALHO DO CHAT (Rosa IA + Assistente + Online)
  // =========================================================================
  headerCard: {
    backgroundColor: theme.colors.white,
    paddingHorizontal: 16,
    paddingVertical: 13,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    borderBottomWidth: 1,
    borderBottomColor: '#F1ECF0',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.04,
    shadowRadius: 6,
    elevation: 2,
  },
  headerCardMobile: {
    marginHorizontal: 12,
    marginTop: Platform.OS === 'ios' ? 8 : 10,
    borderRadius: 20,
    borderBottomWidth: 0,
  },
  headerLeft: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 11,
    flex: 1,
  },
  botAvatarLarge: {
    width: 44,
    height: 44,
    borderRadius: 22,
    backgroundColor: '#C2185B',
    alignItems: 'center',
    justifyContent: 'center',
    position: 'relative',
  },
  botAvatarOnlineBadge: {
    position: 'absolute',
    bottom: -1,
    right: -1,
    width: 14,
    height: 14,
    borderRadius: 7,
    backgroundColor: '#10B981',
    borderWidth: 2,
    borderColor: theme.colors.white,
  },
  headerTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 7,
  },
  headerTitle: {
    fontSize: 16,
    fontWeight: '800',
    color: '#111827',
  },
  assistantTag: {
    backgroundColor: '#FCE7EE',
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 10,
  },
  assistantTagText: {
    fontSize: 10.5,
    fontWeight: '700',
    color: theme.colors.primary,
  },
  headerStatusRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    marginTop: 2,
  },
  headerOnlineDot: {
    width: 7,
    height: 7,
    borderRadius: 3.5,
    backgroundColor: '#10B981',
  },
  headerSubtitle: {
    fontSize: 11.5,
    color: '#6B7280',
    fontWeight: '500',
  },
  headerActions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  headerBackBtn: {
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: '#F1F5F9',
    alignItems: 'center',
    justifyContent: 'center',
  },
  headerIconBtn: {
    width: 32,
    height: 32,
    borderRadius: 16,
    alignItems: 'center',
    justifyContent: 'center',
  },

  // =========================================================================
  // FAIXA DE PERGUNTAS FREQUENTES
  // =========================================================================
  faqSection: {
    paddingTop: 10,
    paddingBottom: 6,
  },
  faqHeaderRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
    marginBottom: 7,
  },
  faqHeaderLabel: {
    fontSize: 10.5,
    fontWeight: '700',
    letterSpacing: 0.6,
    color: '#6B7280',
  },
  faqTapHintRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  faqTapHintText: {
    fontSize: 11,
    fontWeight: '600',
    color: theme.colors.primary,
  },
  faqScrollContent: {
    paddingHorizontal: 14,
    gap: 8,
  },
  faqChip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: theme.colors.white,
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 18,
    borderWidth: 1,
    borderColor: '#ECEAF0',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 1 },
    shadowOpacity: 0.03,
    shadowRadius: 3,
    elevation: 1,
  },
  faqChipText: {
    fontSize: 12,
    fontWeight: '600',
    color: '#1F2937',
  },

  // =========================================================================
  // ÁREA DE MENSAGENS DO CHAT
  // =========================================================================
  messagesScroll: {
    flex: 1,
  },
  messagesContent: {
    paddingHorizontal: 14,
    paddingTop: 8,
    paddingBottom: 16,
  },
  datePillWrapper: {
    alignItems: 'center',
    marginVertical: 10,
  },
  datePill: {
    backgroundColor: '#E9EEF5',
    paddingHorizontal: 12,
    paddingVertical: 4,
    borderRadius: 12,
  },
  datePillText: {
    fontSize: 11,
    fontWeight: '600',
    color: '#64748B',
  },

  // Mensagem da Rosa IA (esquerda)
  rosaRow: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    gap: 8,
    marginBottom: 14,
    maxWidth: '94%',
  },
  rosaMiniAvatar: {
    width: 28,
    height: 28,
    borderRadius: 14,
    backgroundColor: '#FCE7EE',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 18,
  },
  rosaMiniAvatarDesktop: {
    backgroundColor: '#C2185B',
  },
  rosaColumn: {
    flex: 1,
    alignItems: 'flex-start',
  },
  bubbleRosa: {
    backgroundColor: theme.colors.white,
    borderRadius: 18,
    borderBottomLeftRadius: 6,
    paddingHorizontal: 14,
    paddingVertical: 12,
    borderWidth: 1,
    borderColor: '#F1ECF0',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.04,
    shadowRadius: 5,
    elevation: 1,
    maxWidth: '100%',
  },
  bubbleRosaText: {
    fontSize: 13.5,
    color: '#1F2937',
    lineHeight: 20,
  },
  msgTimeLeft: {
    fontSize: 10.5,
    color: '#9CA3AF',
    marginTop: 4,
    marginLeft: 2,
  },

  // Mensagem do Cliente (direita)
  clienteWrapper: {
    alignSelf: 'flex-end',
    alignItems: 'flex-end',
    marginBottom: 14,
    maxWidth: '84%',
  },
  bubbleCliente: {
    backgroundColor: '#C2185B',
    borderRadius: 18,
    borderBottomRightRadius: 4,
    paddingHorizontal: 15,
    paddingVertical: 11,
    shadowColor: '#C2185B',
    shadowOffset: { width: 0, height: 3 },
    shadowOpacity: 0.2,
    shadowRadius: 6,
    elevation: 2,
  },
  bubbleClienteText: {
    fontSize: 13.5,
    color: theme.colors.white,
    lineHeight: 20,
  },
  clienteMetaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 3,
    marginTop: 4,
    marginRight: 2,
  },
  msgTimeRight: {
    fontSize: 10.5,
    color: '#9CA3AF',
  },

  // =========================================================================
  // CARDS RICOS DENTRO DO CHAT (Agendamento, Recomendação, Dica, WhatsApp)
  // =========================================================================
  bookingCard: {
    marginTop: 8,
    backgroundColor: theme.colors.white,
    borderRadius: 16,
    padding: 12,
    borderWidth: 1,
    borderColor: '#F1E4EA',
    width: '100%',
    shadowColor: '#000',
    shadowOffset: { width: 0, height: 2 },
    shadowOpacity: 0.05,
    shadowRadius: 6,
    elevation: 2,
  },
  bookingTopRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: 6,
  },
  bookingBadgeRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  bookingStatusBadge: {
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: 8,
    backgroundColor: '#FEF3C7',
  },
  bookingStatusBadgeConfirmed: {
    backgroundColor: '#D1FAE5',
  },
  bookingStatusText: {
    fontSize: 10.5,
    fontWeight: '700',
    color: '#92400E',
  },
  bookingStatusTextConfirmed: {
    color: '#065F46',
  },
  bookingCodeText: {
    fontSize: 11,
    color: '#6B7280',
    fontWeight: '600',
  },
  bookingPriceText: {
    fontSize: 14.5,
    fontWeight: '800',
    color: '#C2185B',
  },
  bookingServiceTitle: {
    fontSize: 14,
    fontWeight: '700',
    color: '#111827',
  },
  bookingStoreRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    marginTop: 3,
  },
  bookingStoreName: {
    fontSize: 12,
    color: '#6B7280',
    flex: 1,
  },
  bookingMetaBox: {
    marginTop: 9,
    backgroundColor: '#F4F6FA',
    borderRadius: 10,
    paddingHorizontal: 10,
    paddingVertical: 7,
    flexDirection: 'row',
    alignItems: 'center',
    flexWrap: 'wrap',
    gap: 10,
  },
  bookingMetaItem: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  bookingMetaText: {
    fontSize: 11.5,
    color: '#374151',
    fontWeight: '500',
  },
  bookingPrimaryBtn: {
    marginTop: 10,
    backgroundColor: '#C2185B',
    borderRadius: 10,
    paddingVertical: 9,
    alignItems: 'center',
    justifyContent: 'center',
    flexDirection: 'row',
    gap: 6,
  },
  bookingPrimaryBtnText: {
    color: theme.colors.white,
    fontSize: 12.5,
    fontWeight: '700',
  },

  // Dica Pré-Atendimento
  tipBox: {
    marginTop: 8,
    padding: 10,
    backgroundColor: '#FDF2F7',
    borderRadius: 10,
    borderLeftWidth: 3,
    borderLeftColor: theme.colors.primary,
  },
  tipTitle: {
    fontSize: 11.5,
    fontWeight: '700',
    color: theme.colors.primaryDark,
    marginBottom: 2,
  },
  tipText: {
    fontSize: 12,
    color: '#4B5563',
    lineHeight: 17,
  },

  // Proposta de Agendamento Assistido
  proposalBox: {
    marginTop: 8,
    padding: 12,
    backgroundColor: theme.colors.white,
    borderRadius: 14,
    borderWidth: 1,
    borderColor: '#F8BBD0',
    width: '100%',
  },
  proposalTitle: {
    fontSize: 12.5,
    fontWeight: '700',
    color: theme.colors.primaryDark,
    marginBottom: 4,
  },
  proposalText: {
    fontSize: 12,
    color: '#1F2937',
  },
  proposalSubtext: {
    fontSize: 11.5,
    color: '#6B7280',
    marginTop: 2,
  },
  proposalActionsRow: {
    flexDirection: 'row',
    gap: 8,
    marginTop: 10,
  },
  proposalConfirmBtn: {
    flex: 1,
    backgroundColor: '#C2185B',
    paddingVertical: 8,
    borderRadius: 9,
    alignItems: 'center',
  },
  proposalConfirmBtnText: {
    color: theme.colors.white,
    fontSize: 12,
    fontWeight: '700',
  },
  proposalCancelBtn: {
    paddingVertical: 8,
    paddingHorizontal: 12,
    borderRadius: 9,
    borderWidth: 1,
    borderColor: '#E5E7EB',
    alignItems: 'center',
  },
  proposalCancelBtnText: {
    color: '#6B7280',
    fontSize: 12,
    fontWeight: '600',
  },

  // WhatsApp Box
  whatsappBox: {
    marginTop: 8,
    padding: 11,
    backgroundColor: '#ECFDF5',
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#A7F3D0',
    width: '100%',
  },
  whatsappTitle: {
    fontSize: 12,
    fontWeight: '700',
    color: '#065F46',
    marginBottom: 8,
  },
  whatsappConfirmBtn: {
    flex: 1,
    backgroundColor: '#10B981',
    paddingVertical: 8,
    borderRadius: 9,
    alignItems: 'center',
  },

  // Lojas Recomendadas
  storeCardList: {
    marginTop: 8,
    gap: 6,
    width: '100%',
  },
  storeRecCard: {
    backgroundColor: theme.colors.white,
    padding: 11,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: '#EFE6EA',
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  storeRecInfo: {
    flex: 1,
    paddingRight: 8,
  },
  storeRecName: {
    fontSize: 13,
    fontWeight: '700',
    color: '#111827',
  },
  storeRecLocation: {
    fontSize: 11.5,
    color: '#6B7280',
    marginTop: 2,
  },
  storeRecActionPill: {
    backgroundColor: '#FCE7EE',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 10,
  },
  storeRecActionText: {
    fontSize: 11,
    fontWeight: '700',
    color: '#C2185B',
  },

  // =========================================================================
  // RODAPÉ DO CHAT (ATALHOS RÁPIDOS + INPUT DE MENSAGEM E ENVIAR)
  // =========================================================================
  footerContainer: {
    backgroundColor: theme.colors.white,
    borderTopWidth: 1,
    borderTopColor: '#F1ECF0',
    paddingTop: 8,
    paddingBottom: Platform.OS === 'ios' ? 20 : 12,
    paddingHorizontal: 12,
  },
  footerContainerDesktop: {
    paddingBottom: 12,
  },
  quickShortcutsScroll: {
    gap: 7,
    paddingBottom: 8,
    paddingHorizontal: 2,
  },
  shortcutPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    backgroundColor: '#EEF2F8',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: 14,
  },
  shortcutPillText: {
    fontSize: 11,
    fontWeight: '600',
    color: '#334155',
  },
  inputBarRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  textInputWrapper: {
    flex: 1,
    backgroundColor: '#F8F9FB',
    borderWidth: 1,
    borderColor: '#E5E7EB',
    borderRadius: 24,
    paddingHorizontal: 16,
    minHeight: 44,
    justifyContent: 'center',
  },
  chatInput: {
    fontSize: 13.5,
    color: '#111827',
    paddingVertical: 9,
    maxHeight: 90,
  },
  sendButton: {
    width: 44,
    height: 44,
    borderRadius: 22,
    backgroundColor: '#C2185B',
    alignItems: 'center',
    justifyContent: 'center',
    shadowColor: '#C2185B',
    shadowOffset: { width: 0, height: 3 },
    shadowOpacity: 0.28,
    shadowRadius: 6,
    elevation: 3,
  },
  sendButtonDesktop: {
    width: 38,
    height: 38,
    borderRadius: 12,
  },
  sendButtonDisabled: {
    backgroundColor: '#E5C5D2',
    shadowOpacity: 0,
    elevation: 0,
  },
});
