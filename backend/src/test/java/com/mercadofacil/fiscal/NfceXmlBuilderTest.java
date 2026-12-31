package com.mercadofacil.fiscal;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import com.mercadofacil.entity.ItemVenda;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.Produto;
import com.mercadofacil.entity.ProdutoFiscal;
import com.mercadofacil.entity.Venda;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("XML NFC-e 4.00")
class NfceXmlBuilderTest {

    static ConfiguracaoFiscalLoja config() {
        return ConfiguracaoFiscalLoja.builder()
                .id(1L)
                .loja(Loja.builder().id(1L).nome("Loja Centro").codigo("CENTRO").build())
                .cnpj("11222333000181")
                .inscricaoEstadual("0730000100101")
                .razaoSocial("Mercado Teste LTDA")
                .nomeFantasia("Mercado Teste")
                .logradouro("SQS 308").numeroEndereco("Bloco A")
                .bairro("Asa Sul").codigoMunicipioIbge("5300108")
                .municipio("Brasília").uf("DF").cep("70355000")
                .regimeTributario(ConfiguracaoFiscalLoja.RegimeTributario.SIMPLES_NACIONAL)
                .serie(1).proximoNumero(7L)
                .ambiente(ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO)
                .cscId("000001").ativa(true)
                .build();
    }

    static Venda venda() {
        Produto produto = Produto.builder()
                .id(10L).nome("Refrigerante & Cia 2L").codigoBarras("7891234567890")
                .precoCusto(new BigDecimal("5.00")).precoVenda(new BigDecimal("9.90"))
                .quantidadeEstoque(10).estoqueMinimo(2).ativo(true)
                .build();
        ItemVenda item = ItemVenda.builder()
                .id(1L).produto(produto).quantidade(2)
                .precoUnitario(new BigDecimal("9.90"))
                .desconto(BigDecimal.ZERO).subtotal(new BigDecimal("19.80"))
                .status(ItemVenda.StatusItem.ATIVO)
                .build();
        Venda venda = Venda.builder()
                .id(5L).numeroVenda("V202612310001")
                .formaPagamento(Venda.FormaPagamento.PIX)
                .status(Venda.StatusVenda.FINALIZADA)
                .valorSubtotal(new BigDecimal("19.80"))
                .valorDesconto(BigDecimal.ZERO)
                .valorTotal(new BigDecimal("19.80"))
                .valorTroco(BigDecimal.ZERO)
                .itens(List.of(item))
                .build();
        item.setVenda(venda);
        return venda;
    }

    static ProdutoFiscal produtoFiscal() {
        return ProdutoFiscal.builder()
                .id(1L).ncm("22021000").cfop("5102").csosnIcms("102").origem("0")
                .cstPis("49").aliquotaPis(BigDecimal.ZERO)
                .cstCofins("49").aliquotaCofins(BigDecimal.ZERO)
                .unidadeTributavel("UN")
                .build();
    }

    @Test
    @DisplayName("gera ide/emit/dest/det/total/pag com impostos e escape de XML")
    void geraXmlCompleto() {
        String chave = ChaveAcessoNfce.gerar("DF", LocalDate.now(),
                "11222333000181", 1, 7L, 1, "12345678");
        String xml = new NfceXmlBuilder().gerar(new NfceXmlBuilder.DadosEmissao(
                config(), venda(), Map.of(10L, produtoFiscal()), chave, 1,
                "52998224725", "https://exemplo/qrcode?p=abc",
                OffsetDateTime.now(ZoneId.of("America/Sao_Paulo"))));

        assertThat(xml)
                .contains("<infNFe Id=\"NFe" + chave + "\" versao=\"4.00\">")
                .contains("<mod>65</mod>")
                .contains("<tpAmb>2</tpAmb>")              // homologação
                .contains("<CNPJ>11222333000181</CNPJ>")
                .contains("<CRT>1</CRT>")                  // Simples Nacional
                .contains("<CPF>52998224725</CPF>")
                .contains("<NCM>22021000</NCM>")
                .contains("<CFOP>5102</CFOP>")
                .contains("<ICMSSN102>")
                .contains("<CSOSN>102</CSOSN>")
                .contains("Refrigerante &amp; Cia 2L")     // escape
                .contains("<vNF>19.80</vNF>")
                .contains("<tPag>17</tPag>")               // Pix
                .contains("<infNFeSupl><qrCode>https://exemplo/qrcode?p=abc</qrCode>")
                .contains("</imposto></det>");
    }

    @Test
    @DisplayName("sem CPF e sem QR Code, não gera dest nem infNFeSupl")
    void semCpfSemQr() {
        String chave = ChaveAcessoNfce.gerar("DF", LocalDate.now(),
                "11222333000181", 1, 7L, 9, "12345678");
        String xml = new NfceXmlBuilder().gerar(new NfceXmlBuilder.DadosEmissao(
                config(), venda(), Map.of(10L, produtoFiscal()), chave, 9,
                null, null, OffsetDateTime.now(ZoneId.of("America/Sao_Paulo"))));

        assertThat(xml).doesNotContain("<dest>").doesNotContain("<infNFeSupl>")
                .contains("<tpEmis>9</tpEmis>");
    }
}
