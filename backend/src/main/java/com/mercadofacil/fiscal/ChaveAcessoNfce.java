package com.mercadofacil.fiscal;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Chave de acesso da NFC-e: 44 dígitos
 * cUF(2) + AAMM(4) + CNPJ(14) + modelo 65(2) + série(3) + número(9)
 * + tpEmis(1) + código numérico(8) + dígito verificador(1, módulo 11).
 */
public final class ChaveAcessoNfce {

    private ChaveAcessoNfce() {}

    public static String gerar(String uf, LocalDate dataEmissao, String cnpj,
                               int serie, long numero, int tipoEmissao,
                               String codigoNumerico) {
        String base = ValidadorFiscal.codigoUf(uf)
                + dataEmissao.format(DateTimeFormatter.ofPattern("yyMM"))
                + ValidadorFiscal.somenteDigitos(cnpj)
                + "65"
                + String.format("%03d", serie)
                + String.format("%09d", numero)
                + tipoEmissao
                + codigoNumerico;
        if (base.length() != 43) {
            throw new IllegalArgumentException("Base da chave de acesso deve ter 43 dígitos.");
        }
        return base + digitoVerificador(base);
    }

    public static String gerarCodigoNumerico() {
        return String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000));
    }

    public static int digitoVerificador(String base43) {
        int soma = 0;
        int peso = 2;
        for (int i = base43.length() - 1; i >= 0; i--) {
            soma += (base43.charAt(i) - '0') * peso;
            peso = peso == 9 ? 2 : peso + 1;
        }
        int resto = soma % 11;
        return (resto == 0 || resto == 1) ? 0 : 11 - resto;
    }

    public static boolean valida(String chave) {
        if (chave == null || !chave.matches("\\d{44}")) return false;
        return digitoVerificador(chave.substring(0, 43)) == chave.charAt(43) - '0';
    }
}
