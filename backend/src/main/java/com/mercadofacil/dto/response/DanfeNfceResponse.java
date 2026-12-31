package com.mercadofacil.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dados estruturados do DANFE NFC-e (cupom) para o front imprimir em
 * impressora térmica (58/80mm, ESC/POS é responsabilidade do front).
 */
public record DanfeNfceResponse(
        String razaoSocial,
        String nomeFantasia,
        String cnpj,
        String inscricaoEstadual,
        String enderecoCompleto,
        String municipioUf,
        Integer serie,
        Long numero,
        String chaveAcesso,
        String chaveAcessoFormatada,
        String status,
        String ambiente,
        boolean contingencia,
        LocalDateTime emitidaEm,
        String protocoloAutorizacao,
        String cpfDestinatario,
        List<Item> itens,
        BigDecimal valorSubtotal,
        BigDecimal valorDesconto,
        BigDecimal valorTotal,
        String formaPagamento,
        BigDecimal valorRecebido,
        BigDecimal valorTroco,
        String urlQrCode,
        String urlConsulta,
        String mensagem
) {
    public record Item(
            String descricao,
            String codigoBarras,
            BigDecimal quantidade,
            String unidade,
            BigDecimal valorUnitario,
            BigDecimal valorTotal
    ) {}
}
