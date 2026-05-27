package com.mercadofacil.dto.request;

import com.mercadofacil.entity.Usuario;
import jakarta.validation.constraints.*;

public record UsuarioRequest(

        @NotBlank(message = "Nome é obrigatório")
        @Size(min = 2, max = 100, message = "Nome deve ter entre 2 e 100 caracteres")
        String nome,

        @NotBlank(message = "Email é obrigatório")
        @Email(message = "Email inválido")
        String email,

        // Sem anotações de validação aqui — a política de senha é validada
        // no UsuarioService.validarSenha() para tratar criação vs edição:
        // - Criação: obrigatória, mínimo 8 chars, letras + números
        // - Edição: opcional — se vazia, mantém a senha atual
        String senha,

        @NotNull(message = "Perfil é obrigatório")
        Usuario.Perfil perfil,

        @Positive(message = "Loja inválida")
        Long lojaId

) {}