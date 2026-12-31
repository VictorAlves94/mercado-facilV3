package com.mercadofacil.fiscal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Chave de acesso NFC-e")
class ChaveAcessoNfceTest {

    @Test
    @DisplayName("gera chave de 44 dígitos com modelo 65, série, número e DV válido")
    void geraChaveValida() {
        String chave = ChaveAcessoNfce.gerar("DF", LocalDate.of(2026, 12, 31),
                "11222333000181", 1, 123L, 1, "12345678");

        assertThat(chave).hasSize(44).containsOnlyDigits();
        assertThat(chave.substring(0, 2)).isEqualTo("53");        // cUF DF
        assertThat(chave.substring(2, 6)).isEqualTo("2612");      // AAMM
        assertThat(chave.substring(6, 20)).isEqualTo("11222333000181");
        assertThat(chave.substring(20, 22)).isEqualTo("65");      // modelo NFC-e
        assertThat(chave.substring(22, 25)).isEqualTo("001");     // série
        assertThat(chave.substring(25, 34)).isEqualTo("000000123");
        assertThat(chave.charAt(34)).isEqualTo('1');              // tpEmis normal
        assertThat(ChaveAcessoNfce.valida(chave)).isTrue();
    }

    @Test
    @DisplayName("contingência offline usa tpEmis 9 na chave")
    void contingencia() {
        String chave = ChaveAcessoNfce.gerar("SP", LocalDate.of(2026, 1, 15),
                "11222333000181", 2, 1L, 9, "87654321");
        assertThat(chave.charAt(34)).isEqualTo('9');
        assertThat(ChaveAcessoNfce.valida(chave)).isTrue();
    }

    @Test
    @DisplayName("chave adulterada ou com tamanho errado é inválida")
    void chaveInvalida() {
        String chave = ChaveAcessoNfce.gerar("DF", LocalDate.now(),
                "11222333000181", 1, 1L, 1, "00000001");
        char ultimo = chave.charAt(43);
        String adulterada = chave.substring(0, 43) + (ultimo == '0' ? '1' : '0');
        assertThat(ChaveAcessoNfce.valida(adulterada)).isFalse();
        assertThat(ChaveAcessoNfce.valida("123")).isFalse();
        assertThat(ChaveAcessoNfce.valida(null)).isFalse();
    }
}
