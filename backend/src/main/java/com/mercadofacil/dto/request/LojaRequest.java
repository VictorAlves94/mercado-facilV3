package com.mercadofacil.dto.request;

import jakarta.validation.constraints.*;

public record LojaRequest(
        @NotBlank(message = "Nome da loja é obrigatório")
        @Size(min = 2, max = 100, message = "Nome deve ter entre 2 e 100 caracteres")
        String nome,

        @NotBlank(message = "Código é obrigatório")
        @Pattern(
                regexp = "^[A-Z0-9\\-]{2,20}$",
                message = "Código deve ter letras maiúsculas, números e hífen, entre 2 e 20 caracteres"
        )
        String codigo,

        @Size(max = 255, message = "Endereço deve ter no máximo 255 caracteres")
        String endereco,

        @Size(max = 20, message = "Telefone deve ter no máximo 20 caracteres")
        String telefone,

        @Pattern(
                regexp = "^$|^\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}$",
                message = "CNPJ deve estar no formato 00.000.000/0000-00"
        )
        String cnpj
) {}
