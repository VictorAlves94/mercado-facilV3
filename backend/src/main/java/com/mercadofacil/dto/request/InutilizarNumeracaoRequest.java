package com.mercadofacil.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InutilizarNumeracaoRequest(
        @NotNull(message = "Número inicial é obrigatório")
        @Min(value = 1, message = "Número inicial deve ser pelo menos 1")
        Long numeroInicial,

        @NotNull(message = "Número final é obrigatório")
        @Min(value = 1, message = "Número final deve ser pelo menos 1")
        Long numeroFinal,

        @NotBlank(message = "Justificativa da inutilização é obrigatória")
        @Size(min = 15, max = 255,
                message = "Justificativa da inutilização deve ter entre 15 e 255 caracteres")
        String justificativa
) {}
