package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;

/**
 * SEFAZ simulada para desenvolvimento e testes: responde como se tivesse
 * autorizado/cancelado, mas marca tudo como SIMULADO no protocolo e na
 * mensagem. Nunca chamar isto de emissão real para o cliente.
 */
public class SefazSimuladoClient implements SefazClient {

    @Override
    public ResultadoSefaz autorizar(ConfiguracaoFiscalLoja config, String xmlAssinado) {
        return ResultadoSefaz.ok("100",
                "Autorizado o uso da NFC-e (SIMULADO - nenhuma nota foi enviada à SEFAZ).",
                "SIMULADO-" + System.currentTimeMillis(), null, true);
    }

    @Override
    public ResultadoSefaz cancelar(ConfiguracaoFiscalLoja config, String chaveAcesso,
                                   String protocoloAutorizacao, String justificativa,
                                   AssinadorXml assinador) {
        return ResultadoSefaz.ok("135",
                "Evento registrado e vinculado à NFC-e (SIMULADO).",
                "SIMULADO-CANC-" + System.currentTimeMillis(), null, true);
    }

    @Override
    public ResultadoSefaz inutilizar(ConfiguracaoFiscalLoja config, long numeroInicial,
                                     long numeroFinal, String justificativa,
                                     AssinadorXml assinador) {
        return ResultadoSefaz.ok("102",
                "Inutilização de número homologado (SIMULADO).",
                "SIMULADO-INUT-" + System.currentTimeMillis(), null, true);
    }

    @Override
    public ResultadoSefaz statusServico(ConfiguracaoFiscalLoja config) {
        return ResultadoSefaz.ok("107",
                "Serviço em operação (SIMULADO).", null, null, true);
    }

    @Override
    public boolean simulado() {
        return true;
    }
}
