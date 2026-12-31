package com.mercadofacil.dto.response;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;

/**
 * Configuração fiscal da loja para a tela. Nunca inclui CSC, certificado
 * ou senha — só diz se eles estão configurados no servidor.
 */
public record ConfiguracaoFiscalResponse(
        Long id,
        Long lojaId,
        String cnpj,
        String inscricaoEstadual,
        String razaoSocial,
        String nomeFantasia,
        String logradouro,
        String numeroEndereco,
        String complemento,
        String bairro,
        String codigoMunicipioIbge,
        String municipio,
        String uf,
        String cep,
        String telefone,
        String regimeTributario,
        Integer serie,
        Long proximoNumero,
        String ambiente,
        String cscId,
        boolean cscConfigurado,
        boolean certificadoConfigurado,
        boolean modoSimulado,
        boolean ativa
) {
    public static ConfiguracaoFiscalResponse from(ConfiguracaoFiscalLoja c,
                                                  boolean cscConfigurado,
                                                  boolean certificadoConfigurado,
                                                  boolean modoSimulado) {
        return new ConfiguracaoFiscalResponse(
                c.getId(), c.getLoja().getId(), c.getCnpj(), c.getInscricaoEstadual(),
                c.getRazaoSocial(), c.getNomeFantasia(), c.getLogradouro(),
                c.getNumeroEndereco(), c.getComplemento(), c.getBairro(),
                c.getCodigoMunicipioIbge(), c.getMunicipio(), c.getUf(), c.getCep(),
                c.getTelefone(), c.getRegimeTributario().name(), c.getSerie(),
                c.getProximoNumero(), c.getAmbiente().name(), c.getCscId(),
                cscConfigurado, certificadoConfigurado, modoSimulado, c.isAtiva());
    }
}
