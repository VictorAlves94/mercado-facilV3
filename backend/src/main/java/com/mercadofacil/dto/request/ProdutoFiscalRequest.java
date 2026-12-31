package com.mercadofacil.dto.request;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/**
 * Dados fiscais do produto (quem define é o contador da loja).
 * Regime normal usa cstIcms; Simples Nacional usa csosnIcms.
 */
public record ProdutoFiscalRequest(

        @NotBlank(message = "NCM é obrigatório")
        String ncm,

        @NotBlank(message = "CFOP é obrigatório")
        String cfop,

        String cstIcms,

        String csosnIcms,

        @NotBlank(message = "Origem da mercadoria é obrigatória")
        String origem,

        @DecimalMin(value = "0", message = "Alíquota de ICMS não pode ser negativa")
        @DecimalMax(value = "100", message = "Alíquota de ICMS não pode passar de 100%")
        BigDecimal aliquotaIcms,

        String cstPis,

        @DecimalMin(value = "0", message = "Alíquota de PIS não pode ser negativa")
        @DecimalMax(value = "100", message = "Alíquota de PIS não pode passar de 100%")
        BigDecimal aliquotaPis,

        String cstCofins,

        @DecimalMin(value = "0", message = "Alíquota de COFINS não pode ser negativa")
        @DecimalMax(value = "100", message = "Alíquota de COFINS não pode passar de 100%")
        BigDecimal aliquotaCofins,

        @Size(max = 6, message = "Unidade tributável deve ter no máximo 6 caracteres")
        String unidadeTributavel
) {}
