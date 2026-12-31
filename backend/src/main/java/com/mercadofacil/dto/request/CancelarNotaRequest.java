package com.mercadofacil.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A SEFAZ exige justificativa de cancelamento entre 15 e 255 caracteres. */
public record CancelarNotaRequest(
        @NotBlank(message = "Justificativa do cancelamento é obrigatória")
        @Size(min = 15, max = 255,
                message = "Justificativa do cancelamento deve ter entre 15 e 255 caracteres")
        String justificativa
) {}
