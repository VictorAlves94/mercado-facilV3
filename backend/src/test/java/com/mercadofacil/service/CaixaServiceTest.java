package com.mercadofacil.service;

import com.mercadofacil.dto.request.AbrirCaixaRequest;
import com.mercadofacil.dto.request.FecharCaixaRequest;
import com.mercadofacil.dto.request.MovimentacaoCaixaRequest;
import com.mercadofacil.entity.MovimentacaoCaixa;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.mercadofacil.dto.response.CaixaResponse;
import com.mercadofacil.dto.response.ResumoFechamentoCaixaResponse;
import com.mercadofacil.entity.Caixa;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.Usuario;
import com.mercadofacil.entity.Venda;
import com.mercadofacil.exception.CaixaException;
import com.mercadofacil.repository.CaixaRepository;
import com.mercadofacil.repository.MovimentacaoCaixaRepository;
import com.mercadofacil.repository.UsuarioRepository;
import com.mercadofacil.repository.VendaRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CaixaService — Testes Unitários")
class CaixaServiceTest {

    @Mock CaixaRepository  caixaRepository;
    @Mock VendaRepository  vendaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock AuditService     auditService;
    @Mock LojaService      lojaService;          // ← adicionado
    @Mock
    MovimentacaoCaixaRepository movimentacaoCaixaRepository;
    @Mock PasswordEncoder passwordEncoder;
    @InjectMocks CaixaService caixaService;

    private static final Long   LOJA_ID       = 1L;
    private static final String OPERADOR_EMAIL = "op@test.com";

    private Usuario operadorMock;
    private Caixa   caixaAbertoMock;
    private Loja    lojaMock;

    @BeforeEach
    void setUp() {
        lojaMock = Loja.builder().id(LOJA_ID).nome("Loja Teste").build();

        operadorMock = Usuario.builder()
                .id(1L).nome("Operador").email(OPERADOR_EMAIL).build();

        caixaAbertoMock = Caixa.builder()
                .id(1L)
                .status(Caixa.StatusCaixa.ABERTO)
                .valorAbertura(new BigDecimal("100.00"))
                .totalDinheiro(new BigDecimal("500.00"))
                .totalPix(new BigDecimal("200.00"))
                .totalCartaoDebito(BigDecimal.ZERO)
                .totalCartaoCredito(BigDecimal.ZERO)
                .totalVendas(new BigDecimal("700.00"))
                .abertoPor(operadorMock)
                .loja(lojaMock)
                .abertoEm(LocalDateTime.now().minusHours(8))
                .build();

        // mock SecurityContext
        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn(OPERADOR_EMAIL);
        SecurityContext ctx = mock(SecurityContext.class);
        when(ctx.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(ctx);

        when(usuarioRepository.findByEmail(OPERADOR_EMAIL))
                .thenReturn(Optional.of(operadorMock));

        // lojaService sempre retorna LOJA_ID e lojaMock
        when(lojaService.getLojaIdDoUsuario()).thenReturn(LOJA_ID);
        when(lojaService.getLojaDoUsuarioLogado()).thenReturn(lojaMock);
    }

    // ─── Abrir Caixa ──────────────────────────────────────────────────────────

    @Nested @DisplayName("Abrir Caixa")
    class AbrirCaixa {

        @Test
        @DisplayName("Deve abrir caixa com saldo inicial")
        void abrir_semCaixaAberto_abreCaixaComSucesso() {
            // usa existsByStatusAndLojaId agora
            when(caixaRepository.existsByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, LOJA_ID))
                    .thenReturn(false);
            when(caixaRepository.save(any())).thenAnswer(inv -> {
                Caixa c = inv.getArgument(0);
                return Caixa.builder()
                        .id(1L).status(c.getStatus())
                        .valorAbertura(c.getValorAbertura())
                        .totalDinheiro(BigDecimal.ZERO).totalPix(BigDecimal.ZERO)
                        .totalCartaoDebito(BigDecimal.ZERO).totalCartaoCredito(BigDecimal.ZERO)
                        .totalVendas(BigDecimal.ZERO)
                        .abertoPor(operadorMock).loja(lojaMock)
                        .abertoEm(LocalDateTime.now()).build();
            });

            CaixaResponse resp = caixaService.abrir(new AbrirCaixaRequest(new BigDecimal("150.00")));

            assertThat(resp.status()).isEqualTo("ABERTO");
            assertThat(resp.valorAbertura()).isEqualByComparingTo("150.00");
            verify(caixaRepository).save(any());
        }

        @Test
        @DisplayName("Não deve abrir se já existe caixa aberto na loja")
        void abrir_comCaixaJaAberto_lancaCaixaException() {
            when(caixaRepository.existsByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, LOJA_ID))
                    .thenReturn(true);

            assertThatThrownBy(() ->
                    caixaService.abrir(new AbrirCaixaRequest(BigDecimal.ZERO)))
                    .isInstanceOf(CaixaException.class)
                    .hasMessageContaining("Já existe um caixa aberto");
        }
    }

    // ─── Fechar Caixa ─────────────────────────────────────────────────────────

    @Nested @DisplayName("Fechar Caixa")
    class FecharCaixa {

        @Test
        @DisplayName("Deve fechar caixa e calcular resumo corretamente")
        void fechar_caixaAberto_retornaResumoCompleto() {
            // usa findByStatusAndLojaId agora
            when(caixaRepository.findByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, LOJA_ID))
                    .thenReturn(Optional.of(caixaAbertoMock));
            when(vendaRepository.findFinalizadasNoPeriodo(any(), any()))
                    .thenReturn(List.of(
                            Venda.builder().id(1L).caixa(caixaAbertoMock).valorTotal(new BigDecimal("350.00")).build(),
                            Venda.builder().id(2L).caixa(caixaAbertoMock).valorTotal(new BigDecimal("350.00")).build()
                    ));
            when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            var req = new FecharCaixaRequest(new BigDecimal("600.00"), "Fechamento normal");
            ResumoFechamentoCaixaResponse resumo = caixaService.fechar(req);

            assertThat(resumo.caixa().status()).isEqualTo("FECHADO");
            assertThat(resumo.quantidadeVendas()).isEqualTo(2L);
            // esperado = abertura(100) + dinheiro(500) = 600
            assertThat(resumo.totalEsperado()).isEqualByComparingTo("600.00");
            // informado = 600, diferença = 0
            assertThat(resumo.diferenca()).isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("Deve calcular diferença negativa quando operador informa menos")
        void fechar_valorInformadoMenor_diferencaNegativa() {
            when(caixaRepository.findByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, LOJA_ID))
                    .thenReturn(Optional.of(caixaAbertoMock));
            when(vendaRepository.findFinalizadasNoPeriodo(any(), any()))
                    .thenReturn(List.of());
            when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            // esperado = 100 + 500 = 600, informado = 550 → diferença = -50
            var req = new FecharCaixaRequest(new BigDecimal("550.00"), null);
            ResumoFechamentoCaixaResponse resumo = caixaService.fechar(req);

            assertThat(resumo.diferenca()).isEqualByComparingTo("-50.00");
        }

        @Test
        @DisplayName("Não deve fechar se não há caixa aberto na loja")
        void fechar_semCaixaAberto_lancaException() {
            when(caixaRepository.findByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, LOJA_ID))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() ->
                    caixaService.fechar(new FecharCaixaRequest(BigDecimal.ZERO, null)))
                    .isInstanceOf(CaixaException.class);
        }
    }

    // ─── Sangria/Suprimento: autorização ─────────────────────────────────────

    @Nested @DisplayName("Movimentação de Caixa — Autorização")
    class MovimentacaoAutorizacao {

        private Usuario usuarioComPerfil(Usuario.Perfil perfil, String email) {
            return Usuario.builder().id(9L).nome("Usuário " + perfil)
                    .email(email).senha("hash").perfil(perfil).lojaAtual(lojaMock).build();
        }

        private void prepararCaixaAberto() {
            caixaAbertoMock.setTotalSangrias(BigDecimal.ZERO);
            caixaAbertoMock.setTotalSuprimentos(BigDecimal.ZERO);
            when(caixaRepository.findByStatusAndLojaId(Caixa.StatusCaixa.ABERTO, LOJA_ID))
                    .thenReturn(Optional.of(caixaAbertoMock));
            when(movimentacaoCaixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
            when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        }

        @Test
        @DisplayName("Operador sem autorização do gerente não consegue fazer sangria")
        void operadorSemAutorizacao_sangriaNegada() {
            operadorMock.setPerfil(Usuario.Perfil.OPERADOR);
            prepararCaixaAberto();
            var req = new MovimentacaoCaixaRequest(
                    MovimentacaoCaixa.TipoMovimentacaoCaixa.SANGRIA,
                    new BigDecimal("100.00"), "Retirada para cofre");

            assertThatThrownBy(() -> caixaService.registrarMovimentacao(req))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage("Você não tem autorização para esta operação. "
                            + "Autorização do gerente necessária.");
            verify(movimentacaoCaixaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Operador com autorização válida de gerente consegue fazer sangria")
        void operadorComAutorizacaoGerente_sangriaPermitida() {
            operadorMock.setPerfil(Usuario.Perfil.OPERADOR);
            prepararCaixaAberto();
            Usuario gerente = usuarioComPerfil(Usuario.Perfil.GERENTE, "gerente@test.com");
            when(usuarioRepository.findByEmail("gerente@test.com")).thenReturn(Optional.of(gerente));
            when(passwordEncoder.matches("senha-gerente", "hash")).thenReturn(true);

            var req = new MovimentacaoCaixaRequest(
                    MovimentacaoCaixa.TipoMovimentacaoCaixa.SANGRIA,
                    new BigDecimal("100.00"), "Retirada para cofre",
                    "gerente@test.com", "senha-gerente");

            var resp = caixaService.registrarMovimentacao(req);

            assertThat(resp.tipo()).isEqualTo("SANGRIA");
            assertThat(caixaAbertoMock.getTotalSangrias()).isEqualByComparingTo("100.00");
            verify(movimentacaoCaixaRepository).save(any());
        }

        @Test
        @DisplayName("Operador com senha de autorização errada é negado")
        void operadorSenhaAutorizacaoErrada_negado() {
            operadorMock.setPerfil(Usuario.Perfil.OPERADOR);
            prepararCaixaAberto();
            Usuario gerente = usuarioComPerfil(Usuario.Perfil.GERENTE, "gerente@test.com");
            when(usuarioRepository.findByEmail("gerente@test.com")).thenReturn(Optional.of(gerente));
            when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

            var req = new MovimentacaoCaixaRequest(
                    MovimentacaoCaixa.TipoMovimentacaoCaixa.SANGRIA,
                    new BigDecimal("100.00"), "Retirada para cofre",
                    "gerente@test.com", "errada");

            assertThatThrownBy(() -> caixaService.registrarMovimentacao(req))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessage("Autorização não aceita: e-mail ou senha do gerente "
                            + "incorretos. Tente novamente.");
            verify(movimentacaoCaixaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Gerente faz sangria sem autorização extra")
        void gerenteSemAutorizacaoExtra_sangriaPermitida() {
            operadorMock.setPerfil(Usuario.Perfil.GERENTE);
            prepararCaixaAberto();
            var req = new MovimentacaoCaixaRequest(
                    MovimentacaoCaixa.TipoMovimentacaoCaixa.SANGRIA,
                    new BigDecimal("50.00"), "Retirada para cofre");

            var resp = caixaService.registrarMovimentacao(req);

            assertThat(resp.tipo()).isEqualTo("SANGRIA");
            verify(movimentacaoCaixaRepository).save(any());
        }
    }

    // ─── Totais de Pagamento ──────────────────────────────────────────────────

    @Nested @DisplayName("Registrar e Estornar Pagamentos")
    class Pagamentos {

        @Test
        @DisplayName("Deve acumular total de dinheiro corretamente")
        void registrarPagamento_dinheiro_acumulaTotalDinheiro() {
            when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            caixaService.registrarPagamentoNoCaixa(
                    caixaAbertoMock, Venda.FormaPagamento.DINHEIRO, new BigDecimal("50.00"));

            assertThat(caixaAbertoMock.getTotalDinheiro()).isEqualByComparingTo("550.00");
            assertThat(caixaAbertoMock.getTotalVendas()).isEqualByComparingTo("750.00");
        }

        @Test
        @DisplayName("Deve acumular total de pix corretamente")
        void registrarPagamento_pix_acumulaTotalPix() {
            when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            caixaService.registrarPagamentoNoCaixa(
                    caixaAbertoMock, Venda.FormaPagamento.PIX, new BigDecimal("80.00"));

            assertThat(caixaAbertoMock.getTotalPix()).isEqualByComparingTo("280.00");
        }

        @Test
        @DisplayName("Estorno deve subtrair do total corretamente")
        void estornarPagamento_dinheiro_subtraiDoTotal() {
            when(caixaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            caixaService.estornarPagamentoNoCaixa(
                    caixaAbertoMock, Venda.FormaPagamento.DINHEIRO, new BigDecimal("100.00"));

            assertThat(caixaAbertoMock.getTotalDinheiro()).isEqualByComparingTo("400.00");
            assertThat(caixaAbertoMock.getTotalVendas()).isEqualByComparingTo("600.00");
        }
    }
}