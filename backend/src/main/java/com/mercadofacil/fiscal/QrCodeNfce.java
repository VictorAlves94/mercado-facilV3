package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja.AmbienteFiscal;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;

/**
 * URL do QR Code da NFC-e (versão 2.00 do leiaute do QR Code):
 * {urlConsulta}?p={chave}|{versao}|{tpAmb}|{idCSC}|{hash}
 * hash = SHA-1("chave|versao|tpAmb|idCSC" + CSC), em hexadecimal.
 *
 * As URLs de consulta variam por UF e mudam com o tempo: as daqui são os
 * endereços públicos conhecidos e podem ser sobrescritas por variável de
 * ambiente (FISCAL_URL_CONSULTA_<UF>_<AMBIENTE>) sem recompilar.
 * Sem CSC configurado não há hash válido: o método devolve null e a nota
 * fica marcada como pendente de CSC.
 */
public final class QrCodeNfce {

    private QrCodeNfce() {}

    private static final Map<String, String> URL_CONSULTA_PRODUCAO = Map.ofEntries(
            Map.entry("DF", "https://www.fazenda.df.gov.br/nfce/qrcode"),
            Map.entry("SP", "https://www.nfce.fazenda.sp.gov.br/qrcode"),
            Map.entry("RJ", "https://www4.fazenda.rj.gov.br/consultaNFCe/QRCode"),
            Map.entry("MG", "https://portalsped.fazenda.mg.gov.br/portalnfce/sistema/qrcode.xhtml"),
            Map.entry("GO", "https://nfe.sefaz.go.gov.br/nfeweb/sites/nfce/danfeNFCe"),
            Map.entry("PR", "https://www.fazenda.pr.gov.br/nfce/qrcode"),
            Map.entry("RS", "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx"),
            Map.entry("SC", "https://sat.sef.sc.gov.br/nfce/qrcode"),
            Map.entry("BA", "https://nfe.sefaz.ba.gov.br/servicos/nfce/qrcode.aspx"),
            Map.entry("CE", "https://nfce.sefaz.ce.gov.br/pages/ShowNFCe.html"),
            Map.entry("PE", "https://nfce.sefaz.pe.gov.br/nfce-web/consultarNFCe"),
            Map.entry("MT", "https://www.sefaz.mt.gov.br/nfce/consultanfce"),
            Map.entry("MS", "https://www.dfe.ms.gov.br/nfce/qrcode"),
            Map.entry("ES", "https://app.sefaz.es.gov.br/ConsultaNFCe/qrcode.aspx"));

    private static final Map<String, String> URL_CONSULTA_HOMOLOGACAO = Map.ofEntries(
            Map.entry("DF", "https://www.fazenda.df.gov.br/nfce/qrcode"),
            Map.entry("SP", "https://www.homologacao.nfce.fazenda.sp.gov.br/qrcode"),
            Map.entry("RJ", "https://www4.fazenda.rj.gov.br/consultaNFCe/QRCode"),
            Map.entry("MG", "https://hportalsped.fazenda.mg.gov.br/portalnfce/sistema/qrcode.xhtml"),
            Map.entry("GO", "https://homolog.sefaz.go.gov.br/nfeweb/sites/nfce/danfeNFCe"),
            Map.entry("PR", "https://www.fazenda.pr.gov.br/nfce/qrcode"),
            Map.entry("RS", "https://www.sefaz.rs.gov.br/NFCE/NFCE-COM.aspx"),
            Map.entry("BA", "https://hnfe.sefaz.ba.gov.br/servicos/nfce/qrcode.aspx"));

    public static String urlConsulta(String uf, AmbienteFiscal ambiente) {
        String chaveEnv = "FISCAL_URL_CONSULTA_" + uf + "_" + ambiente.name();
        String sobrescrita = System.getenv(chaveEnv);
        if (sobrescrita != null && !sobrescrita.isBlank()) return sobrescrita;
        Map<String, String> mapa = ambiente == AmbienteFiscal.PRODUCAO
                ? URL_CONSULTA_PRODUCAO : URL_CONSULTA_HOMOLOGACAO;
        return mapa.get(uf);
    }

    /**
     * Monta a URL completa do QR Code. Devolve null quando falta CSC,
     * id do CSC ou URL de consulta da UF — nesses casos a nota não pode
     * ser considerada pronta para o consumidor consultar.
     */
    public static String montar(String chaveAcesso, AmbienteFiscal ambiente, String uf,
                                String cscId, String csc) {
        if (csc == null || csc.isBlank() || cscId == null || cscId.isBlank()) {
            return null;
        }
        String base = urlConsulta(uf, ambiente);
        if (base == null) return null;
        String idCsc = String.valueOf(Integer.parseInt(ValidadorFiscal.somenteDigitos(cscId)));
        String parametros = chaveAcesso + "|2|" + ambiente.getCodigo() + "|" + idCsc;
        return base + "?p=" + parametros + "|" + hash(parametros, csc);
    }

    public static String hash(String parametrosSemHash, String csc) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] digest = sha1.digest(
                    (parametrosSemHash + csc).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 indisponível nesta JVM.", e);
        }
    }
}
