package com.agendarosa.service;

import com.agendarosa.dto.AtualizarPerfilClienteRequestDTO;
import com.agendarosa.dto.ClienteResponseDTO;
import com.agendarosa.model.Cliente;
import com.agendarosa.repository.ClienteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários para o ClienteService")
class ClienteServiceTest {

    @Mock
    private ClienteRepository clienteRepository;

    @InjectMocks
    private ClienteService clienteService;

    @Test
    @DisplayName("Deve atualizar nome, telefone, cidade e bairro do cliente autenticado no banco")
    void atualizarPerfilPorEmail_ComDadosValidos_DevePersistirNoRepositorio() {
        String email = "mariana@agendarosa.com";
        Cliente existente = new Cliente(7, "Mariana", email, "hash", "62991234567", "Goiânia", "Setor Marista");

        when(clienteRepository.findByEmail(email)).thenReturn(Optional.of(existente));
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

        AtualizarPerfilClienteRequestDTO dto = new AtualizarPerfilClienteRequestDTO(
                "  Mariana Oliveira Santos  ",
                "(62) 98888-7777",
                "Aparecida de Goiânia",
                "Centro"
        );

        ClienteResponseDTO resposta = clienteService.atualizarPerfilPorEmail(email, dto);

        assertEquals(7, resposta.id());
        assertEquals("Mariana Oliveira Santos", resposta.nome());
        assertEquals(email, resposta.email());
        assertEquals("62988887777", resposta.telefone());
        assertEquals("Aparecida de Goiânia", resposta.cidade());
        assertEquals("Centro", resposta.bairro());
        verify(clienteRepository, times(1)).save(existente);
    }

    @Test
    @DisplayName("Deve lançar IllegalArgumentException quando telefone informado tiver menos de 10 dígitos")
    void atualizarPerfilPorEmail_ComTelefoneInvalido_DeveLancarExcecao() {
        String email = "mariana@agendarosa.com";
        Cliente existente = new Cliente(7, "Mariana", email, "hash", "62991234567", "Goiânia", "Setor Marista");
        when(clienteRepository.findByEmail(email)).thenReturn(Optional.of(existente));

        AtualizarPerfilClienteRequestDTO dto = new AtualizarPerfilClienteRequestDTO(
                "Mariana Oliveira", "12345", "Goiânia", "Centro"
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                clienteService.atualizarPerfilPorEmail(email, dto)
        );

        assertTrue(ex.getMessage().contains("telefone válido"));
        verify(clienteRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar UsernameNotFoundException quando e-mail autenticado não existir")
    void atualizarPerfilPorEmail_QuandoClienteNaoExiste_DeveLancarExcecao() {
        when(clienteRepository.findByEmail("inexistente@agendarosa.com")).thenReturn(Optional.empty());

        AtualizarPerfilClienteRequestDTO dto = new AtualizarPerfilClienteRequestDTO(
                "Teste", "62999998888", "Goiânia", "Centro"
        );

        assertThrows(UsernameNotFoundException.class, () ->
                clienteService.atualizarPerfilPorEmail("inexistente@agendarosa.com", dto)
        );
    }
}
