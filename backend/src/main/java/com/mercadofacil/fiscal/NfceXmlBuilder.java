package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import com.mercadofacil.entity.ItemVenda;
import com.mercadofacil.entity.ProdutoFiscal;
import com.mercadofacil.entity.Venda;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Gera o XML da NFC-e no leiaute 4.00 (modelo 65) a partir de uma venda
 * finalizada: ide, emit, dest (CPF opcional), det com impostos, total,
 * pag e infAdic. O XML sai sem assinatura — quem assina é o AssinadorXml.
 *
 * Os impostos são calculados das alíquotas cadastradas por produto.
 * Grupos especiais (ICMS-ST, FCP, DIFAL, benefícios) não são gerados:
 * se a loja vende produto com ST, o contador precisa revisar antes de
 * emitir em produção.
 */
@Component
public class NfceXmlBuilder {

    public record DadosEmissao(
            ConfiguracaoFiscalLoja config,
            Venda venda,
            Map<Long, ProdutoFiscal> fiscalPorProduto,
            String chaveAcesso,
            int tipoEmissao,
            String cpfDestinatario,
            String urlQrCode,
            OffsetDateTime dataEmissao) {}

    public String gerar(DadosEmissao dados) {
        ConfiguracaoFiscalLoja config = dados.config();
        Venda venda = dados.venda();
        List<ItemVenda> itens = venda.getItens().stream()
                .filter(i -> i.getStatus() == ItemVenda.StatusItem.ATIVO)
                .toList();

        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        xml.append("<NFe xmlns=\"http://www.portalfiscal.inf.br/nfe\">");
        xml.append("<infNFe Id=\"NFe").append(dados.chaveAcesso()).append("\" versao=\"4.00\">");

        appendIde(xml, dados);
        appendEmit(xml, config);
        if (dados.cpfDestinatario() != null && !dados.cpfDestinatario().isBlank()) {
            xml.append("<dest><CPF>").append(esc(dados.cpfDestinatario()))
                    .append("</CPF><indIEDest>9</indIEDest></dest>");
        }

        Totais totais = new Totais();
        int numeroItem = 1;
        for (ItemVenda item : itens) {
            ProdutoFiscal fiscal = dados.fiscalPorProduto().get(item.getProduto().getId());
            appendDet(xml, numeroItem++, item, fiscal, config, totais);
        }

        appendTotal(xml, venda, totais);
        appendPagamento(xml, venda);

        xml.append("<infAdic><infCpl>")
                .append(esc("Venda " + venda.getNumeroVenda() + " - PDV Mercado Facil"))
                .append("</infCpl></infAdic>");
        xml.append("</infNFe>");

        if (dados.urlQrCode() != null) {
            String urlChave = QrCodeNfce.urlConsulta(config.getUf(), config.getAmbiente());
            xml.append("<infNFeSupl><qrCode>").append(esc(dados.urlQrCode())).append("</qrCode>");
            if (urlChave != null) {
                xml.append("<urlChave>").append(esc(urlChave)).append("</urlChave>");
            }
            xml.append("</infNFeSupl>");
        }
        xml.append("</NFe>");
        return xml.toString();
    }

    private void appendIde(StringBuilder xml, DadosEmissao dados) {
        ConfiguracaoFiscalLoja config = dados.config();
        String chave = dados.chaveAcesso();
        xml.append("<ide>")
                .append(tag("cUF", ValidadorFiscal.codigoUf(config.getUf())))
                .append(tag("cNF", chave.substring(35, 43)))
                .append(tag("natOp", "VENDA"))
                .append(tag("mod", "65"))
                .append(tag("serie", String.valueOf(config.getSerie())))
                .append(tag("nNF", String.valueOf(Long.parseLong(chave.substring(25, 34)))))
                .append(tag("dhEmi", dados.dataEmissao()
                        .format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX"))))
                .append(tag("tpNF", "1"))
                .append(tag("idDest", "1"))
                .append(tag("cMunFG", config.getCodigoMunicipioIbge()))
                .append(tag("tpImp", "4"))
                .append(tag("tpEmis", String.valueOf(dados.tipoEmissao())))
                .append(tag("cDV", chave.substring(43)))
                .append(tag("tpAmb", String.valueOf(config.getAmbiente().getCodigo())));
        xml.append(tag("finNFe", "1"))
                .append(tag("indFinal", "1"))
                .append(tag("indPres", "1"))
                .append(tag("procEmi", "0"))
                .append(tag("verProc", "MercadoFacil-1.0"))
                .append("</ide>");
    }

    private void appendEmit(StringBuilder xml, ConfiguracaoFiscalLoja config) {
        xml.append("<emit>")
                .append(tag("CNPJ", config.getCnpj()))
                .append(tag("xNome", config.getRazaoSocial()));
        if (config.getNomeFantasia() != null && !config.getNomeFantasia().isBlank()) {
            xml.append(tag("xFant", config.getNomeFantasia()));
        }
        xml.append("<enderEmit>")
                .append(tag("xLgr", config.getLogradouro()))
                .append(tag("nro", config.getNumeroEndereco()));
        if (config.getComplemento() != null && !config.getComplemento().isBlank()) {
            xml.append(tag("xCpl", config.getComplemento()));
        }
        xml.append(tag("xBairro", config.getBairro()))
                .append(tag("cMun", config.getCodigoMunicipioIbge()))
                .append(tag("xMun", config.getMunicipio()))
                .append(tag("UF", config.getUf()))
                .append(tag("CEP", config.getCep()))
                .append(tag("cPais", "1058"))
                .append(tag("xPais", "BRASIL"));
        if (config.getTelefone() != null && !config.getTelefone().isBlank()) {
            xml.append(tag("fone", ValidadorFiscal.somenteDigitos(config.getTelefone())));
        }
        xml.append("</enderEmit>")
                .append(tag("IE", config.getInscricaoEstadual()))
                .append(tag("CRT", String.valueOf(config.getRegimeTributario().getCrt())))
                .append("</emit>");
    }

    private void appendDet(StringBuilder xml, int numeroItem, ItemVenda item,
                           ProdutoFiscal fiscal, ConfiguracaoFiscalLoja config, Totais totais) {
        BigDecimal quantidade = BigDecimal.valueOf(item.getQuantidade());
        BigDecimal valorItem = dinheiro(item.getSubtotal());
        String codigoBarras = item.getProduto().getCodigoBarras();
        String ean = codigoBarras != null && codigoBarras.matches("\\d{8}|\\d{12,14}")
                ? codigoBarras : "SEM GTIN";
        String unidade = fiscal.getUnidadeTributavel();

        xml.append("<det nItem=\"").append(numeroItem).append("\"><prod>")
                .append(tag("cProd", String.valueOf(item.getProduto().getId())))
                .append(tag("cEAN", ean))
                .append(tag("xProd", item.getProduto().getNome()))
                .append(tag("NCM", fiscal.getNcm()))
                .append(tag("CFOP", fiscal.getCfop()))
                .append(tag("uCom", unidade))
                .append(tag("qCom", quantidade.setScale(4, RoundingMode.HALF_UP).toPlainString()))
                .append(tag("vUnCom", item.getPrecoUnitario().setScale(10, RoundingMode.HALF_UP).toPlainString()))
                .append(tag("vProd", valorItem.toPlainString()))
                .append(tag("cEANTrib", ean))
                .append(tag("uTrib", unidade))
                .append(tag("qTrib", quantidade.setScale(4, RoundingMode.HALF_UP).toPlainString()))
                .append(tag("vUnTrib", item.getPrecoUnitario().setScale(10, RoundingMode.HALF_UP).toPlainString()))
                .append(tag("indTot", "1"))
                .append("</prod>");

        BigDecimal vIcms = appendIcms(xml, fiscal, config, valorItem, totais);
        BigDecimal vPis = appendPisCofins(xml, "PIS", fiscal.getCstPis(), fiscal.getAliquotaPis(), valorItem);
        BigDecimal vCofins = appendPisCofins(xml, "COFINS", fiscal.getCstCofins(), fiscal.getAliquotaCofins(), valorItem);
        totais.vPis = totais.vPis.add(vPis);
        totais.vCofins = totais.vCofins.add(vCofins);
        totais.vTotTrib = totais.vTotTrib.add(vIcms).add(vPis).add(vCofins);
        xml.append("</imposto>");

        xml.append("</det>");
    }

    private BigDecimal appendIcms(StringBuilder xml, ProdutoFiscal fiscal,
                                  ConfiguracaoFiscalLoja config, BigDecimal valorItem, Totais totais) {
        BigDecimal aliquota = fiscal.getAliquotaIcms() != null ? fiscal.getAliquotaIcms() : BigDecimal.ZERO;
        BigDecimal vIcms = dinheiro(valorItem.multiply(aliquota).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP));
        boolean tributado = aliquota.compareTo(BigDecimal.ZERO) > 0;

        xml.append("<imposto><ICMS>");
        if (config.getRegimeTributario().isSimples()) {
            String csosn = fiscal.getCsosnIcms();
            xml.append("<ICMSSN").append(csosn).append(">")
                    .append(tag("orig", fiscal.getOrigem()))
                    .append(tag("CSOSN", csosn));
            if ("900".equals(csosn) && tributado) {
                xml.append(tag("modBC", "3"))
                        .append(tag("vBC", valorItem.toPlainString()))
                        .append(tag("pICMS", aliquota.setScale(2, RoundingMode.HALF_UP).toPlainString()))
                        .append(tag("vICMS", vIcms.toPlainString()));
                totais.vBC = totais.vBC.add(valorItem);
                totais.vICMS = totais.vICMS.add(vIcms);
            }
            xml.append("</ICMSSN").append(csosn).append(">");
        } else {
            String cst = fiscal.getCstIcms();
            xml.append("<ICMS").append(cst).append(">")
                    .append(tag("orig", fiscal.getOrigem()))
                    .append(tag("CST", cst));
            if (tributado && ("00".equals(cst) || "20".equals(cst) || "90".equals(cst))) {
                xml.append(tag("modBC", "3"))
                        .append(tag("vBC", valorItem.toPlainString()))
                        .append(tag("pICMS", aliquota.setScale(2, RoundingMode.HALF_UP).toPlainString()))
                        .append(tag("vICMS", vIcms.toPlainString()));
                totais.vBC = totais.vBC.add(valorItem);
                totais.vICMS = totais.vICMS.add(vIcms);
            }
            xml.append("</ICMS").append(cst).append(">");
        }
        xml.append("</ICMS>");
        return tributado ? vIcms : BigDecimal.ZERO;
    }

    private BigDecimal appendPisCofins(StringBuilder xml, String grupo, String cst,
                                       BigDecimal aliquota, BigDecimal valorItem) {
        String cstFinal = cst != null && !cst.isBlank() ? cst : "49";
        BigDecimal aliquotaFinal = aliquota != null ? aliquota : BigDecimal.ZERO;
        BigDecimal valor = dinheiro(valorItem.multiply(aliquotaFinal)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP));
        boolean aliquotaGrupo = "01".equals(cstFinal) || "02".equals(cstFinal);

        xml.append("<").append(grupo).append(">");
        if (aliquotaGrupo) {
            xml.append("<").append(grupo).append("Aliq>")
                    .append(tag("CST", cstFinal))
                    .append(tag("vBC", valorItem.toPlainString()))
                    .append(tag("p" + grupo, aliquotaFinal.setScale(2, RoundingMode.HALF_UP).toPlainString()))
                    .append(tag("v" + grupo, valor.toPlainString()))
                    .append("</").append(grupo).append("Aliq>");
        } else if ("03".equals(cstFinal)) {
            xml.append("<").append(grupo).append("Qtde>")
                    .append(tag("CST", cstFinal))
                    .append(tag("qBCProd", "0.0000"))
                    .append(tag("vAliqProd", "0.0000"))
                    .append(tag("v" + grupo, "0.00"))
                    .append("</").append(grupo).append("Qtde>");
            valor = BigDecimal.ZERO;
        } else if (List.of("04", "05", "06", "07", "08", "09").contains(cstFinal)) {
            xml.append("<").append(grupo).append("NT>")
                    .append(tag("CST", cstFinal))
                    .append("</").append(grupo).append("NT>");
            valor = BigDecimal.ZERO;
        } else {
            xml.append("<").append(grupo).append("Outr>")
                    .append(tag("CST", cstFinal))
                    .append(tag("vBC", valorItem.toPlainString()))
                    .append(tag("p" + grupo, aliquotaFinal.setScale(2, RoundingMode.HALF_UP).toPlainString()))
                    .append(tag("v" + grupo, valor.toPlainString()))
                    .append("</").append(grupo).append("Outr>");
        }
        xml.append("</").append(grupo).append(">");
        return valor;
    }

    private void appendTotal(StringBuilder xml, Venda venda, Totais totais) {
        BigDecimal desconto = venda.getValorDesconto() != null ? venda.getValorDesconto() : BigDecimal.ZERO;
        xml.append("<total><ICMSTot>")
                .append(tag("vBC", dinheiro(totais.vBC).toPlainString()))
                .append(tag("vICMS", dinheiro(totais.vICMS).toPlainString()))
                .append(tag("vICMSDeson", "0.00"))
                .append(tag("vFCP", "0.00"))
                .append(tag("vBCST", "0.00"))
                .append(tag("vST", "0.00"))
                .append(tag("vFCPST", "0.00"))
                .append(tag("vFCPSTRet", "0.00"))
                .append(tag("vProd", dinheiro(venda.getValorSubtotal()).toPlainString()))
                .append(tag("vFrete", "0.00"))
                .append(tag("vSeg", "0.00"))
                .append(tag("vDesc", dinheiro(desconto).toPlainString()))
                .append(tag("vII", "0.00"))
                .append(tag("vIPI", "0.00"))
                .append(tag("vIPIDevol", "0.00"))
                .append(tag("vPIS", dinheiro(totais.vPis).toPlainString()))
                .append(tag("vCOFINS", dinheiro(totais.vCofins).toPlainString()))
                .append(tag("vOutro", "0.00"))
                .append(tag("vNF", dinheiro(venda.getValorTotal()).toPlainString()))
                .append(tag("vTotTrib", dinheiro(totais.vTotTrib).toPlainString()))
                .append("</ICMSTot></total>");
    }

    private void appendPagamento(StringBuilder xml, Venda venda) {
        String tPag = switch (venda.getFormaPagamento()) {
            case DINHEIRO -> "01";
            case CARTAO_CREDITO -> "03";
            case CARTAO_DEBITO -> "04";
            case PIX -> "17";
            // MISTO: o PDV ainda não guarda a divisão dos pagamentos;
            // 99 (outros) até o front registrar cada forma separada.
            case MISTO -> "99";
        };
        xml.append("<pag><detPag>")
                .append(tag("tPag", tPag))
                .append(tag("vPag", dinheiro(venda.getValorTotal()).toPlainString()))
                .append("</detPag>");
        if (venda.getValorTroco() != null && venda.getValorTroco().compareTo(BigDecimal.ZERO) > 0) {
            xml.append(tag("vTroco", dinheiro(venda.getValorTroco()).toPlainString()));
        }
        xml.append("</pag>");
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return (valor != null ? valor : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private static String tag(String nome, String valor) {
        return "<" + nome + ">" + esc(valor) + "</" + nome + ">";
    }

    static String esc(String valor) {
        if (valor == null) return "";
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }

    private static final class Totais {
        BigDecimal vBC = BigDecimal.ZERO;
        BigDecimal vICMS = BigDecimal.ZERO;
        BigDecimal vPis = BigDecimal.ZERO;
        BigDecimal vCofins = BigDecimal.ZERO;
        BigDecimal vTotTrib = BigDecimal.ZERO;
    }
}
