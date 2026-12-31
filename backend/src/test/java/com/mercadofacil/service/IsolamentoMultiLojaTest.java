package com.mercadofacil.service;

import com.mercadofacil.config.LojaContext;
import com.mercadofacil.controller.AuditController;
import com.mercadofacil.dto.request.CancelarVendaRequest;
import com.mercadofacil.dto.request.ItemVendaRequest;
import com.mercadofacil.dto.request.VendaRequest;
import com.mercadofacil.entity.*;
import com.mercadofacil.repository.*;
import com.mercadofacil.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Isolamento multi-loja: GERENTE/OPERADOR só acessam a própria loja,
 * mesmo chamando a API diretamente pelo ID; ADMIN acessa qualquer loja.
 * Usa o LojaService real com repositórios mockados.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Isolamento multi-loja")
class IsolamentoMultiLojaTest {

    @Mock LojaRepository lojaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock ProdutoRepository produtoRepository;
    @Mock CategoriaRepository categoriaRepository;
    @Mock MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    @Mock EstoqueService estoqueService;
    @Mock AuditService auditService;
    @Mock VendaRepository vendaRepository;
    @Mock CaixaRepository caixaRepository;
    @Mock MovimentacaoCaixaRepository movimentacaoCaixaRepository;
    @Mock FiadoRepository fiadoRepository;
    @Mock LancamentoFiadoRepository lancamentoFiadoRepository;
    @Mock DespesaRepository despesaRepository;
    @Mock TipoDespesaRepository tipoDespesaRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock AuthenticationManager authenticationManager;
    @Mock JwtService jwtService;
    @Mock PasswordEncoder passwordEncoder;

    private Loja loja1;
    private Loja loja2;
    private Usuario gerenteLoja1;
    private Usuario operadorLoja1;
    private Usuario admin;

    private LojaService lojaService;
    private ProdutoService produtoService;
    private CaixaService caixaService;
    private VendaService vendaService;
    private FiadoService fiadoService;
    private FinanceiroService financeiroService;
    private RelatorioVendasService relatorioService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        loja1 = Loja.builder().id(1L).nome("Loja Um").codigo("L1").ativa(true).build();
        loja2 = Loja.builder().id(2L).nome("Loja Dois").codigo("L2").ativa(true).build();
        gerenteLoja1 = usuario(10L, "Gerente Um", "gerente1@teste.local",
                Usuario.Perfil.GERENTE, loja1, true);
        operadorLoja1 = usuario(11L, "Operador Um", "operador1@teste.local",
                Usuario.Perfil.OPERADOR, loja1, true);
        admin = usuario(1L, "Admin", "admin@teste.local",
                Usuario.Perfil.ADMIN, null, true);

        lojaService = new LojaService(lojaRepository, usuarioRepository);
        produtoService = new ProdutoService(produtoRepository, categoriaRepository,
                movimentacaoEstoqueRepository, usuarioRepository,
                estoqueService, auditService, lojaService);
        caixaService = new CaixaService(caixaRepository, vendaRepository,
                usuarioRepository, auditService, movimentacaoCaixaRepository,
                lojaService, passwordEncoder);
        vendaService = new VendaService(vendaRepository, produtoRepository,
                usuarioRepository, caixaService, estoqueService,
                auditService, lojaService, passwordEncoder);
        fiadoService = new FiadoService(fiadoRepository, lancamentoFiadoRepository,
                usuarioRepository, lojaService, auditService);
        financeiroService = new FinanceiroService(despesaRepository,
                tipoDespesaRepository, vendaRepository, fiadoRepository,
                usuarioRepository, auditService, lojaService);
        relatorioService = new RelatorioVendasService(vendaRepository, lojaService);
        authService = new AuthService(authenticationManager, usuarioRepository,
                jwtService, auditService, passwordEncoder);
    }

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
        LojaContext.clear();
    }

    private Usuario usuario(Long id, String nome, String email,
                            Usuario.Perfil perfil, Loja loja, boolean ativo) {
        return Usuario.builder().id(id).nome(nome).email(email).senha("hash")
                .perfil(perfil).lojaAtual(loja).ativo(ativo).build();
    }

    private void logarComo(Usuario usuario) {
        when(usuarioRepository.findByEmail(usuario.getEmail()))
                .thenReturn(Optional.of(usuario));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario.getEmail(), null, List.of()));
    }

    private Produto produto(Long id, Loja loja) {
        return Produto.builder().id(id).nome("Produto " + id).ativo(true)
                .quantidadeEstoque(10).estoqueMinimo(1)
                .precoCusto(new BigDecimal("5.00")).precoVenda(new BigDecimal("9.99"))
                .loja(loja).build();
    }

    private Caixa caixa(Long id, Loja loja) {
        return Caixa.builder().id(id).status(Caixa.StatusCaixa.ABERTO)
                .valorAbertura(BigDecimal.ZERO)
                .totalDinheiro(BigDecimal.ZERO).totalPix(BigDecimal.ZERO)
                .totalCartaoDebito(BigDecimal.ZERO).totalCartaoCredito(BigDecimal.ZERO)
                .totalVendas(BigDecimal.ZERO).totalSangrias(BigDecimal.ZERO)
                .totalSuprimentos(BigDecimal.ZERO)
                .loja(loja).build();
    }

    private Venda venda(Long id, Loja loja) {
        return Venda.builder().id(id).numeroVenda("V" + id)
                .caixa(caixa(50L + loja.getId(), loja)).operador(operadorLoja1)
                .formaPagamento(Venda.FormaPagamento.PIX)
                .status(Venda.StatusVenda.FINALIZADA)
                .valorSubtotal(BigDecimal.TEN).valorDesconto(BigDecimal.ZERO)
                .valorTotal(BigDecimal.TEN).itens(List.of())
                .loja(loja).build();
    }

    // ─── Produto / estoque ────────────────────────────────────────────────

    @Test
    @DisplayName("Gerente não busca produto de outra loja pelo ID")
    void produto_outraLoja_negado() {
        logarComo(gerenteLoja1);
        when(produtoRepository.findById(99L)).thenReturn(Optional.of(produto(99L, loja2)));

        assertThatThrownBy(() -> produtoService.buscarPorId(99L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("outra loja");
    }

    @Test
    @DisplayName("Gerente busca produto da própria loja e ADMIN busca de qualquer loja")
    void produto_propriaLojaEAdmin_ok() {
        when(produtoRepository.findById(1L)).thenReturn(Optional.of(produto(1L, loja1)));
        when(produtoRepository.findById(99L)).thenReturn(Optional.of(produto(99L, loja2)));

        logarComo(gerenteLoja1);
        assertThat(produtoService.buscarPorId(1L).id()).isEqualTo(1L);

        logarComo(admin);
        assertThat(produtoService.buscarPorId(99L).id()).isEqualTo(99L);
    }

    @Test
    @DisplayName("Gerente não ajusta estoque nem vê movimentações de produto de outra loja")
    void estoque_outraLoja_negado() {
        logarComo(gerenteLoja1);
        when(produtoRepository.findById(99L)).thenReturn(Optional.of(produto(99L, loja2)));

        assertThatThrownBy(() -> produtoService.listarMovimentacoes(99L, 0, 10))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> produtoService.desativar(99L))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ─── Vendas ───────────────────────────────────────────────────────────

    @Test
    @DisplayName("Gerente não busca nem cancela venda de outra loja")
    void venda_outraLoja_negado() {
        logarComo(gerenteLoja1);
        when(vendaRepository.findByIdWithItens(99L)).thenReturn(Optional.of(venda(99L, loja2)));
        when(vendaRepository.findByNumeroVenda("V99")).thenReturn(Optional.of(venda(99L, loja2)));

        assertThatThrownBy(() -> vendaService.buscarPorId(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> vendaService.buscarPorNumero("V99"))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> vendaService.cancelar(99L, new CancelarVendaRequest("teste")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("ADMIN busca venda de qualquer loja")
    void venda_admin_ok() {
        logarComo(admin);
        when(vendaRepository.findByIdWithItens(99L)).thenReturn(Optional.of(venda(99L, loja2)));

        assertThat(vendaService.buscarPorId(99L).id()).isEqualTo(99L);
    }

    @Test
    @DisplayName("Operador não vende produto de outra loja no próprio caixa")
    void registrar_produtoOutraLoja_negado() {
        logarComo(operadorLoja1);
        when(caixaRepository.findByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, 1L))
                .thenReturn(Optional.of(caixa(50L, loja1)));
        when(produtoRepository.findById(99L)).thenReturn(Optional.of(produto(99L, loja2)));

        var request = new VendaRequest(Venda.FormaPagamento.PIX,
                List.of(new ItemVendaRequest(99L, 1, BigDecimal.ZERO)),
                BigDecimal.ZERO, null);

        assertThatThrownBy(() -> vendaService.registrar(request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("outra loja");
        verify(estoqueService, never()).baixarEstoquePorVenda(any(), anyInt(), any(), any());
    }

    @Test
    @DisplayName("Gerente não lista vendas de caixa de outra loja")
    void listarPorCaixa_outraLoja_negado() {
        logarComo(gerenteLoja1);
        when(caixaRepository.findById(99L)).thenReturn(Optional.of(caixa(99L, loja2)));

        assertThatThrownBy(() -> vendaService.listarPorCaixa(99L, 0, 10))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ─── Caixa ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Gerente não busca caixa nem movimentações de outra loja; histórico é filtrado")
    void caixa_outraLoja_negado() {
        logarComo(gerenteLoja1);
        when(caixaRepository.findById(99L)).thenReturn(Optional.of(caixa(99L, loja2)));
        when(caixaRepository.findAllByLojaOrderByAbertoemDesc(1L))
                .thenReturn(List.of(caixa(50L, loja1)));

        assertThatThrownBy(() -> caixaService.buscarPorId(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> caixaService.listarMovimentacoes(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(caixaService.listarHistorico()).hasSize(1);
        verify(caixaRepository).findAllByLojaOrderByAbertoemDesc(1L);
    }

    @Test
    @DisplayName("Fechar caixa conta só as vendas daquele caixa")
    void fechar_contaSoVendasDoCaixa() {
        logarComo(operadorLoja1);
        Caixa meuCaixa = caixa(50L, loja1);
        meuCaixa.setAbertoEm(java.time.LocalDateTime.now().minusHours(1));
        when(caixaRepository.findByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, 1L))
                .thenReturn(Optional.of(meuCaixa));
        Venda minha = venda(1L, loja1);
        minha.setCaixa(meuCaixa);
        Venda outraLoja = venda(2L, loja2);
        when(vendaRepository.findFinalizadasNoPeriodo(any(), any()))
                .thenReturn(List.of(minha, outraLoja));
        when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resumo = caixaService.fechar(
                new com.mercadofacil.dto.request.FecharCaixaRequest(BigDecimal.ZERO, null));

        assertThat(resumo.quantidadeVendas()).isEqualTo(1L);
    }

    // ─── Fiado ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Gerente não acessa fiado de outra loja e listagens são filtradas")
    void fiado_outraLoja_negado() {
        logarComo(gerenteLoja1);
        Fiado meu = Fiado.builder().id(1L).nomeCliente("Cliente Um")
                .saldoDevedor(BigDecimal.ZERO).limiteCredito(BigDecimal.TEN)
                .status(Fiado.StatusFiado.ATIVO).loja(loja1).build();
        Fiado outro = Fiado.builder().id(99L).nomeCliente("Cliente Dois")
                .saldoDevedor(BigDecimal.ZERO).limiteCredito(BigDecimal.TEN)
                .status(Fiado.StatusFiado.ATIVO).loja(loja2).build();
        when(fiadoRepository.findById(99L)).thenReturn(Optional.of(outro));
        when(fiadoRepository.findAll()).thenReturn(List.of(meu, outro));
        when(fiadoRepository.findByNomeClienteContainingIgnoreCase("Cliente"))
                .thenReturn(List.of(meu, outro));

        assertThatThrownBy(() -> fiadoService.buscarPorId(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> fiadoService.bloquear(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> fiadoService.listarLancamentos(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(fiadoService.listarTodos()).hasSize(1);
        assertThat(fiadoService.buscarPorNome("Cliente")).hasSize(1);
    }

    // ─── Financeiro / despesas ────────────────────────────────────────────

    @Test
    @DisplayName("Gerente não acessa despesa de outra loja e listagens são filtradas")
    void despesa_outraLoja_negado() {
        logarComo(gerenteLoja1);
        Despesa minha = Despesa.builder().id(1L).descricao("Luz")
                .valor(BigDecimal.TEN).dataDespesa(LocalDate.now()).loja(loja1).build();
        Despesa outra = Despesa.builder().id(99L).descricao("Água")
                .valor(BigDecimal.TEN).dataDespesa(LocalDate.now()).loja(loja2).build();
        when(despesaRepository.findById(99L)).thenReturn(Optional.of(outra));
        when(despesaRepository.findByDataDespesaOrderByCriadoEmDesc(LocalDate.now()))
                .thenReturn(List.of(minha, outra));
        when(despesaRepository.findByDataDespesaBetweenOrderByDataDespesaDesc(any(), any()))
                .thenReturn(List.of(minha, outra));

        assertThatThrownBy(() -> financeiroService.buscarPorId(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> financeiroService.excluirDespesa(99L))
                .isInstanceOf(AccessDeniedException.class);
        assertThat(financeiroService.listarPorData(LocalDate.now())).hasSize(1);
        assertThat(financeiroService.listarPorPeriodo(
                LocalDate.now().minusDays(1), LocalDate.now())).hasSize(1);
    }

    // ─── Relatório de vendas ──────────────────────────────────────────────

    @Test
    @DisplayName("Relatório de vendas filtra pela loja do gerente em todas as consultas")
    void relatorio_filtraLojaDoGerente() {
        logarComo(gerenteLoja1);
        when(vendaRepository.sumTotalNoPeriodo(any(), any(), eq(1L)))
                .thenReturn(BigDecimal.ZERO);
        when(vendaRepository.countFinalizadasNoPeriodo(any(), any(), eq(1L))).thenReturn(0L);
        when(vendaRepository.sumTotalPorFormaPagamento(any(), any(), any(), eq(1L)))
                .thenReturn(BigDecimal.ZERO);
        when(vendaRepository.countCanceladasNoPeriodo(any(), any(), eq(1L))).thenReturn(0L);
        when(vendaRepository.sumCanceladasNoPeriodo(any(), any(), eq(1L)))
                .thenReturn(BigDecimal.ZERO);
        when(vendaRepository.findProdutosMaisVendidos(any(), any(), eq(1L), any(Pageable.class)))
                .thenReturn(List.of());

        relatorioService.gerarRelatorioHoje();

        verify(vendaRepository, times(4))
                .sumTotalPorFormaPagamento(any(), any(), any(), eq(1L));
        verify(vendaRepository).countCanceladasNoPeriodo(any(), any(), eq(1L));
        verify(vendaRepository).sumCanceladasNoPeriodo(any(), any(), eq(1L));
        verify(vendaRepository).findProdutosMaisVendidos(any(), any(), eq(1L), any(Pageable.class));
    }

    // ─── Auditoria ────────────────────────────────────────────────────────

    @Test
    @DisplayName("Auditoria do gerente é filtrada pela própria loja nos 4 endpoints")
    void auditoria_filtraLojaDoGerente() {
        logarComo(gerenteLoja1);
        var controller = new AuditController(auditLogRepository, lojaService);
        when(auditLogRepository.buscarComFiltros(any(), any(), any(), any(), eq(1L), any()))
                .thenReturn(new PageImpl<>(List.of()));
        when(auditLogRepository.findByEntidadeAndEntidadeIdOrderByCriadoEmDesc(
                anyString(), anyLong(), eq(1L))).thenReturn(List.of());
        when(auditLogRepository.findAcoesSuspeitasNoPeriodo(any(), any(), eq(1L)))
                .thenReturn(List.of());
        when(auditLogRepository.countCancelamentosPorUsuario(any(), any(), eq(1L)))
                .thenReturn(List.of());

        controller.listar(0, 50, null, null, null, null);
        controller.historicoEntidade("Venda", 99L);
        controller.acoesSuspeitas(null);
        controller.cancelamentosPorOperador(null);

        verify(auditLogRepository).buscarComFiltros(any(), any(), any(), any(), eq(1L), any());
        verify(auditLogRepository)
                .findByEntidadeAndEntidadeIdOrderByCriadoEmDesc("Venda", 99L, 1L);
        verify(auditLogRepository).findAcoesSuspeitasNoPeriodo(any(), any(), eq(1L));
        verify(auditLogRepository).countCancelamentosPorUsuario(any(), any(), eq(1L));
    }

    // ─── Auth /autorizar ──────────────────────────────────────────────────

    @Test
    @DisplayName("Gerente de outra loja não autoriza operação do operador")
    void autorizar_gerenteOutraLoja_negado() {
        logarComo(operadorLoja1);
        Usuario gerenteLoja2 = usuario(20L, "Gerente Dois", "gerente2@teste.local",
                Usuario.Perfil.GERENTE, loja2, true);
        when(usuarioRepository.findByEmail("gerente2@teste.local"))
                .thenReturn(Optional.of(gerenteLoja2));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        assertThatThrownBy(() -> authService.autorizar(
                "gerente2@teste.local", "senha", List.of("GERENTE", "ADMIN")))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("não pertence a esta loja");
    }

    @Test
    @DisplayName("Gerente da mesma loja autoriza; inativo e operador não autorizam")
    void autorizar_mesmaLoja_ok_inativoEOperador_negado() {
        logarComo(operadorLoja1);
        when(usuarioRepository.findByEmail("gerente1@teste.local"))
                .thenReturn(Optional.of(gerenteLoja1));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);

        assertThatCode(() -> authService.autorizar(
                "gerente1@teste.local", "senha", List.of("GERENTE", "ADMIN")))
                .doesNotThrowAnyException();

        Usuario gerenteInativo = usuario(21L, "Gerente Inativo", "inativo@teste.local",
                Usuario.Perfil.GERENTE, loja1, false);
        when(usuarioRepository.findByEmail("inativo@teste.local"))
                .thenReturn(Optional.of(gerenteInativo));
        assertThatThrownBy(() -> authService.autorizar(
                "inativo@teste.local", "senha", List.of("GERENTE")))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("desativado");

        // Cliente não amplia perfis: OPERADOR nunca autoriza, mesmo se pedido
        Usuario outroOperador = usuario(22L, "Operador Dois", "operador2@teste.local",
                Usuario.Perfil.OPERADOR, loja1, true);
        when(usuarioRepository.findByEmail("operador2@teste.local"))
                .thenReturn(Optional.of(outroOperador));
        assertThatThrownBy(() -> authService.autorizar(
                "operador2@teste.local", "senha", List.of("OPERADOR", "GERENTE", "ADMIN")))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ─── Lojas ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Gerente só lista e busca a própria loja; ADMIN vê todas")
    void lojas_gerenteSoPropria_adminTodas() {
        when(lojaRepository.findByAtivaOrderByNomeAsc(true)).thenReturn(List.of(loja1, loja2));
        when(lojaRepository.findAll()).thenReturn(List.of(loja1, loja2));
        when(lojaRepository.findById(2L)).thenReturn(Optional.of(loja2));

        logarComo(gerenteLoja1);
        assertThat(lojaService.listarAtivas()).hasSize(1);
        assertThat(lojaService.listarTodas()).hasSize(1);
        assertThatThrownBy(() -> lojaService.buscarPorId(2L))
                .isInstanceOf(AccessDeniedException.class);

        logarComo(admin);
        assertThat(lojaService.listarAtivas()).hasSize(2);
        assertThat(lojaService.listarTodas()).hasSize(2);
        assertThat(lojaService.buscarPorId(2L).id()).isEqualTo(2L);
    }
}
