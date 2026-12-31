package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import lombok.extern.slf4j.Slf4j;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente SOAP real dos web services NF-e/NFC-e 4.00, com TLS mútuo usando
 * o certificado A1 da loja. Endpoints por UF/ambiente são configuráveis
 * (FISCAL_ENDPOINT_{UF}_{SERVICO}_{AMBIENTE}) porque as SEFAZ mudam URLs;
 * a tabela abaixo traz os autorizadores mais comuns.
 *
 * Sem certificado ou sem endpoint para a UF, devolve falha com mensagem
 * limpa — nunca inventa autorização. Testes não chamam a SEFAZ real:
 * eles exercitam só o parse das respostas.
 */
@Slf4j
public class SefazSoapClient implements SefazClient {

    private final SegredosFiscais segredos;
    private final Function<String, String> propriedades;
    private final int timeoutSegundos;

    public SefazSoapClient(SegredosFiscais segredos, Function<String, String> propriedades,
                           int timeoutSegundos) {
        this.segredos = segredos;
        this.propriedades = propriedades;
        this.timeoutSegundos = timeoutSegundos > 0 ? timeoutSegundos : 30;
    }

    // Base dos serviços por UF (produção). Homologação troca o host quando
    // conhecido; nos demais casos use a variável de ambiente de override.
    private static final Map<String, String> BASE_PRODUCAO = Map.ofEntries(
            Map.entry("SP", "https://nfce.fazenda.sp.gov.br/ws"),
            Map.entry("PR", "https://nfce.sefa.pr.gov.br/nfce"),
            Map.entry("MG", "https://nfce.fazenda.mg.gov.br/nfce/services"),
            Map.entry("BA", "https://nfe.sefaz.ba.gov.br/webservices/NFeAutorizacao4"),
            Map.entry("CE", "https://nfce.sefaz.ce.gov.br/nfce/services"),
            Map.entry("PE", "https://nfce.sefaz.pe.gov.br/nfce-service/services"),
            Map.entry("MT", "https://nfce.sefaz.mt.gov.br/nfcews/services"),
            Map.entry("MS", "https://nfce.sefaz.ms.gov.br/ws"),
            Map.entry("GO", "https://nfe.sefaz.go.gov.br/nfe/services"),
            // UFs atendidas pela SVRS (incl. DF) usam o autorizador virtual.
            Map.entry("DF", "https://nfce.svrs.rs.gov.br/ws"),
            Map.entry("RJ", "https://nfce.svrs.rs.gov.br/ws"),
            Map.entry("RS", "https://nfce.svrs.rs.gov.br/ws"),
            Map.entry("SC", "https://nfce.svrs.rs.gov.br/ws"),
            Map.entry("ES", "https://nfce.svrs.rs.gov.br/ws"));

    private static final Map<String, String> BASE_HOMOLOGACAO = Map.ofEntries(
            Map.entry("SP", "https://homologacao.nfce.fazenda.sp.gov.br/ws"),
            Map.entry("PR", "https://homologacao.nfce.sefa.pr.gov.br/nfce"),
            Map.entry("MG", "https://hnfce.fazenda.mg.gov.br/nfce/services"),
            Map.entry("BA", "https://hnfe.sefaz.ba.gov.br/webservices/NFeAutorizacao4"),
            Map.entry("DF", "https://nfce-homologacao.svrs.rs.gov.br/ws"),
            Map.entry("RJ", "https://nfce-homologacao.svrs.rs.gov.br/ws"),
            Map.entry("RS", "https://nfce-homologacao.svrs.rs.gov.br/ws"),
            Map.entry("SC", "https://nfce-homologacao.svrs.rs.gov.br/ws"),
            Map.entry("ES", "https://nfce-homologacao.svrs.rs.gov.br/ws"));

    private static final Map<String, String> SERVICO = Map.of(
            "AUTORIZACAO", "NFeAutorizacao4",
            "EVENTO", "NFeRecepcaoEvento4",
            "INUTILIZACAO", "NFeInutilizacao4",
            "STATUS", "NFeStatusServico4");

    String endpoint(ConfiguracaoFiscalLoja config, String servico) {
        String chaveOverride = "FISCAL_ENDPOINT_" + config.getUf() + "_" + servico
                + "_" + config.getAmbiente().name();
        String override = propriedades.apply(chaveOverride);
        if (override != null && !override.isBlank()) return override.trim();
        Map<String, String> bases = config.getAmbiente()
                == ConfiguracaoFiscalLoja.AmbienteFiscal.PRODUCAO
                ? BASE_PRODUCAO : BASE_HOMOLOGACAO;
        String base = bases.get(config.getUf());
        if (base == null) return null;
        return base + "/" + SERVICO.get(servico) + ".asmx";
    }

    @Override
    public ResultadoSefaz autorizar(ConfiguracaoFiscalLoja config, String xmlAssinado) {
        String nfe = extrairElementoNfe(xmlAssinado);
        String lote = "<enviNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">"
                + "<idLote>1</idLote><indSinc>1</indSinc>" + nfe + "</enviNFe>";
        String resposta = enviar(config, "AUTORIZACAO",
                "http://www.portalfiscal.inf.br/nfe/wsdl/NFeAutorizacao4/nfeAutorizacaoLote",
                "nfeAutorizacaoLote", lote);
        if (resposta == null) return falhaConexaoOuConfig(config, "AUTORIZACAO");
        return interpretarAutorizacao(resposta);
    }

    @Override
    public ResultadoSefaz cancelar(ConfiguracaoFiscalLoja config, String chaveAcesso,
                                   String protocoloAutorizacao, String justificativa,
                                   AssinadorXml assinador) {
        String idEvento = "ID110111" + chaveAcesso + "01";
        String evento = "<envEvento xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"1.00\">"
                + "<idLote>1</idLote>"
                + "<evento versao=\"1.00\"><infEvento Id=\"" + idEvento + "\">"
                + "<cOrgao>" + ValidadorFiscal.codigoUf(config.getUf()) + "</cOrgao>"
                + "<tpAmb>" + config.getAmbiente().getCodigo() + "</tpAmb>"
                + "<CNPJ>" + config.getCnpj() + "</CNPJ>"
                + "<chNFe>" + chaveAcesso + "</chNFe>"
                + "<dhEvento>" + agora() + "</dhEvento>"
                + "<tpEvento>110111</tpEvento><nSeqEvento>1</nSeqEvento>"
                + "<verEvento>1.00</verEvento>"
                + "<detEvento versao=\"1.00\"><descEvento>Cancelamento</descEvento>"
                + "<nProt>" + protocoloAutorizacao + "</nProt>"
                + "<xJust>" + NfceXmlBuilder.esc(justificativa) + "</xJust>"
                + "</detEvento></infEvento></evento></envEvento>";
        AssinadorXml.Resultado assinatura = assinador.assinar(config.getLoja().getId(), evento);
        if (!assinatura.assinado()) {
            return ResultadoSefaz.falha("SEM_CERTIFICADO", assinatura.mensagem(), null, false);
        }
        String resposta = enviar(config, "EVENTO",
                "http://www.portalfiscal.inf.br/nfe/wsdl/NFeRecepcaoEvento4/nfeRecepcaoEvento",
                "nfeRecepcaoEvento", assinatura.xml());
        if (resposta == null) return falhaConexaoOuConfig(config, "EVENTO");
        return interpretarEvento(resposta);
    }

    @Override
    public ResultadoSefaz inutilizar(ConfiguracaoFiscalLoja config, long numeroInicial,
                                     long numeroFinal, String justificativa,
                                     AssinadorXml assinador) {
        String ano = String.valueOf(OffsetDateTime.now().getYear() % 100);
        String id = "ID" + ValidadorFiscal.codigoUf(config.getUf()) + ano + config.getCnpj()
                + "65" + String.format("%03d", config.getSerie())
                + String.format("%09d", numeroInicial) + String.format("%09d", numeroFinal);
        String xml = "<inutNFe xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">"
                + "<infInut Id=\"" + id + "\">"
                + "<tpAmb>" + config.getAmbiente().getCodigo() + "</tpAmb>"
                + "<xServ>INUTILIZAR</xServ>"
                + "<cUF>" + ValidadorFiscal.codigoUf(config.getUf()) + "</cUF>"
                + "<ano>" + ano + "</ano><CNPJ>" + config.getCnpj() + "</CNPJ>"
                + "<mod>65</mod><serie>" + config.getSerie() + "</serie>"
                + "<nNFIni>" + numeroInicial + "</nNFIni>"
                + "<nNFFin>" + numeroFinal + "</nNFFin>"
                + "<xJust>" + NfceXmlBuilder.esc(justificativa) + "</xJust>"
                + "</infInut></inutNFe>";
        AssinadorXml.Resultado assinatura = assinador.assinar(config.getLoja().getId(), xml);
        if (!assinatura.assinado()) {
            return ResultadoSefaz.falha("SEM_CERTIFICADO", assinatura.mensagem(), null, false);
        }
        String resposta = enviar(config, "INUTILIZACAO",
                "http://www.portalfiscal.inf.br/nfe/wsdl/NFeInutilizacao4/nfeInutilizacaoNF",
                "nfeInutilizacaoNF", assinatura.xml());
        if (resposta == null) return falhaConexaoOuConfig(config, "INUTILIZACAO");
        String cStat = extrairTag(resposta, "cStat");
        String xMotivo = extrairTag(resposta, "xMotivo");
        if ("102".equals(cStat)) {
            return ResultadoSefaz.ok(cStat, xMotivo, extrairTag(resposta, "nProt"), resposta, false);
        }
        return ResultadoSefaz.falha(cStat, mensagemAmigavel(cStat, xMotivo), resposta, false);
    }

    @Override
    public ResultadoSefaz statusServico(ConfiguracaoFiscalLoja config) {
        String xml = "<consStatServ xmlns=\"http://www.portalfiscal.inf.br/nfe\" versao=\"4.00\">"
                + "<tpAmb>" + config.getAmbiente().getCodigo() + "</tpAmb>"
                + "<cUF>" + ValidadorFiscal.codigoUf(config.getUf()) + "</cUF>"
                + "<xServ>STATUS</xServ></consStatServ>";
        String resposta = enviar(config, "STATUS",
                "http://www.portalfiscal.inf.br/nfe/wsdl/NFeStatusServico4/nfeStatusServicoNF",
                "nfeStatusServicoNF", xml);
        if (resposta == null) return falhaConexaoOuConfig(config, "STATUS");
        String cStat = extrairTag(resposta, "cStat");
        String xMotivo = extrairTag(resposta, "xMotivo");
        if ("107".equals(cStat)) {
            return ResultadoSefaz.ok(cStat, xMotivo, null, resposta, false);
        }
        return ResultadoSefaz.falha(cStat, mensagemAmigavel(cStat, xMotivo), resposta, false);
    }

    @Override
    public boolean simulado() {
        return false;
    }

    // ─── Parse das respostas (testável sem rede) ───────────────────────────

    static ResultadoSefaz interpretarAutorizacao(String resposta) {
        // Com indSinc=1, o protocolo vem dentro de protNFe/infProt.
        String prot = trecho(resposta, "protNFe");
        if (prot != null) {
            String cStat = extrairTag(prot, "cStat");
            String xMotivo = extrairTag(prot, "xMotivo");
            if ("100".equals(cStat) || "150".equals(cStat)) {
                return ResultadoSefaz.ok(cStat, xMotivo, extrairTag(prot, "nProt"), resposta, false);
            }
            return ResultadoSefaz.falha(cStat, mensagemAmigavel(cStat, xMotivo), resposta, false);
        }
        String cStat = extrairTag(resposta, "cStat");
        String xMotivo = extrairTag(resposta, "xMotivo");
        return ResultadoSefaz.falha(cStat, mensagemAmigavel(cStat, xMotivo), resposta, false);
    }

    static ResultadoSefaz interpretarEvento(String resposta) {
        String ret = trecho(resposta, "retEvento");
        String base = ret != null ? ret : resposta;
        String cStat = extrairTag(base, "cStat");
        String xMotivo = extrairTag(base, "xMotivo");
        if ("135".equals(cStat) || "136".equals(cStat) || "155".equals(cStat)) {
            return ResultadoSefaz.ok(cStat, xMotivo, extrairTag(base, "nProt"), resposta, false);
        }
        return ResultadoSefaz.falha(cStat, mensagemAmigavel(cStat, xMotivo), resposta, false);
    }

    static String mensagemAmigavel(String cStat, String xMotivo) {
        if (cStat == null) {
            return "A SEFAZ não respondeu como esperado. Tente de novo ou emita em contingência.";
        }
        String detalhe = xMotivo != null ? xMotivo : "";
        return switch (cStat) {
            case "204" -> "Nota duplicada na SEFAZ (já existe nota com este número). " + detalhe;
            case "217" -> "Nota não encontrada na SEFAZ. " + detalhe;
            case "225", "215" -> "XML da nota recusado pela SEFAZ (layout). Confira os dados fiscais. " + detalhe;
            case "301", "302" -> "Uso denegado pela SEFAZ: confira a situação cadastral da loja. " + detalhe;
            case "539" -> "Nota duplicada com diferença na chave de acesso. " + detalhe;
            case "573" -> "Evento duplicado na SEFAZ. " + detalhe;
            default -> "SEFAZ recusou (código " + cStat + "): " + detalhe;
        };
    }

    static String extrairTag(String xml, String tag) {
        if (xml == null) return null;
        Matcher m = Pattern.compile("<" + tag + ">(.*?)</" + tag + ">", Pattern.DOTALL).matcher(xml);
        return m.find() ? m.group(1).trim() : null;
    }

    private static String trecho(String xml, String tag) {
        if (xml == null) return null;
        Matcher m = Pattern.compile("<" + tag + "[ >].*?</" + tag + ">", Pattern.DOTALL).matcher(xml);
        return m.find() ? m.group() : null;
    }

    private static String extrairElementoNfe(String xmlAssinado) {
        String semDeclaracao = xmlAssinado.replaceFirst("^<\\?xml[^>]*\\?>", "").trim();
        return semDeclaracao;
    }

    // ─── Transporte SOAP com TLS mútuo ─────────────────────────────────────

    private ResultadoSefaz falhaConexaoOuConfig(ConfiguracaoFiscalLoja config, String servico) {
        if (endpoint(config, servico) == null) {
            return ResultadoSefaz.falha("SEM_ENDPOINT",
                    "Endpoint da SEFAZ não configurado para a UF " + config.getUf()
                            + ". Configure FISCAL_ENDPOINT_" + config.getUf() + "_" + servico
                            + "_" + config.getAmbiente().name() + " no servidor.",
                    null, false);
        }
        if (!segredos.certificadoConfigurado(config.getLoja().getId())) {
            return ResultadoSefaz.falha("SEM_CERTIFICADO",
                    "Aguardando certificado digital A1 da loja para falar com a SEFAZ.",
                    null, false);
        }
        return ResultadoSefaz.falha("SEM_CONEXAO",
                "Não foi possível falar com a SEFAZ agora. A venda pode seguir em contingência "
                        + "e a nota é transmitida depois.",
                null, false);
    }

    private String enviar(ConfiguracaoFiscalLoja config, String servico,
                          String soapAction, String operacao, String dadosMsg) {
        String url = endpoint(config, servico);
        if (url == null || !segredos.certificadoConfigurado(config.getLoja().getId())) {
            return null;
        }
        String envelope = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
                + "<soap12:Envelope xmlns:soap12=\"http://www.w3.org/2003/05/soap-envelope\">"
                + "<soap12:Body>"
                + "<" + operacao + " xmlns=\"http://www.portalfiscal.inf.br/nfe/wsdl/"
                + SERVICO.get(servico) + "\">"
                + "<nfeDadosMsg>" + dadosMsg + "</nfeDadosMsg>"
                + "</" + operacao + "></soap12:Body></soap12:Envelope>";
        try {
            HttpClient cliente = HttpClient.newBuilder()
                    .sslContext(contextoTls(config.getLoja().getId()))
                    .connectTimeout(Duration.ofSeconds(timeoutSegundos))
                    .build();
            HttpRequest requisicao = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(timeoutSegundos))
                    .header("Content-Type", "application/soap+xml; charset=utf-8; action=\"" + soapAction + "\"")
                    .POST(HttpRequest.BodyPublishers.ofString(envelope, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resposta = cliente.send(requisicao,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resposta.statusCode() >= 400) {
                log.warn("SEFAZ {} respondeu HTTP {}", servico, resposta.statusCode());
                return null;
            }
            return resposta.body();
        } catch (Exception e) {
            log.warn("Falha de comunicação com a SEFAZ ({}): {}", servico, e.getClass().getSimpleName());
            return null;
        }
    }

    private SSLContext contextoTls(Long lojaId) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        char[] senha = segredos.senhaCertificado(lojaId).toCharArray();
        byte[] base64 = segredos.certificadoBase64(lojaId);
        try (InputStream entrada = base64 != null
                ? new ByteArrayInputStream(base64)
                : new FileInputStream(segredos.caminhoCertificado(lojaId))) {
            keyStore.load(entrada, senha);
        }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, senha);
        SSLContext contexto = SSLContext.getInstance("TLS");
        contexto.init(kmf.getKeyManagers(), null, null);
        return contexto;
    }

    private static String agora() {
        return OffsetDateTime.now(ZoneId.of("America/Sao_Paulo"))
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"));
    }
}
