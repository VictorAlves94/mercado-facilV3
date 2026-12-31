package com.mercadofacil.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Configuração fiscal (NFC-e) de uma loja.
 *
 * Segredos NÃO ficam aqui: o CSC (Código de Segurança do Contribuinte),
 * o certificado A1 e a senha dele vivem só em variáveis de ambiente /
 * cofre, por loja (ver SegredosFiscais). Aqui fica apenas o identificador
 * do CSC (cscId), que não é segredo.
 */
@Entity
@Table(name = "configuracao_fiscal_loja", uniqueConstraints = {
        @UniqueConstraint(name = "uk_config_fiscal_loja", columnNames = "loja_id")
})
@Getter @Setter @Builder
@NoArgsConstructor @AllArgsConstructor
public class ConfiguracaoFiscalLoja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loja_id", nullable = false)
    private Loja loja;

    @Column(nullable = false, length = 14)
    private String cnpj;

    @Column(name = "inscricao_estadual", nullable = false, length = 20)
    private String inscricaoEstadual;

    @Column(name = "razao_social", nullable = false, length = 120)
    private String razaoSocial;

    @Column(name = "nome_fantasia", length = 120)
    private String nomeFantasia;

    // Endereço do emitente (enderEmit)
    @Column(name = "logradouro", nullable = false, length = 120)
    private String logradouro;

    @Column(name = "numero_endereco", nullable = false, length = 20)
    private String numeroEndereco;

    @Column(name = "complemento", length = 60)
    private String complemento;

    @Column(name = "bairro", nullable = false, length = 60)
    private String bairro;

    @Column(name = "codigo_municipio_ibge", nullable = false, length = 7)
    private String codigoMunicipioIbge;

    @Column(name = "municipio", nullable = false, length = 80)
    private String municipio;

    @Column(nullable = false, length = 2)
    private String uf;

    @Column(nullable = false, length = 8)
    private String cep;

    @Column(length = 20)
    private String telefone;

    @Enumerated(EnumType.STRING)
    @Column(name = "regime_tributario", nullable = false, length = 30)
    private RegimeTributario regimeTributario;

    @Column(nullable = false)
    private Integer serie = 1;

    @Column(name = "proximo_numero", nullable = false)
    private Long proximoNumero = 1L;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AmbienteFiscal ambiente = AmbienteFiscal.HOMOLOGACAO;

    // Identificador do CSC na SEFAZ (ex.: "000001"). O CSC em si é segredo
    // e fica em variável de ambiente, nunca no banco nem na API.
    @Column(name = "csc_id", length = 10)
    private String cscId;

    @Column(nullable = false)
    private boolean ativa = true;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    @PrePersist
    protected void onCreate() {
        criadoEm = LocalDateTime.now();
        if (serie == null) serie = 1;
        if (proximoNumero == null) proximoNumero = 1L;
        if (ambiente == null) ambiente = AmbienteFiscal.HOMOLOGACAO;
    }

    @PreUpdate
    protected void onUpdate() {
        atualizadoEm = LocalDateTime.now();
    }

    /** CRT do layout NF-e/NFC-e: 1 Simples, 2 Simples excesso, 3 Normal. */
    public enum RegimeTributario {
        SIMPLES_NACIONAL(1),
        SIMPLES_EXCESSO_SUBLIMITE(2),
        REGIME_NORMAL(3);

        private final int crt;
        RegimeTributario(int crt) { this.crt = crt; }
        public int getCrt() { return crt; }
        public boolean isSimples() { return crt == 1 || crt == 2; }
    }

    public enum AmbienteFiscal {
        PRODUCAO(1), HOMOLOGACAO(2);

        private final int codigo;
        AmbienteFiscal(int codigo) { this.codigo = codigo; }
        public int getCodigo() { return codigo; }
    }
}
