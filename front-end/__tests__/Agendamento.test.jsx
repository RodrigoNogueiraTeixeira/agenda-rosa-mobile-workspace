import React from 'react';
import { Alert, Linking } from 'react-native';
import { render, screen, fireEvent, waitFor } from '@testing-library/react-native';
import Agendamento from '../src/pages/agendamento';
import { estabelecimentoService } from '../src/services/estabelecimento-service';
import { agendamentoService } from '../src/services/agendamento-service';

jest.mock('@expo/vector-icons', () => ({
  Feather: 'Feather',
  MaterialCommunityIcons: 'MaterialCommunityIcons',
}));

jest.mock('../src/services/estabelecimento-service', () => ({
  estabelecimentoService: {
    listarServicosPorEstabelecimento: jest.fn(),
    listarProfissionaisPorEstabelecimento: jest.fn(),
    consultarHorariosDisponiveis: jest.fn(),
  },
}));

jest.mock('../src/services/agendamento-service', () => ({
  agendamentoService: {
    criarMultiplosAgendamentos: jest.fn(),
  },
}));

const LOJA_EXEMPLO = {
  id: 1,
  nome: 'Boutique de Unhas Sensual',
  cidade: 'São Paulo',
  bairro: 'Moema',
  endereco: 'Rua Normandia, 50',
  cep: '04517-040',
  latitude: -23.6015,
  longitude: -46.6695,
  servicosDestaque: [
    { id: 10, nome: 'Microblading Fio a Fio', duracaoMinutos: 120, preco: 450.0 },
    { id: 11, nome: 'Corte Moderno e Escova', duracaoMinutos: 60, preco: 150.0 },
    { id: 12, nome: 'Hidratação Profunda Premium', duracaoMinutos: 45, preco: 120.0 },
  ],
};

const PROFISSIONAIS_API = [
  { id: 1, nome: 'Camila Rocha', especialidade: 'Especialista Sobrancelhas' },
  { id: 2, nome: 'Juliana Mendes', especialidade: 'Cabeleireira e Escova' },
];

describe('Tela de Agendamento (SCRUM-25)', () => {
  jest.setTimeout(20000);

  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(Alert, 'alert').mockImplementation(() => {});
    jest.spyOn(Linking, 'openURL').mockResolvedValue(true);

    estabelecimentoService.listarServicosPorEstabelecimento.mockResolvedValue(
      LOJA_EXEMPLO.servicosDestaque
    );
    estabelecimentoService.listarProfissionaisPorEstabelecimento.mockResolvedValue(
      PROFISSIONAIS_API
    );
    estabelecimentoService.consultarHorariosDisponiveis.mockResolvedValue({
      data: '2026-12-06',
      aberto: true,
      horarioAbertura: '09:00',
      horarioFechamento: '19:00',
      mensagem: '3 horários livres',
      horarios: [
        { horario: '09:00', disponivel: false, status: 'OCUPADO', motivo: 'Horário já reservado' },
        { horario: '10:30', disponivel: false, status: 'BLOQUEADO', motivo: 'Reunião' },
        { horario: '14:00', disponivel: true, status: 'DISPONIVEL', motivo: null },
        { horario: '16:30', disponivel: true, status: 'DISPONIVEL', motivo: null },
      ],
    });
  });

  it('exibe os serviços do estabelecimento desmarcados inicialmente, permite selecionar múltiplos serviços e envia a duração total na busca de horários', async () => {
    await render(<Agendamento loja={LOJA_EXEMPLO} />);

    await waitFor(() => {
      expect(screen.getByText('Microblading Fio a Fio')).toBeTruthy();
    });

    // Inicia sem nenhum serviço selecionado (Total: R$ 0,00)
    expect(screen.getByText('Total: R$ 0,00')).toBeTruthy();

    // Seleciona o primeiro serviço (R$ 450,00, 120 min)
    await fireEvent.press(screen.getByText('Microblading Fio a Fio'));
    expect(screen.getByText('Total: R$ 450,00')).toBeTruthy();

    // Seleciona também o segundo serviço (R$ 150,00, 60 min) -> Total R$ 600,00 e duração total 180 min
    await fireEvent.press(screen.getByText('Corte Moderno e Escova'));
    expect(screen.getByText('Total: R$ 600,00')).toBeTruthy();

    await waitFor(() => {
      expect(
        estabelecimentoService.consultarHorariosDisponiveis
      ).toHaveBeenCalledWith(
        1,
        expect.objectContaining({
          duracaoMinutos: 180,
        })
      );
    });
  });

  it('permite escolher serviço, profissional, horário e confirmar o agendamento enviando os dados escolhidos', async () => {
    agendamentoService.criarMultiplosAgendamentos.mockResolvedValueOnce([
      { protocolo: 'abc-123', status: 'PROCESSANDO' },
    ]);
    const onAgendamentoConcluido = jest.fn();

    await render(
      <Agendamento
        loja={LOJA_EXEMPLO}
        onAgendamentoConcluido={onAgendamentoConcluido}
      />
    );

    await waitFor(() => {
      expect(screen.getByText('Microblading Fio a Fio')).toBeTruthy();
    });

    // 1. Escolhe o serviço Microblading Fio a Fio
    await fireEvent.press(screen.getByText('Microblading Fio a Fio'));

    // 2. Abre o dropdown de Profissional e seleciona Camila Rocha
    await fireEvent.press(screen.getByText('Selecione um profissional'));
    await fireEvent.press(
      screen.getByText('Camila Rocha (Especialista Sobrancelhas)')
    );

    // 3. Abre o calendário e avança para o próximo mês (dia 15) para garantir horário futuro independente da hora em que o teste roda
    await fireEvent.press(screen.getByLabelText('Selecionar data do agendamento'));
    await fireEvent.press(screen.getByLabelText('Próximo mês'));
    await fireEvent.press(screen.getByText('15'));

    // 4. Escolhe o horário 14:00
    await fireEvent.press(screen.getByText('14:00'));

    // 5. Clica em Confirmar Agendamento
    await fireEvent.press(screen.getByText('Confirmar Agendamento'));

    await waitFor(() => {
      expect(agendamentoService.criarMultiplosAgendamentos).toHaveBeenCalledWith(
        expect.objectContaining({
          servicosIds: [10],
          profissionalId: 1,
          horarioInicio: '14:00',
        })
      );
    });

    expect(Alert.alert).toHaveBeenCalledWith(
      'Agendamento Confirmado!',
      expect.stringContaining('Microblading Fio a Fio'),
      expect.any(Array)
    );
  });

  it('abre o Google Maps com o endereço completo da loja ao tocar em Ver no Maps', async () => {
    await render(<Agendamento loja={LOJA_EXEMPLO} />);

    await waitFor(() => {
      expect(screen.getByText('Ver no Maps')).toBeTruthy();
    });

    await fireEvent.press(screen.getByText('Ver no Maps'));

    expect(Linking.openURL).toHaveBeenCalledWith(
      expect.stringContaining(encodeURIComponent('Rua Normandia, 50'))
    );
  });

  it('exige selecionar um profissional antes de exibir horários clicáveis e marca ocupados/bloqueados com rótulo visível', async () => {
    estabelecimentoService.consultarHorariosDisponiveis.mockResolvedValue({
      data: '2026-12-15',
      aberto: true,
      horarioAbertura: '09:00',
      horarioFechamento: '19:00',
      intervaloInicio: '12:00',
      intervaloFim: '13:00',
      mensagem: '2 horários livres',
      horarios: [
        { horario: '09:00', disponivel: false, status: 'OCUPADO', motivo: 'Horário já reservado' },
        { horario: '10:30', disponivel: false, status: 'BLOQUEADO', motivo: 'Reunião' },
        { horario: '14:00', disponivel: true, status: 'DISPONIVEL', motivo: null },
        { horario: '16:30', disponivel: true, status: 'DISPONIVEL', motivo: null },
        { horario: '18:30', disponivel: false, status: 'FORA_EXPEDIENTE', motivo: 'Ultrapassa fechamento' },
      ],
    });

    await render(<Agendamento loja={LOJA_EXEMPLO} />);

    await waitFor(() => {
      expect(screen.getByText('Microblading Fio a Fio')).toBeTruthy();
    });

    // Antes de selecionar um profissional, exibe aviso claro e não exibe horários clicáveis
    await waitFor(() => {
      expect(
        screen.getByText(
          'Selecione um profissional acima para ver os horários disponíveis e ocupados.'
        )
      ).toBeTruthy();
    });
    expect(screen.queryByLabelText('Selecionar horário 14:00')).toBeNull();
    expect(
      screen.getByText('Funcionamento: 09:00 às 19:00 • Intervalo: 12:00 às 13:00')
    ).toBeTruthy();

    // Seleciona um profissional e avança para data futura no calendário
    await fireEvent.press(screen.getByText('Selecione um profissional'));
    await fireEvent.press(
      screen.getByText('Camila Rocha (Especialista Sobrancelhas)')
    );
    await fireEvent.press(screen.getByLabelText('Selecionar data do agendamento'));
    await fireEvent.press(screen.getByLabelText('Próximo mês'));
    await fireEvent.press(screen.getByText('15'));

    await waitFor(() => {
      expect(screen.getByText('2 horários livres')).toBeTruthy();
    });

    const slotOcupado = screen.getByLabelText('Horário 09:00 indisponível');
    const slotBloqueado = screen.getByLabelText('Horário 10:30 indisponível');
    const slotFechamento = screen.getByLabelText('Horário 18:30 indisponível');
    const slotLivre = screen.getByLabelText('Selecionar horário 14:00');

    expect(slotOcupado.props.accessibilityState?.disabled).toBe(true);
    expect(slotBloqueado.props.accessibilityState?.disabled).toBe(true);
    expect(slotFechamento.props.accessibilityState?.disabled).toBe(true);
    expect(slotLivre.props.accessibilityState?.disabled).toBe(false);

    // Exibe rótulos visuais de motivo dentro dos botões vermelhos
    expect(screen.getByText('Ocupado')).toBeTruthy();
    expect(screen.getByText('Bloqueado')).toBeTruthy();
    expect(screen.getByText('Fechamento')).toBeTruthy();
  });

  it('impede confirmar agendamento de 3 horas (09:00-12:00) se 10:00 ficou ocupado na revalidação pré-envio', async () => {
    estabelecimentoService.consultarHorariosDisponiveis.mockResolvedValue({
      data: '2027-01-15',
      aberto: true,
      horarioAbertura: '09:00',
      horarioFechamento: '19:00',
      mensagem: '2 horários livres',
      horarios: [
        { horario: '09:00', disponivel: true, status: 'DISPONIVEL', motivo: null },
        { horario: '14:00', disponivel: true, status: 'DISPONIVEL', motivo: null },
      ],
    });

    await render(<Agendamento loja={LOJA_EXEMPLO} />);

    await waitFor(() => {
      expect(screen.getByText('Microblading Fio a Fio')).toBeTruthy();
    });

    // Marca os dois serviços (120 + 60 = 180 min = 3 horas)
    await fireEvent.press(screen.getByText('Microblading Fio a Fio'));
    await fireEvent.press(screen.getByText('Corte Moderno e Escova'));

    // Seleciona profissional
    await fireEvent.press(screen.getByText('Selecione um profissional'));
    await fireEvent.press(
      screen.getByText('Camila Rocha (Especialista Sobrancelhas)')
    );

    // Seleciona data futura no calendário para que 09:00 esteja no futuro
    await fireEvent.press(screen.getByLabelText('Selecionar data do agendamento'));
    await fireEvent.press(screen.getByLabelText('Próximo mês'));
    await fireEvent.press(screen.getByText('15'));

    await waitFor(() => {
      expect(screen.getByText('Horário disponível (180 min)')).toBeTruthy();
      expect(screen.getByLabelText('Selecionar horário 09:00')).toBeTruthy();
    });

    await fireEvent.press(screen.getByLabelText('Selecionar horário 09:00'));

    // Na revalidação atômica pré-envio, o back-end indica que 09:00 (09:00-12:00) agora conflita com 10:00
    estabelecimentoService.consultarHorariosDisponiveis.mockResolvedValueOnce({
      data: '2027-01-15',
      aberto: true,
      horarioAbertura: '09:00',
      horarioFechamento: '19:00',
      mensagem: '1 horário livre',
      horarios: [
        { horario: '09:00', disponivel: false, status: 'OCUPADO', motivo: 'Horário já reservado' },
        { horario: '14:00', disponivel: true, status: 'DISPONIVEL', motivo: null },
      ],
    });

    await fireEvent.press(screen.getByText('Confirmar Agendamento'));

    await waitFor(() => {
      expect(Alert.alert).toHaveBeenCalledWith(
        'Horário indisponível',
        expect.stringContaining('180 min')
      );
    });

    expect(agendamentoService.criarMultiplosAgendamentos).not.toHaveBeenCalled();
  });

  it('exibe aviso claro quando o estabelecimento não tem profissionais cadastrados em vez de usar profissionais fictícios', async () => {
    estabelecimentoService.listarProfissionaisPorEstabelecimento.mockResolvedValueOnce([]);

    await render(<Agendamento loja={LOJA_EXEMPLO} />);

    await waitFor(() => {
      expect(
        screen.getByText(
          'Este estabelecimento ainda não possui profissionais cadastrados para agendamento.'
        )
      ).toBeTruthy();
    });
    expect(screen.queryByText('Selecione um profissional')).toBeNull();
  });

  it('exibe estado de erro com botão Tentar novamente quando a consulta de horários falha na API', async () => {
    estabelecimentoService.consultarHorariosDisponiveis.mockRejectedValueOnce(
      new Error('Falha de conexão com o servidor')
    );

    await render(<Agendamento loja={LOJA_EXEMPLO} />);

    await waitFor(() => {
      expect(screen.getByText('Falha de conexão com o servidor')).toBeTruthy();
      expect(screen.getByText('Tentar novamente')).toBeTruthy();
    });
  });
});
