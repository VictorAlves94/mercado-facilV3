package com.mercadofacil.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Dados fiscais de um produto para a NFC-e (NCM, CFOP, CST/CSOSN, origem
 * e alíquotas). Entidade associada ao produto para não mexer no cadastro
 * operacional: produto sem ProdutoFiscal simplesmente ainda não está
 * pronto para emitir nota, e a emissão avisa isso com mensagem limpa.
 *
 * Quem define esses valores é o contador da loja — o sistema valida o
 * formato, não a classificação tributária.
 */
@Entity
@Table(name = "produto_fiscal", uniqueConstraints = {
        @UniqueConstraint(name = "uk_produto_fiscal_produto", columnNames = "produto_id")
})
@Getter @Setter @Builder
@NoArgsConstructor @AllArgsConstructor
public class ProdutoFiscal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false, length = 8)
    private String ncm;

    @Column(nullable = false, length = 4)
    private String cfop;

    // CST (regime normal, 2 dígitos) ou CSOSN (Simples Nacional, 3 dígitos).
    // Só um dos dois é preenchido, conforme o regime da loja.
    @Column(length = 2)
    private String cstIcms;

    @Column(length = 3)
    private String csosnIcms;

    @Column(nullable = false, length = 1)
    private String origem;

    @Column(name = "aliquota_icms", precision = 5, scale = 2)
    private BigDecimal aliquotaIcms;

    @Column(name = "cst_pis", length = 2)
    private String cstPis;

    @Column(name = "aliquota_pis", precision = 5, scale = 2)
    private BigDecimal aliquotaPis;

    @Column(name = "cst_cofins", length = 2)
    private String cstCofins;

    @Column(name = "aliquota_cofins", precision = 5, scale = 2)
    private BigDecimal aliquotaCofins;

    @Column(name = "unidade_tributavel", nullable = false, length = 6)
    private String unidadeTributavel = "UN";

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        criadoEm = LocalDateTime.now();
        if (unidadeTributavel == null || unidadeTributavel.isBlank()) {
            unidadeTributavel = "UN";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        atualizadoEm = LocalDateTime.now();
    }
}
