package com.mercadofacil.dto.response;

import com.mercadofacil.entity.ProdutoFiscal;

import java.math.BigDecimal;

public record ProdutoFiscalResponse(
        Long id,
        Long produtoId,
        String ncm,
        String cfop,
        String cstIcms,
        String csosnIcms,
        String origem,
        BigDecimal aliquotaIcms,
        String cstPis,
        BigDecimal aliquotaPis,
        String cstCofins,
        BigDecimal aliquotaCofins,
        String unidadeTributavel
) {
    public static ProdutoFiscalResponse from(ProdutoFiscal p) {
        return new ProdutoFiscalResponse(
                p.getId(), p.getProduto().getId(), p.getNcm(), p.getCfop(),
                p.getCstIcms(), p.getCsosnIcms(), p.getOrigem(), p.getAliquotaIcms(),
                p.getCstPis(), p.getAliquotaPis(), p.getCstCofins(), p.getAliquotaCofins(),
                p.getUnidadeTributavel());
    }
}
