import { agendamentoService } from '../src/services/agendamento-service';
import { request } from '../src/services/api';

jest.mock('../src/services/api', () => ({
  request: jest.fn(),
}));

describe('agendamentoService (validação em lote e propagação de erros)', () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it('valida o lote completo em /agendamentos/validar-lote antes de enviar o 1º serviço e aborta sem criar reserva parcial em caso de conflito', async () => {
    request.mockRejectedValueOnce(
      new Error('O profissional já possui um agendamento neste horário.')
    );

    await expect(
      agendamentoService.criarMultiplosAgendamentos({
        servicosIds: [10, 11],
        servicosDetalhes: [
          { id: 10, duracaoMinutos: 120 },
          { id: 11, duracaoMinutos: 60 },
        ],
        profissionalId: 5,
        data: '2027-01-15',
        horarioInicio: '09:00',
        observacoes: 'Teste lote',
      })
    ).rejects.toThrow('O profissional já possui um agendamento neste horário.');

    expect(request).toHaveBeenCalledTimes(1);
    expect(request).toHaveBeenCalledWith(
      '/agendamentos/validar-lote',
      expect.objectContaining({
        method: 'POST',
        body: JSON.stringify([
          {
            servicoId: 10,
            profissionalId: 5,
            data: '2027-01-15',
            horarioInicio: '09:00',
            observacoes: 'Teste lote',
          },
          {
            servicoId: 11,
            profissionalId: 5,
            data: '2027-01-15',
            horarioInicio: '11:00',
            observacoes: 'Teste lote',
          },
        ]),
      })
    );
  });

  it('envia os serviços sequenciais após o lote ser aprovado pelo back-end', async () => {
    request
      .mockResolvedValueOnce({ valido: true, quantidade: 2 })
      .mockResolvedValueOnce({ protocolo: 'p1', status: 'PROCESSANDO' })
      .mockResolvedValueOnce({ protocolo: 'p2', status: 'PROCESSANDO' });

    const respostas = await agendamentoService.criarMultiplosAgendamentos({
      servicosIds: [10, 11],
      servicosDetalhes: [
        { id: 10, duracaoMinutos: 90 },
        { id: 11, duracaoMinutos: 60 },
      ],
      profissionalId: 5,
      data: '2027-01-15',
      horarioInicio: '09:00',
    });

    expect(respostas).toHaveLength(2);
    expect(request).toHaveBeenNthCalledWith(
      1,
      '/agendamentos/validar-lote',
      expect.objectContaining({ method: 'POST' })
    );
    expect(request).toHaveBeenNthCalledWith(
      2,
      '/agendamentos',
      expect.objectContaining({
        method: 'POST',
        body: expect.stringContaining('"horarioInicio":"09:00"'),
      })
    );
    expect(request).toHaveBeenNthCalledWith(
      3,
      '/agendamentos',
      expect.objectContaining({
        method: 'POST',
        body: expect.stringContaining('"horarioInicio":"10:30"'),
      })
    );
  });

  it('propaga falha de rede em criarAgendamento em vez de fabricar agendamento fictício com Date.now()', async () => {
    request.mockRejectedValueOnce(new Error('Failed to fetch'));

    await expect(
      agendamentoService.criarAgendamento({
        servicoId: 10,
        profissionalId: 5,
        data: '2027-01-15',
        horarioInicio: '14:00',
      })
    ).rejects.toThrow('Failed to fetch');
  });
});
