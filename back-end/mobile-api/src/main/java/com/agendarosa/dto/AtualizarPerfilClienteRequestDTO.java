package com.agendarosa.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO para atualização dos dados cadastrais do cliente autenticado (PUT/PATCH /api/v1/clientes/me).
 * O e-mail não é editável por este endpoint; o cliente é sempre identificado pelo token JWT.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AtualizarPerfilClienteRequestDTO(
        @NotBlank(message = "O nome é obrigatório")
        @Size(min = 2, max = 80, message = "O nome deve ter entre 2 e 80 caracteres")
        String nome,

        @Size(max = 20, message = "O telefone deve ter no máximo 20 caracteres")
        String telefone,

        @Size(max = 60, message = "A cidade deve ter no máximo 60 caracteres")
        String cidade,

        @Size(max = 60, message = "O bairro deve ter no máximo 60 caracteres")
        String bairro
) {}
