package com.agendarosa.service;

import com.agendarosa.dto.AtualizarPerfilClienteRequestDTO;
import com.agendarosa.dto.ClienteResponseDTO;
import com.agendarosa.model.Cliente;
import com.agendarosa.repository.ClienteRepository;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço de gerenciamento e consulta de informações de Clientes.
 */
@Service
public class ClienteService {

    private final ClienteRepository clienteRepository;

    public ClienteService(ClienteRepository clienteRepository) {
        this.clienteRepository = clienteRepository;
    }

    /**
     * Busca o perfil do cliente pelo e-mail e retorna um DTO seguro.
     */
    @Transactional(readOnly = true)
    public ClienteResponseDTO buscarPerfilPorEmail(String email) {
        Cliente cliente = clienteRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Cliente não encontrado com o e-mail: " + email));

        return ClienteResponseDTO.fromEntity(cliente);
    }

    /**
     * Atualiza os dados cadastrais (nome, telefone, cidade e bairro) do cliente autenticado no banco.
     */
    @Transactional
    public ClienteResponseDTO atualizarPerfilPorEmail(String email, AtualizarPerfilClienteRequestDTO dto) {
        Cliente cliente = clienteRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Cliente não encontrado com o e-mail: " + email));

        String nomeLimpo = dto.nome() != null ? dto.nome().trim() : "";
        if (nomeLimpo.length() < 2) {
            throw new IllegalArgumentException("O nome deve ter pelo menos 2 caracteres.");
        }

        String telefoneDigitos = dto.telefone() != null
                ? dto.telefone().replaceAll("\\D", "")
                : "";
        if (!telefoneDigitos.isEmpty() && (telefoneDigitos.length() < 10 || telefoneDigitos.length() > 13)) {
            throw new IllegalArgumentException("Informe um telefone válido com DDD.");
        }

        cliente.setNome(nomeLimpo);
        cliente.setTelefone(telefoneDigitos.isEmpty() ? null : telefoneDigitos);
        cliente.setCidade(normalizarOpcional(dto.cidade()));
        cliente.setBairro(normalizarOpcional(dto.bairro()));

        Cliente salvo = clienteRepository.save(cliente);
        return ClienteResponseDTO.fromEntity(salvo);
    }

    private String normalizarOpcional(String valor) {
        if (valor == null) {
            return null;
        }
        String limpo = valor.trim();
        return limpo.isEmpty() ? null : limpo;
    }
}
