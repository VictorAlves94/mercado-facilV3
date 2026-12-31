package com.mercadofacil.service;

import com.mercadofacil.dto.request.CancelarNotaRequest;
import com.mercadofacil.dto.request.ConfiguracaoFiscalRequest;
import com.mercadofacil.dto.request.EmitirNfceRequest;
import com.mercadofacil.dto.request.ProdutoFiscalRequest;
import com.mercadofacil.dto.response.NotaFiscalResponse;
import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.NotaFiscal;
import com.mercadofacil.entity.Produto;
import com.mercadofacil.entity.ProdutoFiscal;
import com.mercadofacil.entity.Venda;
import com.mercadofacil.exception.BusinessException;
import com.mercadofacil.fiscal.AssinadorXml;
import com.mercadofacil.fiscal.NfceXmlBuilder;
import com.mercadofacil.fiscal.SefazClient;
import com.mercadofacil.fiscal.SefazSimuladoClient;
import com.mercadofacil.fiscal.SegredosFiscais;
import com.mercadofacil.repository.ConfiguracaoFiscalRepository;
import com.mercadofacil.repository.NotaFiscalRepository;
import com.mercadofacil.repository.ProdutoFiscalRepository;
import com.mercadofacil.repository.ProdutoRepository;
import com.mercadofacil.repository.VendaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Módulo fiscal NFC-e")
class FiscalServiceTest {

    @Mock ConfiguracaoFiscalRepository configuracaoRepository;
    @Mock ProdutoFiscalRepository produtoFiscalRepository;
    @Mock NotaFiscalRepository notaFiscalRepository;
    @Mock ProdutoRepository produtoRepository;
    @Mock VendaRepository vendaRepository;
    @Mock LojaService lojaService;
    @Mock AuditService auditService;

    private Loja loja;
    private ConfiguracaoFiscalLoja config;
    private Venda venda;
    private Produto produto;

    private FiscalService servico(AssinadorXml assinador, SefazClient sefaz) {
        return new FiscalService(configuracaoRepository, produtoFiscalRepository,
                notaFiscalRepository, produtoRepository, vendaRepository,
                lojaService, auditService, new NfceXmlBuilder(), assinador, sefaz,
                new SegredosFiscais(nome -> null));
    }

    private AssinadorXml assinadorSemCertificado() {
        return new AssinadorXml() {
            public Resultado assinar(Long lojaId, String xml) {
                return new Resultado(Status.AGUARDANDO_CERTIFICADO, xml,
                        "Aguardando certificado digital A1 da loja para assinar a nota.");
            }
            public boolean certificadoConfigurado(Long lojaId) { return false; }
        };
    }

    private AssinadorXml assinadorOk() {
        return new AssinadorXml() {
            public Resultado assinar(Long lojaId, String xml) {
                return new Resultado(Status.ASSINADO, xml + "<!--assinado-->", "ok");
            }
            public boolean certificadoConfigurado(Long lojaId) { return true; }
        };
    }

    @BeforeEach
    void preparar() {
        loja = Loja.builder().id(1L).nome("Loja Centro").codigo("CENTRO").build();
        config = ConfiguracaoFiscalLoja.builder()
                .id(1L).loja(loja).cnpj("11222333000181")
                .inscricaoEstadual("0730000100101").razaoSocial("Mercado Teste LTDA")
                .logradouro("SQS 308").numeroEndereco("Bloco A").bairro("Asa Sul")
                .codigoMunicipioIbge("5300108").municipio("Brasília").uf("DF")
                .cep("70355000")
                .regimeTributario(ConfiguracaoFiscalLoja.RegimeTributario.SIMPLES_NACIONAL)
                .serie(1).proximoNumero(7L)
                .ambiente(ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO)
                .cscId("000001").ativa(true)
                .build();
        produto = Produto.builder().id(10L).nome("Arroz 5kg").loja(loja)
                .precoCusto(new BigDecimal("15.00")).precoVenda(new BigDecimal("24.90"))
                .quantidadeEstoque(10).estoqueMinimo(2).ativo(true).build();
        com.mercadofacil.entity.ItemVenda item = com.mercadofacil.entity.ItemVenda.builder()
                .id(1L).produto(produto).quantidade(1)
                .precoUnitario(new BigDecimal("24.90")).desconto(BigDecimal.ZERO)
                .subtotal(new BigDecimal("24.90"))
                .status(com.mercadofacil.entity.ItemVenda.StatusItem.ATIVO).build();
        venda = Venda.builder().id(5L).numeroVenda("V202612310001").loja(loja)
                .formaPagamento(Venda.FormaPagamento.DINHEIRO)
                .status(Venda.StatusVenda.FINALIZADA)
                .valorSubtotal(new BigDecimal("24.90")).valorDesconto(BigDecimal.ZERO)
                .valorTotal(new BigDecimal("24.90")).valorTroco(BigDecimal.ZERO)
                .itens(List.of(item)).build();
        item.setVenda(venda);

        when(vendaRepository.findByIdWithItens(5L)).thenReturn(Optional.of(venda));
        when(configuracaoRepository.findByLojaId(1L)).thenReturn(Optional.of(config));
        when(notaFiscalRepository.findFirstByVendaIdOrderByCriadoEmDesc(5L))
                .thenReturn(Optional.empty());
        ProdutoFiscal fiscal = ProdutoFiscal.builder().id(1L).produto(produto)
                .ncm("10063021").cfop("5102").csosnIcms("102").origem("0")
                .unidadeTributavel("UN").build();
        when(produtoFiscalRepository.findByProdutoIdIn(any())).thenReturn(List.of(fiscal));
        when(notaFiscalRepository.save(any(NotaFiscal.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(configuracaoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("modo simulado autoriza marcando SIMULADO e consome o número")
    void emitirSimulado() {
        FiscalService service = servico(assinadorSemCertificado(), new SefazSimuladoClient());
        NotaFiscalResponse nota = service.emitir(5L, new EmitirNfceRequest(null, false));

        assertThat(nota.status()).isEqualTo("AUTORIZADA");
        assertThat(nota.numero()).isEqualTo(7L);
        assertThat(nota.chaveAcesso()).hasSize(44);
        assertThat(nota.mensagemRetorno()).contains("SIMULADO");
        assertThat(config.getProximoNumero()).isEqualTo(8L);
    }

    @Test
    @DisplayName("modo real sem certificado: nota fica PENDENTE, nunca autorizada")
    void emitirRealSemCertificado() {
        SefazClient real = new SefazSimuladoClient() {
            @Override public boolean simulado() { return false; }
        };
        FiscalService service = servico(assinadorSemCertificado(), real);
        NotaFiscalResponse nota = service.emitir(5L, new EmitirNfceRequest("529.982.247-25", false));

        assertThat(nota.status()).isEqualTo("PENDENTE");
        assertThat(nota.mensagemRetorno()).contains("certificado").contains("CSC");
        assertThat(nota.protocoloAutorizacao()).isNull();
    }

    @Test
    @DisplayName("rejeição da SEFAZ marca REJEITADA com a mensagem dela")
    void emitirRejeitada() {
        SefazClient rejeita = new SefazSimuladoClient() {
            @Override public boolean simulado() { return false; }
            @Override public ResultadoSefaz autorizar(ConfiguracaoFiscalLoja c, String xml) {
                return ResultadoSefaz.falha("539", "Nota duplicada na SEFAZ.", null, false);
            }
        };
        FiscalService service = servico(assinadorOk(), rejeita);
        NotaFiscalResponse nota = service.emitir(5L, new EmitirNfceRequest(null, false));
        assertThat(nota.status()).isEqualTo("REJEITADA");
        assertThat(nota.codigoRetornoSefaz()).isEqualTo("539");
    }

    @Test
    @DisplayName("contingência emite offline com tpEmis 9")
    void emitirContingencia() {
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());
        NotaFiscalResponse nota = service.emitir(5L, new EmitirNfceRequest(null, true));
        assertThat(nota.status()).isEqualTo("CONTINGENCIA");
        assertThat(nota.tipoEmissao()).isEqualTo(9);
        assertThat(nota.chaveAcesso().charAt(34)).isEqualTo('9');
    }

    @Test
    @DisplayName("produto sem dados fiscais bloqueia com o nome do produto")
    void produtoSemDadosFiscais() {
        when(produtoFiscalRepository.findByProdutoIdIn(any())).thenReturn(List.of());
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());
        assertThatThrownBy(() -> service.emitir(5L, new EmitirNfceRequest(null, false)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Arroz 5kg");
    }

    @Test
    @DisplayName("venda não finalizada não emite nota")
    void vendaNaoFinalizada() {
        venda.setStatus(Venda.StatusVenda.CANCELADA);
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());
        assertThatThrownBy(() -> service.emitir(5L, new EmitirNfceRequest(null, false)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("finalizada");
    }

    @Test
    @DisplayName("isolamento: outra loja é negada com mensagem limpa, sem 403")
    void isolamento() {
        doThrow(new AccessDeniedException(
                "Você não tem acesso a este registro, pois ele pertence a outra loja."))
                .when(lojaService).validarAcessoLoja(any(Loja.class));
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());
        assertThatThrownBy(() -> service.emitir(5L, new EmitirNfceRequest(null, false)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("outra loja")
                .hasMessageNotContaining("403");
    }

    @Test
    @DisplayName("cancelar nota autorizada no simulador marca CANCELADA")
    void cancelar() {
        NotaFiscal nota = NotaFiscal.builder().id(9L).venda(venda).loja(loja)
                .serie(1).numero(7L).chaveAcesso("5".repeat(44))
                .status(NotaFiscal.StatusNotaFiscal.AUTORIZADA)
                .ambiente(ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO)
                .tipoEmissao(1).valorTotal(new BigDecimal("24.90"))
                .protocoloAutorizacao("SIMULADO-1").build();
        when(notaFiscalRepository.findById(9L)).thenReturn(Optional.of(nota));
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());

        NotaFiscalResponse r = service.cancelar(9L,
                new CancelarNotaRequest("Cancelamento por erro de digitação do operador"));
        assertThat(r.status()).isEqualTo("CANCELADA");
        assertThat(r.protocoloCancelamento()).startsWith("SIMULADO-");
    }

    @Test
    @DisplayName("configuração com CNPJ inválido é recusada; válida não expõe segredos")
    void configuracao() {
        when(lojaService.findOrThrow(1L)).thenReturn(loja);
        FiscalService service = servico(assinadorSemCertificado(), new SefazSimuladoClient());
        ConfiguracaoFiscalRequest invalida = new ConfiguracaoFiscalRequest(
                "123", "123", "Loja LTDA", null, "Rua A", "10", null, "Centro",
                "5300108", "Brasília", "DF", "70355000", null,
                ConfiguracaoFiscalLoja.RegimeTributario.SIMPLES_NACIONAL,
                1, 1L, ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO, "000001");
        assertThatThrownBy(() -> service.salvarConfiguracao(1L, invalida))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CNPJ");

        ConfiguracaoFiscalRequest valida = new ConfiguracaoFiscalRequest(
                "11.222.333/0001-81", "0730000100101", "Mercado Teste LTDA", null,
                "SQS 308", "Bloco A", null, "Asa Sul", "5300108", "Brasília", "DF",
                "70355-000", null,
                ConfiguracaoFiscalLoja.RegimeTributario.SIMPLES_NACIONAL,
                1, 1L, ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO, "000001");
        var resposta = service.salvarConfiguracao(1L, valida);
        assertThat(resposta.cnpj()).isEqualTo("11222333000181");
        assertThat(resposta.cscConfigurado()).isFalse();
        assertThat(resposta.certificadoConfigurado()).isFalse();
        assertThat(resposta.modoSimulado()).isTrue();
    }

    @Test
    @DisplayName("produto fiscal exige CST ou CSOSN")
    void produtoFiscalExigeCstOuCsosn() {
        when(produtoRepository.findById(10L)).thenReturn(Optional.of(produto));
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());
        ProdutoFiscalRequest req = new ProdutoFiscalRequest(
                "10063021", "5102", null, null, "0",
                null, null, null, null, null, "UN");
        assertThatThrownBy(() -> service.salvarProdutoFiscal(10L, req))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CSOSN");
    }

    @Test
    @DisplayName("DANFE traz chave formatada, itens e aviso de simulado")
    void danfe() {
        NotaFiscal nota = NotaFiscal.builder().id(9L).venda(venda).loja(loja)
                .serie(1).numero(7L)
                .chaveAcesso("53261211222333000181650010000000071123456780")
                .status(NotaFiscal.StatusNotaFiscal.AUTORIZADA)
                .ambiente(ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO)
                .tipoEmissao(1).valorTotal(new BigDecimal("24.90"))
                .protocoloAutorizacao("SIMULADO-1").build();
        when(notaFiscalRepository.findById(9L)).thenReturn(Optional.of(nota));
        FiscalService service = servico(assinadorOk(), new SefazSimuladoClient());

        var danfe = service.danfe(9L);
        assertThat(danfe.chaveAcessoFormatada()).startsWith("5326 1211");
        assertThat(danfe.itens()).hasSize(1);
        assertThat(danfe.mensagem()).contains("SIMULADO");
        assertThat(danfe.valorTotal()).isEqualByComparingTo("24.90");
    }
}
