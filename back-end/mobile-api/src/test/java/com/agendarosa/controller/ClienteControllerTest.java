package com.agendarosa.controller;

import com.agendarosa.dto.AtualizarPerfilClienteRequestDTO;
import com.agendarosa.dto.ClienteResponseDTO;
import com.agendarosa.exception.GlobalExceptionHandler;
import com.agendarosa.service.ClienteService;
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
import org.springframework.security.core.Authentication;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes do ClienteController com MockMvc")
class ClienteControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ClienteService clienteService;

    @InjectMocks
    private ClienteController clienteController;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(clienteController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/clientes/me deve retornar 200 OK com dados do cliente autenticado")
    void deveBuscarPerfilDoCliente() throws Exception {
        Authentication auth = new UsernamePasswordAuthenticationToken("mariana@agendarosa.com", null);
        ClienteResponseDTO dto = new ClienteResponseDTO(
                7, "Mariana Oliveira", "mariana@agendarosa.com", "62991234567", "Goiânia", "Setor Marista"
        );
        when(clienteService.buscarPerfilPorEmail("mariana@agendarosa.com")).thenReturn(dto);

        mockMvc.perform(get("/api/v1/clientes/me").principal(auth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.nome").value("Mariana Oliveira"))
                .andExpect(jsonPath("$.cidade").value("Goiânia"));
    }

    @Test
    @DisplayName("PUT /api/v1/clientes/me deve persistir e retornar 200 OK com os dados atualizados")
    void deveAtualizarPerfilViaPut() throws Exception {
        Authentication auth = new UsernamePasswordAuthenticationToken("mariana@agendarosa.com", null);
        AtualizarPerfilClienteRequestDTO req = new AtualizarPerfilClienteRequestDTO(
                "Mariana Santos", "62988887777", "Goiânia", "Jardim Goiás"
        );
        ClienteResponseDTO resp = new ClienteResponseDTO(
                7, "Mariana Santos", "mariana@agendarosa.com", "62988887777", "Goiânia", "Jardim Goiás"
        );

        when(clienteService.atualizarPerfilPorEmail(eq("mariana@agendarosa.com"), any(AtualizarPerfilClienteRequestDTO.class)))
                .thenReturn(resp);

        mockMvc.perform(put("/api/v1/clientes/me")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Mariana Santos"))
                .andExpect(jsonPath("$.telefone").value("62988887777"))
                .andExpect(jsonPath("$.bairro").value("Jardim Goiás"));
    }

    @Test
    @DisplayName("PATCH /api/v1/clientes/me também deve aceitar atualização e retornar 200 OK")
    void deveAtualizarPerfilViaPatch() throws Exception {
        Authentication auth = new UsernamePasswordAuthenticationToken("mariana@agendarosa.com", null);
        AtualizarPerfilClienteRequestDTO req = new AtualizarPerfilClienteRequestDTO(
                "Mariana Patch", "62988887777", "Goiânia", "Bueno"
        );
        ClienteResponseDTO resp = new ClienteResponseDTO(
                7, "Mariana Patch", "mariana@agendarosa.com", "62988887777", "Goiânia", "Bueno"
        );

        when(clienteService.atualizarPerfilPorEmail(eq("mariana@agendarosa.com"), any(AtualizarPerfilClienteRequestDTO.class)))
                .thenReturn(resp);

        mockMvc.perform(patch("/api/v1/clientes/me")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Mariana Patch"));
    }

    @Test
    @DisplayName("PUT /api/v1/clientes/me deve retornar 400 Bad Request quando o nome estiver em branco")
    void deveRejeitarNomeEmBranco() throws Exception {
        Authentication auth = new UsernamePasswordAuthenticationToken("mariana@agendarosa.com", null);
        AtualizarPerfilClienteRequestDTO req = new AtualizarPerfilClienteRequestDTO(
                "", "62988887777", "Goiânia", "Centro"
        );

        mockMvc.perform(put("/api/v1/clientes/me")
                        .principal(auth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro").value("Erro de validação dos campos"));
    }
}
