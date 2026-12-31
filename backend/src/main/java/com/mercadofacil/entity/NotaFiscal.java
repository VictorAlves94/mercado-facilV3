package com.mercadofacil.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * NFC-e (modelo 65) ligada a uma venda e à loja que emitiu.
 * Guarda chave de acesso, XML (assinado quando houver certificado),
 * protocolo da SEFAZ e o motivo de rejeição/cancelamento.
 */
@Entity
@Table(name = "notas_fiscais", indexes = {
        @Index(name = "idx_nota_loja", columnList = "loja_id"),
        @Index(name = "idx_nota_venda", columnList = "venda_id"),
        @Index(name = "idx_nota_status", columnList = "status")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_nota_chave", columnNames = "chave_acesso")
})
@Getter @Setter @Builder
@NoArgsConstructor @AllArgsConstructor
public class NotaFiscal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venda_id", nullable = false)
    private Venda venda;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loja_id", nullable = false)
    private Loja loja;

    @Column(nullable = false)
    private Integer serie;

    @Column(nullable = false)
    private Long numero;

    @Column(name = "chave_acesso", length = 44)
    private String chaveAcesso;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusNotaFiscal status = StatusNotaFiscal.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConfiguracaoFiscalLoja.AmbienteFiscal ambiente;

    /** tpEmis: 1 normal, 9 contingência offline NFC-e. */
    @Column(name = "tipo_emissao", nullable = false)
    private Integer tipoEmissao = 1;

    @Column(name = "cpf_destinatario", length = 11)
    private String cpfDestinatario;

    @Column(name = "valor_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorTotal;

    @Column(name = "xml_nota", columnDefinition = "TEXT")
    private String xmlNota;

    @Column(name = "url_qr_code", columnDefinition = "TEXT")
    private String urlQrCode;

    @Column(name = "protocolo_autorizacao", length = 30)
    private String protocoloAutorizacao;

    @Column(name = "protocolo_cancelamento", length = 30)
    private String protocoloCancelamento;

    @Column(name = "codigo_retorno_sefaz", length = 10)
    private String codigoRetornoSefaz;

    @Column(name = "mensagem_retorno", columnDefinition = "TEXT")
    private String mensagemRetorno;

    @Column(name = "justificativa_cancelamento", columnDefinition = "TEXT")
    private String justificativaCancelamento;

    @Column(name = "emitida_em")
    private LocalDateTime emitidaEm;

    @Column(name = "autorizada_em")
    private LocalDateTime autorizadaEm;

    @Column(name = "cancelada_em")
    private LocalDateTime canceladaEm;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        criadoEm = LocalDateTime.now();
        if (status == null) status = StatusNotaFiscal.PENDENTE;
        if (tipoEmissao == null) tipoEmissao = 1;
    }

    @PreUpdate
    protected void onUpdate() {
        atualizadoEm = LocalDateTime.now();
    }

    public enum StatusNotaFiscal {
        /** Gerada, ainda não autorizada (ex.: aguardando certificado/CSC). */
        PENDENTE,
        AUTORIZADA,
        REJEITADA,
        /** Emitida offline (tpEmis=9), aguardando transmissão à SEFAZ. */
        CONTINGENCIA,
        CANCELADA
    }
}
