package com.mercadofacil.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AlterarSenhaRequest(

        @NotBlank(message = "Senha atual é obrigatória")
        @Size(max = 20, message = "Senha atual inválida")
        String senhaAtual,

        @NotBlank(message = "Nova senha é obrigatória")
        @Size(min = 8, max = 20, message = "\"Nova senha deve ter entre 8 e 20 caracteres\"")
        @Pattern(
                regexp = "^(?=.*[a-zA-Z])(?=.*\\d).+$",
                message = "Nova senha deve conter letras e números"
        )
        String novaSenha

) {}