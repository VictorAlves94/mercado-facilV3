package com.mercadofacil.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelarVendaRequest(

    @NotBlank(message = "Motivo do cancelamento é obrigatório")
    @Size(min = 5, max = 255, message = "Motivo deve ter entre 5 e 255 caracteres")
    String motivo,

    // Credenciais do gerente/admin que autorizou o cancelamento.
    // Obrigatórias quando quem chama é OPERADOR; ignoradas para GERENTE/ADMIN.
    String autorizacaoEmail,

    String autorizacaoSenha
) {
    public CancelarVendaRequest(String motivo) {
        this(motivo, null, null);
    }
}
