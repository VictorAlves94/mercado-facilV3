package com.mercadofacil.dto.request;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja.AmbienteFiscal;
import com.mercadofacil.entity.ConfiguracaoFiscalLoja.RegimeTributario;
import jakarta.validation.constraints.*;

/**
 * Dados fiscais da loja. CSC, certificado e senha NÃO entram aqui:
 * são segredos e vivem em variáveis de ambiente por loja.
 */
public record ConfiguracaoFiscalRequest(

        @NotBlank(message = "CNPJ da loja é obrigatório")
        String cnpj,

        @NotBlank(message = "Inscrição estadual é obrigatória")
        @Size(max = 20, message = "Inscrição estadual deve ter no máximo 20 caracteres")
        String inscricaoEstadual,

        @NotBlank(message = "Razão social é obrigatória")
        @Size(max = 120, message = "Razão social deve ter no máximo 120 caracteres")
        String razaoSocial,

        @Size(max = 120, message = "Nome fantasia deve ter no máximo 120 caracteres")
        String nomeFantasia,

        @NotBlank(message = "Logradouro é obrigatório")
        @Size(max = 120, message = "Logradouro deve ter no máximo 120 caracteres")
        String logradouro,

        @NotBlank(message = "Número do endereço é obrigatório")
        @Size(max = 20, message = "Número deve ter no máximo 20 caracteres")
        String numeroEndereco,

        @Size(max = 60, message = "Complemento deve ter no máximo 60 caracteres")
        String complemento,

        @NotBlank(message = "Bairro é obrigatório")
        @Size(max = 60, message = "Bairro deve ter no máximo 60 caracteres")
        String bairro,

        @NotBlank(message = "Código do município (IBGE) é obrigatório")
        String codigoMunicipioIbge,

        @NotBlank(message = "Município é obrigatório")
        @Size(max = 80, message = "Município deve ter no máximo 80 caracteres")
        String municipio,

        @NotBlank(message = "UF é obrigatória")
        String uf,

        @NotBlank(message = "CEP é obrigatório")
        String cep,

        @Size(max = 20, message = "Telefone deve ter no máximo 20 caracteres")
        String telefone,

        @NotNull(message = "Regime tributário é obrigatório")
        RegimeTributario regimeTributario,

        @Min(value = 1, message = "Série da NFC-e deve ser pelo menos 1")
        @Max(value = 999, message = "Série da NFC-e deve ser no máximo 999")
        Integer serie,

        @Min(value = 1, message = "Próximo número da NFC-e deve ser pelo menos 1")
        Long proximoNumero,

        AmbienteFiscal ambiente,

        @Size(max = 10, message = "Identificador do CSC deve ter no máximo 10 caracteres")
        String cscId
) {}
