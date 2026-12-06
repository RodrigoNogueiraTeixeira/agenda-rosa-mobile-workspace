import React from 'react';
import * as RN from 'react-native';
import { render, screen, fireEvent, waitFor } from '@testing-library/react-native';
import AssistenteRosaFAB from '../src/components/assistente-rosa-fab';
import { iaService } from '../src/services/ia-service';
import { agendamentoService } from '../src/services/agendamento-service';

jest.mock('@expo/vector-icons', () => ({
  Feather: 'Feather',
  MaterialCommunityIcons: 'MaterialCommunityIcons',
}));

jest.mock('../src/services/ia-service', () => {
  const realModule = jest.requireActual('../src/services/ia-service');
  return {
    ...realModule,
    iaService: {
      consultarAssistente: jest.fn(),
      confirmarAgendamentoAssistido: jest.fn(),
      enviarMeusAgendamentosWhatsapp: jest.fn(),
    },
  };
});

jest.mock('../src/services/agendamento-service', () => ({
  agendamentoService: {
    listarMeusAgendamentos: jest.fn(),
    obterAgendamentosLocais: jest.fn(() => []),
  },
}));

describe('Componente AssistenteRosaFAB — Chat Rosa IA (Mobile e Tablet/Web)', () => {
  jest.setTimeout(20000);

  beforeEach(() => {
    jest.clearAllMocks();
    jest
      .spyOn(RN.Dimensions, 'get')
      .mockReturnValue({ width: 390, height: 844, scale: 2, fontScale: 1 });
    agendamentoService.listarMeusAgendamentos.mockResolvedValue([]);
    iaService.consultarAssistente.mockResolvedValue({
      respostaAssistente:
        'Você pode pagar diretamente na tela de Meus Agendamentos via Pix ou presencialmente.',
      dicaPreAtendimento: 'Chegue com 10 minutos de antecedência.',
      estabelecimentosRecomendados: [],
      propostaAgendamento: null,
      ofereceEnvioWhatsappAgendamentos: false,
    });
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  it('abre em tela cheia no celular ao clicar no FAB e exibe cabeçalho, perguntas frequentes e saudação personalizada', async () => {
    await render(
      <AssistenteRosaFAB
        currentUser={{ nome: 'Daniel Oliveira', email: 'daniel@agendarosa.com' }}
      />
    );

    const fab = screen.getByLabelText('Abrir chat com Rosa IA');
    await fireEvent.press(fab);

    expect(screen.getByText('Rosa IA')).toBeTruthy();
    expect(screen.getByText('Assistente')).toBeTruthy();
    expect(screen.getByText('Online · Pronta para ajudar')).toBeTruthy();
    expect(screen.getByText('PERGUNTAS FREQUENTES')).toBeTruthy();
    expect(screen.getByText('Toque para enviar')).toBeTruthy();
    expect(
      screen.getByText(/Olá, Daniel! Posso consultar seus horários/i)
    ).toBeTruthy();
  });

  it('envia dúvida pelo campo de mensagem e exibe resposta da Rosa IA com dica pré-atendimento', async () => {
    await render(
      <AssistenteRosaFAB
        currentUser={{ nome: 'Daniel Oliveira', email: 'daniel@agendarosa.com' }}
      />
    );

    await fireEvent.press(screen.getByLabelText('Abrir chat com Rosa IA'));

    const input = screen.getByPlaceholderText('Digite sua dúvida aqui...');
    await fireEvent.changeText(input, 'Quero dicas sobre limpeza de pele');
    await fireEvent.press(screen.getByLabelText('Enviar mensagem para Rosa IA'));

    await waitFor(() => {
      expect(iaService.consultarAssistente).toHaveBeenCalledWith(
        expect.objectContaining({
          pergunta: 'Quero dicas sobre limpeza de pele',
          nomeCliente: 'Daniel Oliveira',
        })
      );
    });

    expect(
      screen.getByText(
        'Você pode pagar diretamente na tela de Meus Agendamentos via Pix ou presencialmente.'
      )
    ).toBeTruthy();
    expect(
      screen.getByText('Chegue com 10 minutos de antecedência.')
    ).toBeTruthy();
  });

  it('envia pergunta frequente em 1 toque e exibe card do agendamento pendente com atalho para pagamento', async () => {
    const onIrParaAgendamentos = jest.fn();
    agendamentoService.listarMeusAgendamentos.mockResolvedValueOnce([
      {
        id: 8921,
        estabelecimentoNome: 'Boutique de Unhas & Sobrancelhas',
        nomeServico: 'Microblading Fio a Fio',
        nomeProfissional: 'Dra. Camila',
        data: '2026-10-16',
        horarioInicio: '15:30',
        status: 'Aguardando Pagamento',
        total: 450.0,
      },
    ]);

    await render(
      <AssistenteRosaFAB
        currentUser={{ nome: 'Daniel Oliveira', email: 'daniel@agendarosa.com' }}
        onIrParaAgendamentos={onIrParaAgendamentos}
      />
    );

    await fireEvent.press(screen.getByLabelText('Abrir chat com Rosa IA'));
    await fireEvent.press(screen.getByText('Quais formas de pagamento?'));

    await waitFor(() => {
      expect(screen.getByText('Microblading Fio a Fio')).toBeTruthy();
    });

    expect(screen.getByText('Pendente')).toBeTruthy();
    expect(screen.getByText('#AR-8921')).toBeTruthy();
    expect(screen.getByText('R$ 450,00')).toBeTruthy();
    expect(screen.getByText('Ir para Pagamento')).toBeTruthy();

    await fireEvent.press(screen.getByText('Ir para Pagamento'));
    expect(onIrParaAgendamentos).toHaveBeenCalled();
  });

  it('exibe pílula Rosa IA disponível e abre widget lateral flutuante em telas de tablet/desktop (>= 768px)', async () => {
    jest
      .spyOn(RN.Dimensions, 'get')
      .mockReturnValue({ width: 1024, height: 768, scale: 1, fontScale: 1 });

    await render(
      <AssistenteRosaFAB
        currentUser={{ nome: 'Daniel Oliveira', email: 'daniel@agendarosa.com' }}
      />
    );

    expect(screen.getByText('Rosa IA disponível')).toBeTruthy();

    await fireEvent.press(screen.getByText('Rosa IA disponível'));

    expect(screen.getByText('Rosa IA')).toBeTruthy();
    expect(
      screen.getByLabelText('Reiniciar conversa com Rosa IA')
    ).toBeTruthy();
    expect(screen.getByLabelText('Fechar chat Rosa IA')).toBeTruthy();
  });
});
