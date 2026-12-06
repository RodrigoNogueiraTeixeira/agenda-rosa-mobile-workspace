package com.agendarosa.service;

import com.agendarosa.dto.LembreteWhatsappResponseDTO;
import com.agendarosa.model.Agendamento;
import com.agendarosa.model.Cliente;
import com.agendarosa.model.Estabelecimento;
import com.agendarosa.model.Servico;
import com.agendarosa.repository.AgendamentoRepository;
import com.agendarosa.repository.ClienteRepository;
import com.agendarosa.repository.EstabelecimentoRepository;
import com.agendarosa.repository.ServicoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes Unitários do WhatsappLembreteService (Cliente, Estabelecimento, Serviço e GPS)")
class WhatsappLembreteServiceTest {

    @Mock
    private AgendamentoRepository agendamentoRepository;

    @Mock
    private ClienteRepository clienteRepository;

    @Mock
    private EstabelecimentoRepository estabelecimentoRepository;

    @Mock
    private ServicoRepository servicoRepository;

    private WhatsappLembreteService whatsappLembreteService;

    @BeforeEach
    void setUp() {
        whatsappLembreteService = new WhatsappLembreteService(
                agendamentoRepository,
                clienteRepository,
                estabelecimentoRepository,
                servicoRepository
        );
    }

    @Test
    @DisplayName("Deve incluir nome da cliente, estabelecimento, serviço e link de GPS no lembrete de véspera")
    void deveIncluirNomeEstabelecimentoServicoELinkGpsNoLembreteVespera() {
        LocalDate hoje = LocalDate.of(2026, 11, 12);
        String dataAmanha = "2026-11-13";

        Agendamento agendamentoAmanha = new Agendamento();
        agendamentoAmanha.setId(80);
        agendamentoAmanha.setClienteId(1);
        agendamentoAmanha.setEstabelecimentoId(10);
        agendamentoAmanha.setServicoId(20);
        agendamentoAmanha.setNomeCliente("Juliana Costa");
        agendamentoAmanha.setTelefoneCliente("(11) 97777-6666");
        agendamentoAmanha.setEstabelecimentoNome("Studio Glamour");
        agendamentoAmanha.setProfissional("Renata");
        agendamentoAmanha.setDataAgendamento(dataAmanha);
        agendamentoAmanha.setHorarioInicio("10:00");
        agendamentoAmanha.setStatus("Confirmado");

        when(agendamentoRepository.findAll()).thenReturn(List.of(agendamentoAmanha));
        when(servicoRepository.findById(20)).thenReturn(Optional.of(
                new Servico(20, 10, "Design de Sobrancelhas", 90.0, 9000, "Sobrancelha", 45, "Facial", "ativo")
        ));
        when(estabelecimentoRepository.findById(10)).thenReturn(Optional.of(
                new Estabelecimento(10, "Studio Glamour", "São Paulo", "Pinheiros", "Rua dos Pinheiros, 300", "05422-000", null, -23.565, -46.685, 1)
        ));

        List<LembreteWhatsappResponseDTO> disparados = whatsappLembreteService.verificarEDispararLembretesVespera(hoje);

        assertEquals(1, disparados.size());
        LembreteWhatsappResponseDTO lembrete = disparados.get(0);
        assertEquals(80, lembrete.agendamentoId());
        assertEquals(WhatsappLembreteService.TIPO_VESPERA_1_DIA, lembrete.tipoLembrete());

        // 1. Fala o nome da cliente
        assertTrue(lembrete.mensagemFormatada().contains("Juliana Costa"));
        // 2. Fala o estabelecimento agendado
        assertTrue(lembrete.mensagemFormatada().contains("Studio Glamour"));
        // 3. Fala qual serviço foi agendado
        assertTrue(lembrete.mensagemFormatada().contains("Design de Sobrancelhas"));
        // 4. Encaminha link direto para GPS sem parâmetro '?' (evita erro %3F / 404 no WhatsApp)
        assertNotNull(lembrete.linkGps());
        assertTrue(lembrete.linkGps().startsWith("https://www.google.com/maps/place/"));
        assertFalse(lembrete.linkGps().contains("?"));
        assertTrue(lembrete.mensagemFormatada().contains("📍 *Como chegar (GPS):*"));
        assertTrue(lembrete.mensagemFormatada().contains(lembrete.linkGps()));
    }

    @Test
    @DisplayName("Deve incluir nome da cliente, estabelecimento, serviço e rota GPS no lembrete de 1h30 antes")
    void deveIncluirNomeEstabelecimentoServicoEGPSNoLembreteDeUmaHoraEMeia() {
        LocalDateTime instanteReferencia = LocalDateTime.of(2026, 11, 12, 13, 0);

        Agendamento agendamentoEm90Min = new Agendamento();
        agendamentoEm90Min.setId(50);
        agendamentoEm90Min.setClienteId(1);
        agendamentoEm90Min.setEstabelecimentoId(10);
        agendamentoEm90Min.setServicoId(20);
        agendamentoEm90Min.setNomeCliente("Mariana Silva");
        agendamentoEm90Min.setTelefoneCliente("(11) 98888-7777");
        agendamentoEm90Min.setEstabelecimentoNome("Espaço Rosa");
        agendamentoEm90Min.setProfissional("Ana Paula");
        agendamentoEm90Min.setDataAgendamento("2026-11-12");
        agendamentoEm90Min.setHorarioInicio("14:30"); // 90 min de antecedência
        agendamentoEm90Min.setStatus("Confirmado");

        when(agendamentoRepository.findAll()).thenReturn(List.of(agendamentoEm90Min));
        when(servicoRepository.findById(20)).thenReturn(Optional.of(
                new Servico(20, 10, "Limpeza de Pele Profunda", 180.0, 18000, "Estética", 60, "Facial", "ativo")
        ));
        when(estabelecimentoRepository.findById(10)).thenReturn(Optional.of(
                new Estabelecimento(10, "Espaço Rosa", "São Paulo", "Moema", "Av. Ibirapuera, 1500", "04028-000", null, -23.601, -46.662, 1)
        ));

        List<LembreteWhatsappResponseDTO> disparados = whatsappLembreteService
                .verificarEDispararLembretesUmaHoraEMeia(instanteReferencia);

        assertEquals(1, disparados.size());
        LembreteWhatsappResponseDTO lembrete = disparados.get(0);

        // Validações
        assertEquals("Mariana Silva", lembrete.nomeCliente());
        assertEquals("Espaço Rosa", lembrete.estabelecimentoNome());
        assertEquals("Limpeza de Pele Profunda", lembrete.nomeServico());
        assertTrue(lembrete.mensagemFormatada().contains("Mariana Silva"));
        assertTrue(lembrete.mensagemFormatada().contains("Espaço Rosa"));
        assertTrue(lembrete.mensagemFormatada().contains("Limpeza de Pele Profunda"));
        assertTrue(lembrete.mensagemFormatada().contains("1 hora e 30 minutos"));
        assertTrue(lembrete.mensagemFormatada().contains("📍 *Como chegar (GPS):*"));
        assertTrue(lembrete.mensagemFormatada().contains("/maps/place/-23.601,-46.662"));
    }

    @Test
    @DisplayName("Deve enviar 1 bloco de texto separado no WhatsApp para cada agendamento ativo com o link do mapa")
    void deveEnviarBlocosSeparadosParaCadaAgendamentoAtivo() {
        Cliente cliente = new Cliente();
        cliente.setId(1);
        cliente.setNome("Mariana Silva");
        cliente.setEmail("mariana@email.com");

        Agendamento ag1 = new Agendamento();
        ag1.setId(101);
        ag1.setClienteId(1);
        ag1.setEstabelecimentoId(10);
        ag1.setServicoId(20);
        ag1.setNomeCliente("Mariana Silva");
        ag1.setTelefoneCliente("62983430716");
        ag1.setEstabelecimentoNome("Salão da Bia");
        ag1.setProfissional("Ana Paula");
        ag1.setDataAgendamento("2026-11-29");
        ag1.setHorarioInicio("16:00");
        ag1.setStatus("Confirmado");

        Agendamento ag2 = new Agendamento();
        ag2.setId(102);
        ag2.setClienteId(1);
        ag2.setEstabelecimentoId(10);
        ag2.setServicoId(20);
        ag2.setNomeCliente("Mariana Silva");
        ag2.setTelefoneCliente("62983430716");
        ag2.setEstabelecimentoNome("Studio Bella");
        ag2.setProfissional("Camila");
        ag2.setDataAgendamento("2026-11-30");
        ag2.setHorarioInicio("10:30");
        ag2.setStatus("Aguardando Pagamento");

        when(clienteRepository.findByEmail("mariana@email.com")).thenReturn(Optional.of(cliente));
        when(agendamentoRepository.findByClienteIdOrderByDataDescHorarioDesc(1)).thenReturn(List.of(ag1, ag2));
        when(servicoRepository.findById(20)).thenReturn(Optional.of(
                new Servico(20, 10, "Manicure Completa", 45.0, 4500, "Unhas", 45, "Unhas", "ativo")
        ));
        when(estabelecimentoRepository.findById(10)).thenReturn(Optional.of(
                new Estabelecimento(10, "Salão da Bia", "São Paulo", "Moema", "Rua das Flores, 50", "04517-000", null, -23.600, -46.660, 1)
        ));

        List<LembreteWhatsappResponseDTO> blocos = whatsappLembreteService.enviarBlocosAgendamentosCliente("mariana@email.com");

        assertEquals(2, blocos.size());
        assertEquals(WhatsappLembreteService.TIPO_RESUMO_AGENDAMENTO, blocos.get(0).tipoLembrete());
        assertEquals("5562*****0716", blocos.get(0).telefoneCliente());
        assertTrue(blocos.get(0).mensagemFormatada().contains("(1/2)"));
        assertTrue(blocos.get(1).mensagemFormatada().contains("(2/2)"));
        assertTrue(blocos.get(0).linkGps().equals("https://www.google.com/maps/place/-23.6,-46.66"));
    }

    @Test
    @DisplayName("Deve mascarar o telefone do cliente preservando apenas prefixo e 4 dígitos finais (LGPD)")
    void deveMascararTelefoneClienteComSeguranca() {
        assertEquals("5562*****0716", whatsappLembreteService.mascararTelefone("5562983430716"));
        assertEquals("62*****0716", whatsappLembreteService.mascararTelefone("(62) 98343-0716"));
        assertEquals("", whatsappLembreteService.mascararTelefone(""));
    }
}
