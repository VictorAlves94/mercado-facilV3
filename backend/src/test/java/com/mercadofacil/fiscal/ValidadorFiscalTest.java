package com.mercadofacil.fiscal;

import com.mercadofacil.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Validações fiscais")
class ValidadorFiscalTest {

    @Test
    @DisplayName("CNPJ válido passa, inválido gera mensagem limpa")
    void cnpj() {
        assertThat(ValidadorFiscal.cnpjValido("11.222.333/0001-81")).isTrue();
        assertThat(ValidadorFiscal.exigirCnpjValido("11.222.333/0001-81"))
                .isEqualTo("11222333000181");
        assertThat(ValidadorFiscal.cnpjValido("11222333000182")).isFalse();
        assertThat(ValidadorFiscal.cnpjValido("11111111111111")).isFalse();
        assertThatThrownBy(() -> ValidadorFiscal.exigirCnpjValido("123"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CNPJ inválido");
    }

    @Test
    @DisplayName("CPF válido passa, inválido gera mensagem limpa")
    void cpf() {
        assertThat(ValidadorFiscal.cpfValido("529.982.247-25")).isTrue();
        assertThat(ValidadorFiscal.cpfValido("52998224724")).isFalse();
        assertThatThrownBy(() -> ValidadorFiscal.exigirCpfValido("00000000000"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CPF");
    }

    @Test
    @DisplayName("NCM, CFOP, CSOSN e origem validam formato")
    void formatos() {
        assertThat(ValidadorFiscal.exigirNcm("2202.10.00")).isEqualTo("22021000");
        assertThatThrownBy(() -> ValidadorFiscal.exigirNcm("2202"))
                .hasMessageContaining("NCM");
        assertThat(ValidadorFiscal.exigirCfop("5102")).isEqualTo("5102");
        assertThatThrownBy(() -> ValidadorFiscal.exigirCfop("1102"))
                .hasMessageContaining("CFOP");
        assertThat(ValidadorFiscal.exigirCsosn("102")).isEqualTo("102");
        assertThatThrownBy(() -> ValidadorFiscal.exigirCsosn("999"))
                .hasMessageContaining("CSOSN");
        assertThat(ValidadorFiscal.exigirOrigem("0")).isEqualTo("0");
        assertThatThrownBy(() -> ValidadorFiscal.exigirOrigem("9"))
                .hasMessageContaining("Origem");
    }

    @Test
    @DisplayName("município IBGE precisa pertencer à UF")
    void municipio() {
        assertThat(ValidadorFiscal.exigirCodigoMunicipio("5300108", "DF"))
                .isEqualTo("5300108");
        assertThatThrownBy(() -> ValidadorFiscal.exigirCodigoMunicipio("3550308", "DF"))
                .hasMessageContaining("município");
        assertThatThrownBy(() -> ValidadorFiscal.exigirUfValida("XX"))
                .hasMessageContaining("UF inválida");
    }

    @Test
    @DisplayName("alíquota fora de 0-100 é recusada")
    void aliquota() {
        assertThat(ValidadorFiscal.exigirAliquota(new BigDecimal("18"), "ICMS"))
                .isEqualByComparingTo("18");
        assertThat(ValidadorFiscal.exigirAliquota(null, "ICMS")).isNull();
        assertThatThrownBy(() -> ValidadorFiscal.exigirAliquota(new BigDecimal("101"), "ICMS"))
                .hasMessageContaining("ICMS");
    }
}
