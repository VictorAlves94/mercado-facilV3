package com.mercadofacil.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AutorizarRequest(

        @NotBlank(message = "Email é obrigatório")
        @Email(message = "Email inválido")
        @Size(max = 120, message = "Email deve ter no máximo 120 caracteres")
        String email,

        @NotBlank(message = "Senha é obrigatória")
        @Size(max = 100, message = "Senha deve ter no máximo 100 caracteres")
        String senha,

        @NotNull(message = "Perfis permitidos são obrigatórios")
        @Size(min = 1, message = "Informe pelo menos um perfil permitido")
        List<@NotBlank(message = "Perfil inválido") String> perfisPermitidos
) {}
