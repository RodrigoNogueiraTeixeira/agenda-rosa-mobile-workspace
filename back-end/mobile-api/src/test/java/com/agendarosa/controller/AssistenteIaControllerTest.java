package com.agendarosa.controller;

import com.agendarosa.dto.AgendamentoResponseDTO;
import com.agendarosa.dto.ConsultaIaRequestDTO;
import com.agendarosa.dto.CriarAgendamentoRequestDTO;
import com.agendarosa.dto.MensagemHistoricoIaDTO;
import com.agendarosa.dto.RecomendacaoIaResponseDTO;
import com.agendarosa.exception.GlobalExceptionHandler;
import com.agendarosa.service.AssistenteIaService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes do AssistenteIaController com MockMvc (SCRUM-29)")
class AssistenteIaControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AssistenteIaService assistenteIaService;

    @InjectMocks
    private AssistenteIaController assistenteIaController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(assistenteIaController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/ia/consultar deve retornar 200 OK com recomendação da IA tratando cliente pelo nome")
    void deveConsultarAssistenteIaComSucesso() throws Exception {
        ConsultaIaRequestDTO request = new ConsultaIaRequestDTO(
                "Quero fazer hidratação capilar",
                "São Paulo",
                180.0,
                "Mariana Silva"
        );

        RecomendacaoIaResponseDTO response = new RecomendacaoIaResponseDTO(
                "Olá, Mariana! Sou a Assistente Rosa. Selecionei ótimas opções para você.",
                "Evite prender os fios com força antes do procedimento.",
                "Cabelo",
                List.of(),
                "Assistente Rosa IA"
        );

        when(assistenteIaService.consultarAssistente(any(ConsultaIaRequestDTO.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/estabelecimentos/ia/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriaIdentificada").value("Cabelo"))
                .andExpect(jsonPath("$.respostaAssistente").value("Olá, Mariana! Sou a Assistente Rosa. Selecionei ótimas opções para você."))
                .andExpect(jsonPath("$.dicaPreAtendimento").exists());
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/ia/consultar deve repassar histórico recente da conversa ao serviço")
    void deveConsultarAssistenteIaComHistoricoDeConversa() throws Exception {
        ConsultaIaRequestDTO request = new ConsultaIaRequestDTO(
                "E tem opção mais em conta?",
                "São Paulo",
                150.0,
                "Mariana Silva",
                -23.5505,
                -46.6333,
                List.of(
                        new MensagemHistoricoIaDTO("cliente", "Quero fazer hidratação capilar"),
                        new MensagemHistoricoIaDTO("rosa", "Olá, Mariana! Encontrei o Studio Bella.")
                )
        );

        RecomendacaoIaResponseDTO response = new RecomendacaoIaResponseDTO(
                "Mariana, continuando nosso atendimento! Separei opções dentro de R$ 150,00.",
                "Evite prender os fios com força antes do procedimento.",
                "Cabelo",
                List.of(),
                "Assistente Rosa IA"
        );

        when(assistenteIaService.consultarAssistente(any(ConsultaIaRequestDTO.class))).thenReturn(response);

        mockMvc.perform(post("/api/v1/estabelecimentos/ia/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoriaIdentificada").value("Cabelo"))
                .andExpect(jsonPath("$.respostaAssistente").value("Mariana, continuando nosso atendimento! Separei opções dentro de R$ 150,00."));
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/ia/confirmar-agendamento deve criar agendamento e retornar 201 Created")
    void deveConfirmarAgendamentoViaIaComSucesso() throws Exception {
        CriarAgendamentoRequestDTO request = new CriarAgendamentoRequestDTO(
                25, 3, "2026-12-01", "16:00", "Agendado via Assistente Rosa IA"
        );

        AgendamentoResponseDTO response = new AgendamentoResponseDTO(
                100, 1, "Mariana Silva", "mariana@email.com", "11999990000",
                7, "Salão da Bia", 25, "Manicure Completa", 45,
                3, "Ana Paula", "2026-12-01", "16:00", "16:45",
                45.0, "Aguardando Pagamento", "Agendado via Assistente Rosa IA", "2026-11-28T14:30:00"
        );

        when(assistenteIaService.confirmarAgendamentoViaIa(eq("mariana@email.com"), any(CriarAgendamentoRequestDTO.class)))
                .thenReturn(response);

        mockMvc.perform(post("/api/v1/estabelecimentos/ia/confirmar-agendamento")
                        .principal(new UsernamePasswordAuthenticationToken("mariana@email.com", null, List.of()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.estabelecimentoNome").value("Salão da Bia"))
                .andExpect(jsonPath("$.status").value("Aguardando Pagamento"));
    }
}
