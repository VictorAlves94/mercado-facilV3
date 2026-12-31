package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Parse das respostas da SEFAZ com XML de exemplo — nenhum teste chama
 * a SEFAZ de verdade.
 */
@DisplayName("Cliente SEFAZ (parse, sem rede)")
class SefazSoapClientTest {

    @Test
    @DisplayName("autorização cStat 100 extrai protocolo")
    void autorizacaoOk() {
        String resposta = "<retEnviNFe><cStat>104</cStat><xMotivo>Lote processado</xMotivo>"
                + "<protNFe><infProt><cStat>100</cStat>"
                + "<xMotivo>Autorizado o uso da NF-e</xMotivo>"
                + "<nProt>153260000000001</nProt></infProt></protNFe></retEnviNFe>";
        SefazClient.ResultadoSefaz r = SefazSoapClient.interpretarAutorizacao(resposta);
        assertThat(r.sucesso()).isTrue();
        assertThat(r.protocolo()).isEqualTo("153260000000001");
        assertThat(r.simulado()).isFalse();
    }

    @Test
    @DisplayName("rejeição vira falha com mensagem limpa, sem código técnico solto")
    void rejeicao() {
        String resposta = "<retEnviNFe><protNFe><infProt><cStat>539</cStat>"
                + "<xMotivo>Duplicidade de NF-e</xMotivo></infProt></protNFe></retEnviNFe>";
        SefazClient.ResultadoSefaz r = SefazSoapClient.interpretarAutorizacao(resposta);
        assertThat(r.sucesso()).isFalse();
        assertThat(r.codigoRetorno()).isEqualTo("539");
        assertThat(r.mensagem()).contains("duplicada");
    }

    @Test
    @DisplayName("cancelamento cStat 135 é sucesso")
    void cancelamentoOk() {
        String resposta = "<retEnvEvento><retEvento><infEvento><cStat>135</cStat>"
                + "<xMotivo>Evento registrado</xMotivo><nProt>153260000000002</nProt>"
                + "</infEvento></retEvento></retEnvEvento>";
        SefazClient.ResultadoSefaz r = SefazSoapClient.interpretarEvento(resposta);
        assertThat(r.sucesso()).isTrue();
        assertThat(r.protocolo()).isEqualTo("153260000000002");
    }

    @Test
    @DisplayName("endpoint pode ser sobrescrito por variável de ambiente")
    void endpointOverride() {
        ConfiguracaoFiscalLoja config = NfceXmlBuilderTest.config();
        SefazSoapClient client = new SefazSoapClient(
                new SegredosFiscais(nome -> null),
                nome -> "FISCAL_ENDPOINT_DF_AUTORIZACAO_HOMOLOGACAO".equals(nome)
                        ? "https://exemplo.invalid/ws" : null,
                5);
        assertThat(client.endpoint(config, "AUTORIZACAO"))
                .isEqualTo("https://exemplo.invalid/ws");
        assertThat(client.endpoint(config, "STATUS")).contains("svrs");
    }

    @Test
    @DisplayName("sem certificado, assinador devolve aguardando certificado")
    void semCertificado() {
        AssinadorXmlDsig assinador = new AssinadorXmlDsig(new SegredosFiscais(nome -> null));
        AssinadorXml.Resultado r = assinador.assinar(1L, "<NFe><infNFe Id=\"NFe1\"/></NFe>");
        assertThat(r.status()).isEqualTo(AssinadorXml.Status.AGUARDANDO_CERTIFICADO);
        assertThat(r.mensagem()).contains("certificado");
        assertThat(assinador.certificadoConfigurado(1L)).isFalse();
    }

    @Test
    @DisplayName("simulador marca tudo como simulado")
    void simulador() {
        SefazSimuladoClient simulado = new SefazSimuladoClient();
        SefazClient.ResultadoSefaz r = simulado.autorizar(NfceXmlBuilderTest.config(), "<xml/>");
        assertThat(r.sucesso()).isTrue();
        assertThat(r.simulado()).isTrue();
        assertThat(r.mensagem()).contains("SIMULADO");
        assertThat(r.protocolo()).startsWith("SIMULADO-");
    }
}
