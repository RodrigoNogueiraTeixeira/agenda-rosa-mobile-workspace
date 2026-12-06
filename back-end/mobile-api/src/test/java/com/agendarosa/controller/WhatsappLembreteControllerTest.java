package com.agendarosa.controller;

import com.agendarosa.dto.LembreteWhatsappResponseDTO;
import com.agendarosa.exception.GlobalExceptionHandler;
import com.agendarosa.service.WhatsappLembreteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes do WhatsappLembreteController com MockMvc")
class WhatsappLembreteControllerTest {

    private MockMvc mockMvc;

    @Mock
    private WhatsappLembreteService whatsappLembreteService;

    @InjectMocks
    private WhatsappLembreteController whatsappLembreteController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(whatsappLembreteController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/whatsapp/lembrete/{id}/disparar deve disparar lembrete de véspera quando solicitado")
    void deveDispararLembreteDeVesperaComSucesso() throws Exception {
        LembreteWhatsappResponseDTO response = new LembreteWhatsappResponseDTO(
                10,
                "Camila Rocha",
                "5511999998888",
                "Studio Bela",
                "Rua das Flores, 50 - Centro",
                "Design de Sobrancelhas",
                "Juliana",
                "2026-11-13",
                "10:00",
                1440L,
                "VESPERA_1_DIA",
                "🌸 *Agenda Rosa — Lembrete de Agendamento para Amanhã*...",
                "https://wa.me/5511999998888?text=...",
                "PRONTO_PARA_ENVIO",
                "2026-11-12T10:00:00"
        );

        when(whatsappLembreteService.dispararLembreteManual(eq(10), eq("VESPERA"))).thenReturn(response);

        mockMvc.perform(post("/api/v1/estabelecimentos/whatsapp/lembrete/10/disparar?tipo=VESPERA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agendamentoId").value(10))
                .andExpect(jsonPath("$.tipoLembrete").value("VESPERA_1_DIA"))
                .andExpect(jsonPath("$.whatsappUrl").exists());
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/whatsapp/lembrete/{id}/disparar padrão deve disparar lembrete de 1h30")
    void deveDispararLembreteDeUmaHoraEMeiaComSucesso() throws Exception {
        LembreteWhatsappResponseDTO response = new LembreteWhatsappResponseDTO(
                10,
                "Camila Rocha",
                "5511999998888",
                "Studio Bela",
                "Rua das Flores, 50 - Centro",
                "Design de Sobrancelhas",
                "Juliana",
                "2026-11-12",
                "16:00",
                90L,
                "PRE_ATENDIMENTO_1H30",
                "🌸 *Agenda Rosa — Lembrete de Atendimento*...",
                "https://wa.me/5511999998888?text=...",
                "PRONTO_PARA_ENVIO",
                "2026-11-12T14:30:00"
        );

        when(whatsappLembreteService.dispararLembreteManual(eq(10), eq("PRE_ATENDIMENTO"))).thenReturn(response);

        mockMvc.perform(post("/api/v1/estabelecimentos/whatsapp/lembrete/10/disparar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agendamentoId").value(10))
                .andExpect(jsonPath("$.tipoLembrete").value("PRE_ATENDIMENTO_1H30"))
                .andExpect(jsonPath("$.minutosRestantes").value(90))
                .andExpect(jsonPath("$.whatsappUrl").exists());
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/whatsapp/lembretes/enviar-meus deve exigir autenticação JWT")
    void deveExigirAutenticacaoParaEnviarMeusAgendamentosWhatsapp() throws Exception {
        mockMvc.perform(post("/api/v1/estabelecimentos/whatsapp/lembretes/enviar-meus"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/v1/estabelecimentos/whatsapp/lembretes/enviar-meus autenticado deve retornar blocos enviados")
    void deveEnviarMeusAgendamentosWhatsappQuandoAutenticado() throws Exception {
        LembreteWhatsappResponseDTO bloco = new LembreteWhatsappResponseDTO(
                101, "Mariana Silva", "5562*****0716", "Salão da Bia", "Rua das Flores, 50",
                "https://www.google.com/maps/place/-23.6,-46.66", "Manicure Completa", "Ana Paula",
                "2026-11-29", "16:00", 90L, WhatsappLembreteService.TIPO_RESUMO_AGENDAMENTO,
                "🌸 *Agenda Rosa — Seu Agendamento (1/1)*", "https://wa.me/5562983430716?text=ok",
                "ENVIADO_WHATSAPP_API", "2026-11-28T15:00:00"
        );

        when(whatsappLembreteService.enviarBlocosAgendamentosCliente("mariana@email.com"))
                .thenReturn(List.of(bloco));

        mockMvc.perform(post("/api/v1/estabelecimentos/whatsapp/lembretes/enviar-meus")
                        .principal(new UsernamePasswordAuthenticationToken("mariana@email.com", null, List.of())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].telefoneCliente").value("5562*****0716"))
                .andExpect(jsonPath("$[0].tipoLembrete").value("RESUMO_AGENDAMENTO"));
    }
}
