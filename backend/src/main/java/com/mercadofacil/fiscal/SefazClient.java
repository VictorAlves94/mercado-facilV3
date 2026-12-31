package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;

/**
 * Comunicação com a SEFAZ (autorização, cancelamento, inutilização e
 * status do serviço). Duas implementações:
 *  - SefazSoapClient: SOAP real nos web services da NF-e/NFC-e;
 *  - SefazSimuladoClient: respostas falsas e claras, para desenvolver e
 *    testar sem certificado nem rede (nunca afirma autorização real).
 * Quem escolhe é a propriedade app.fiscal.modo (SIMULADO é o padrão).
 */
public interface SefazClient {

    record ResultadoSefaz(boolean sucesso, String codigoRetorno, String mensagem,
                          String protocolo, String xmlRetorno, boolean simulado) {
        public static ResultadoSefaz ok(String codigo, String mensagem, String protocolo,
                                        String xmlRetorno, boolean simulado) {
            return new ResultadoSefaz(true, codigo, mensagem, protocolo, xmlRetorno, simulado);
        }
        public static ResultadoSefaz falha(String codigo, String mensagem,
                                           String xmlRetorno, boolean simulado) {
            return new ResultadoSefaz(false, codigo, mensagem, null, xmlRetorno, simulado);
        }
    }

    /** Envia o lote com a NFC-e assinada (NFeAutorizacao4). */
    ResultadoSefaz autorizar(ConfiguracaoFiscalLoja config, String xmlAssinado);

    /** Evento de cancelamento (RecepcaoEvento4, tpEvento 110111). */
    ResultadoSefaz cancelar(ConfiguracaoFiscalLoja config, String chaveAcesso,
                            String protocoloAutorizacao, String justificativa,
                            AssinadorXml assinador);

    /** Inutilização de faixa de numeração (NFeInutilizacao4). */
    ResultadoSefaz inutilizar(ConfiguracaoFiscalLoja config, long numeroInicial,
                              long numeroFinal, String justificativa,
                              AssinadorXml assinador);

    /** Status do serviço da SEFAZ da UF (NFeStatusServico4). */
    ResultadoSefaz statusServico(ConfiguracaoFiscalLoja config);

    boolean simulado();
}
