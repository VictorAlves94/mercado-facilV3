package com.mercadofacil.service;

import com.mercadofacil.dto.response.RelatorioVendasResponse;
import com.mercadofacil.dto.response.RelatorioVendasResponse.ProdutoMaisVendido;
import com.mercadofacil.entity.Venda;
import com.mercadofacil.exception.BusinessException;
import com.mercadofacil.repository.VendaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RelatorioVendasService {

    private final VendaRepository vendaRepository;
    private final LojaService     lojaService;        // ← injetar

    public RelatorioVendasResponse gerarRelatorioPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio.isAfter(fim))
            throw new BusinessException("Data de início não pode ser posterior à data de fim.");
        if (fim.isAfter(LocalDate.now()))
            throw new BusinessException("Data de fim não pode ser uma data futura.");

        Long lojaId = lojaService.getLojaIdDoUsuario();  // ← buscar lojaId
        LocalDateTime dtInicio = inicio.atStartOfDay();
        LocalDateTime dtFim    = fim.plusDays(1).atStartOfDay();
        return buildRelatorio(inicio, fim, dtInicio, dtFim, lojaId);
    }

    public RelatorioVendasResponse gerarRelatorioHoje() {
        Long lojaId  = lojaService.getLojaIdDoUsuario();
        LocalDate hoje = LocalDate.now();
        return buildRelatorio(hoje, hoje,
                hoje.atStartOfDay(), hoje.plusDays(1).atStartOfDay(), lojaId);
    }

    public RelatorioVendasResponse gerarRelatorioSemana() {
        Long lojaId  = lojaService.getLojaIdDoUsuario();
        LocalDate hoje   = LocalDate.now();
        LocalDate inicio = hoje.minusDays(hoje.getDayOfWeek().getValue() % 7);
        return buildRelatorio(inicio, hoje,
                inicio.atStartOfDay(), hoje.plusDays(1).atStartOfDay(), lojaId);
    }

    public RelatorioVendasResponse gerarRelatorioMes() {
        Long lojaId  = lojaService.getLojaIdDoUsuario();
        LocalDate hoje   = LocalDate.now();
        LocalDate inicio = hoje.withDayOfMonth(1);
        return buildRelatorio(inicio, hoje,
                inicio.atStartOfDay(), hoje.plusDays(1).atStartOfDay(), lojaId);
    }

    // ─── Builder interno ─────────────────────────────────────────────────────

    private RelatorioVendasResponse buildRelatorio(
            LocalDate inicio, LocalDate fim,
            LocalDateTime dtInicio, LocalDateTime dtFim,
            Long lojaId) {

        BigDecimal totalVendas = vendaRepository.sumTotalNoPeriodo(dtInicio, dtFim, lojaId);
        long qtdVendas         = vendaRepository.countFinalizadasNoPeriodo(dtInicio, dtFim, lojaId);

        BigDecimal ticketMedio = qtdVendas > 0
                ? totalVendas.divide(BigDecimal.valueOf(qtdVendas), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal totalDinheiro = vendaRepository.sumTotalPorFormaPagamento(
                dtInicio, dtFim, Venda.FormaPagamento.DINHEIRO, lojaId);
        BigDecimal totalPix      = vendaRepository.sumTotalPorFormaPagamento(
                dtInicio, dtFim, Venda.FormaPagamento.PIX, lojaId);
        BigDecimal totalDebito   = vendaRepository.sumTotalPorFormaPagamento(
                dtInicio, dtFim, Venda.FormaPagamento.CARTAO_DEBITO, lojaId);
        BigDecimal totalCredito  = vendaRepository.sumTotalPorFormaPagamento(
                dtInicio, dtFim, Venda.FormaPagamento.CARTAO_CREDITO, lojaId);

        long qtdCanceladas        = vendaRepository.countCanceladasNoPeriodo(dtInicio, dtFim, lojaId);
        BigDecimal totalCancelado = vendaRepository.sumCanceladasNoPeriodo(dtInicio, dtFim, lojaId);

        List<ProdutoMaisVendido> maisVendidos = vendaRepository
                .findProdutosMaisVendidos(dtInicio, dtFim, lojaId, PageRequest.of(0, 10))
                .stream()
                .map(row -> new ProdutoMaisVendido(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        ((Number) row[2]).longValue()))
                .toList();

        return new RelatorioVendasResponse(
                inicio, fim,
                totalVendas, qtdVendas, ticketMedio,
                totalDinheiro, totalPix, totalDebito, totalCredito,
                qtdCanceladas, totalCancelado,
                maisVendidos
        );
    }
}