import React from 'react';
import { Alert } from 'react-native';
import { render, screen, fireEvent, waitFor } from '@testing-library/react-native';
import MeusAgendamentos from '../src/pages/meus-agendamentos/MeusAgendamentos';
import { agendamentoService } from '../src/services/agendamento-service';
import { pagamentoService } from '../src/services/pagamento-service';

jest.mock('@expo/vector-icons', () => ({
  Feather: 'Feather',
  MaterialCommunityIcons: 'MaterialCommunityIcons',
}));

jest.mock('../src/services/agendamento-service', () => ({
  agendamentoService: {
    listarMeusAgendamentos: jest.fn(),
    obterAgendamentosLocais: jest.fn(() => []),
  },
}));

const AGENDAMENTOS_MOCK = [
  {
    id: 1,
    estabelecimentoId: 1,
    estabelecimentoNome: 'Boutique de Unhas Sensual',
    nomeServico: 'Microblading Fio a Fio',
    nomeProfissional: 'Ana Paula',
    data: '2026-04-12',
    horarioInicio: '14:00',
    duracaoMinutos: 120,
    status: 'Concluído',
    total: 450.0,
  },
  {
    id: 2,
    estabelecimentoId: 2,
    estabelecimentoNome: 'Studio Bela Vista Estética',
    nomeServico: 'Corte Moderno e Escova',
    nomeProfissional: 'Carla Mendes',
    data: '2026-04-18',
    horarioInicio: '10:30',
    duracaoMinutos: 60,
    status: 'Confirmado',
    total: 150.0,
  },
  {
    id: 3,
    estabelecimentoId: 3,
    estabelecimentoNome: 'Espaço Glow Sobrancelhas & Unhas',
    nomeServico: 'Design com Henna',
    nomeProfissional: 'Beatriz Lima',
    data: '2026-04-22',
    horarioInicio: '16:00',
    duracaoMinutos: 90,
    status: 'Aguardando Pagamento',
    total: 120.0,
  },
];

jest.mock('../src/services/pagamento-service', () => ({
  pagamentoService: {
    gerarPix: jest.fn(),
    cancelarAgendamento: jest.fn(),
  },
}));

describe('Tela Meus Agendamentos — Histórico e Cancelamento/Reembolso (SCRUM-33 e SCRUM-34)', () => {
  jest.setTimeout(20000);

  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(Alert, 'alert').mockImplementation(() => {});
    agendamentoService.listarMeusAgendamentos.mockResolvedValue(
      AGENDAMENTOS_MOCK
    );
    pagamentoService.gerarPix.mockResolvedValue({
      pagamentoId: 10,
      agendamentoId: 3,
      valorTotal: 120.0,
      status: 'pendente',
      qrCode: '00020126580014br.gov.bcb.pix.historico',
    });
  });

  it('exibe o histórico de agendamentos com resumo estatístico e detalhes dos serviços', async () => {
    await render(<MeusAgendamentos />);

    await waitFor(() => {
      expect(screen.getByText('Meus Agendamentos')).toBeTruthy();
    });

    expect(screen.getByText('Boutique de Unhas Sensual')).toBeTruthy();
    expect(screen.getByText('Studio Bela Vista Estética')).toBeTruthy();
    expect(screen.getByText('Espaço Glow Sobrancelhas & Unhas')).toBeTruthy();
    expect(screen.getByText('• Microblading Fio a Fio')).toBeTruthy();
    expect(screen.getByText('120 min')).toBeTruthy();
  });

  it('filtra o histórico de agendamentos por status ao clicar nas pílulas de filtro', async () => {
    await render(<MeusAgendamentos />);

    await waitFor(() => {
      expect(screen.getByText('Boutique de Unhas Sensual')).toBeTruthy();
    });

    // Filtra apenas por Concluídos
    await fireEvent.press(screen.getByLabelText('Filtrar por Concluídos'));
    expect(screen.getByText('Boutique de Unhas Sensual')).toBeTruthy();
    expect(screen.queryByText('Studio Bela Vista Estética')).toBeNull();

    // Filtra por Cancelados (nenhum inicialmente) -> mostra estado vazio
    await fireEvent.press(screen.getByLabelText('Filtrar por Cancelados'));
    expect(
      screen.getByText('Nenhum agendamento neste filtro')
    ).toBeTruthy();
  });

  it('permite abrir o Checkout Pix do Mercado Pago para agendamentos com status Aguardando Pagamento', async () => {
    await render(<MeusAgendamentos />);

    await waitFor(() => {
      expect(screen.getByText('Pagar com Pix')).toBeTruthy();
    });

    await fireEvent.press(screen.getByText('Pagar com Pix'));

    await waitFor(() => {
      expect(
        screen.getByText('Checkout Mercado Pago • Pix Instantâneo')
      ).toBeTruthy();
    });
  });

  it('permite clicar em Cancelar e Pedir Reembolso para agendamento confirmado, chamando a API e exibindo o estorno (SCRUM-34)', async () => {
    pagamentoService.cancelarAgendamento.mockResolvedValueOnce({
      agendamentoId: 2,
      status: 'Cancelado',
      reembolsado: true,
      valorReembolsado: 150.0,
      mensagem:
        'Agendamento cancelado com sucesso e valor de R$ 150,00 estornado via Mercado Pago.',
    });

    await render(<MeusAgendamentos />);

    await waitFor(() => {
      expect(screen.getByText('Cancelar e Pedir Reembolso')).toBeTruthy();
    });

    // Abre o modal de confirmação de cancelamento e reembolso
    await fireEvent.press(screen.getByText('Cancelar e Pedir Reembolso'));
    expect(screen.getByText('Cancelar e Pedir Reembolso?')).toBeTruthy();
    expect(screen.getByText('Valor a reembolsar: R$ 150,00')).toBeTruthy();

    // Confirma o cancelamento e estorno na API
    await fireEvent.press(
      screen.getByText('Confirmar Cancelamento e Reembolso')
    );

    await waitFor(() => {
      expect(pagamentoService.cancelarAgendamento).toHaveBeenCalledWith(2);
    });

    expect(Alert.alert).toHaveBeenCalledWith(
      'Cancelado e Reembolso Solicitado!',
      expect.stringContaining('estornado via Mercado Pago')
    );
    expect(screen.getByText('Cancelado • Reembolsado')).toBeTruthy();
  });

  it('permite cancelar um agendamento Aguardando Pagamento sem estorno (SCRUM-34)', async () => {
    pagamentoService.cancelarAgendamento.mockResolvedValueOnce({
      agendamentoId: 3,
      status: 'Cancelado',
      reembolsado: false,
      valorReembolsado: null,
      mensagem: 'Agendamento cancelado com sucesso.',
    });

    await render(<MeusAgendamentos />);

    await waitFor(() => {
      expect(screen.getByText('Cancelar Agendamento')).toBeTruthy();
    });

    await fireEvent.press(screen.getByText('Cancelar Agendamento'));
    expect(screen.getByText('Cancelar Agendamento?')).toBeTruthy();

    await fireEvent.press(screen.getByText('Confirmar Cancelamento'));

    await waitFor(() => {
      expect(pagamentoService.cancelarAgendamento).toHaveBeenCalledWith(3);
    });

    expect(Alert.alert).toHaveBeenCalledWith(
      'Agendamento Cancelado',
      'Agendamento cancelado com sucesso.'
    );
  });

  it('exibe estado vazio limpo para uma conta nova sem agendamentos cadastrados', async () => {
    agendamentoService.listarMeusAgendamentos.mockResolvedValueOnce([]);

    await render(<MeusAgendamentos />);

    await waitFor(() => {
      expect(
        screen.getByText('Você ainda não possui agendamentos')
      ).toBeTruthy();
    });

    expect(screen.queryByText('Boutique de Unhas Sensual')).toBeNull();
    expect(screen.queryByText('Studio Bela Vista Estética')).toBeNull();
  });
});
