package com.mercadofacil.dto.response;

import com.mercadofacil.entity.NotaFiscal;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record NotaFiscalResponse(
        Long id,
        Long vendaId,
        Long lojaId,
        Integer serie,
        Long numero,
        String chaveAcesso,
        String status,
        String ambiente,
        Integer tipoEmissao,
        String cpfDestinatario,
        BigDecimal valorTotal,
        String urlQrCode,
        String protocoloAutorizacao,
        String protocoloCancelamento,
        String codigoRetornoSefaz,
        String mensagemRetorno,
        LocalDateTime emitidaEm,
        LocalDateTime autorizadaEm,
        LocalDateTime canceladaEm
) {
    public static NotaFiscalResponse from(NotaFiscal n) {
        return new NotaFiscalResponse(
                n.getId(), n.getVenda().getId(), n.getLoja().getId(), n.getSerie(),
                n.getNumero(), n.getChaveAcesso(), n.getStatus().name(),
                n.getAmbiente().name(), n.getTipoEmissao(), n.getCpfDestinatario(),
                n.getValorTotal(), n.getUrlQrCode(), n.getProtocoloAutorizacao(),
                n.getProtocoloCancelamento(), n.getCodigoRetornoSefaz(),
                n.getMensagemRetorno(), n.getEmitidaEm(), n.getAutorizadaEm(),
                n.getCanceladaEm());
    }
}
