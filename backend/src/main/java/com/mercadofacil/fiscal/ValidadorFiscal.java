package com.mercadofacil.fiscal;

import com.mercadofacil.exception.BusinessException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Validações de formato dos dados fiscais, com mensagens limpas para o
 * usuário. Valida formato (dígitos verificadores, tamanhos, faixas) —
 * a classificação tributária correta é responsabilidade do contador.
 */
public final class ValidadorFiscal {

    private ValidadorFiscal() {}

    /** Código IBGE da UF (cUF da chave de acesso). */
    public static final Map<String, String> CODIGO_UF = Map.ofEntries(
            Map.entry("RO", "11"), Map.entry("AC", "12"), Map.entry("AM", "13"),
            Map.entry("RR", "14"), Map.entry("PA", "15"), Map.entry("AP", "16"),
            Map.entry("TO", "17"), Map.entry("MA", "21"), Map.entry("PI", "22"),
            Map.entry("CE", "23"), Map.entry("RN", "24"), Map.entry("PB", "25"),
            Map.entry("PE", "26"), Map.entry("AL", "27"), Map.entry("SE", "28"),
            Map.entry("BA", "29"), Map.entry("MG", "31"), Map.entry("ES", "32"),
            Map.entry("RJ", "33"), Map.entry("SP", "35"), Map.entry("PR", "41"),
            Map.entry("SC", "42"), Map.entry("RS", "43"), Map.entry("MS", "50"),
            Map.entry("MT", "51"), Map.entry("GO", "52"), Map.entry("DF", "53"));

    private static final Set<String> CSOSN_VALIDOS = Set.of(
            "101", "102", "103", "201", "202", "203", "300", "400", "500", "900");

    public static String somenteDigitos(String valor) {
        return valor == null ? "" : valor.replaceAll("\\D", "");
    }

    public static String exigirCnpjValido(String cnpj) {
        String d = somenteDigitos(cnpj);
        if (!cnpjValido(d)) {
            throw new BusinessException("CNPJ inválido. Confira os 14 dígitos do CNPJ da loja.");
        }
        return d;
    }

    public static boolean cnpjValido(String cnpj) {
        String d = somenteDigitos(cnpj);
        if (d.length() != 14 || d.chars().distinct().count() == 1) return false;
        return digitoMod11(d.substring(0, 12), 5) == d.charAt(12) - '0'
                && digitoMod11(d.substring(0, 13), 6) == d.charAt(13) - '0';
    }

    public static String exigirCpfValido(String cpf) {
        String d = somenteDigitos(cpf);
        if (!cpfValido(d)) {
            throw new BusinessException("CPF do cliente inválido. Confira os 11 dígitos ou emita sem CPF.");
        }
        return d;
    }

    public static boolean cpfValido(String cpf) {
        String d = somenteDigitos(cpf);
        if (d.length() != 11 || d.chars().distinct().count() == 1) return false;
        return digitoCpf(d, 9) == d.charAt(9) - '0'
                && digitoCpf(d, 10) == d.charAt(10) - '0';
    }

    private static int digitoCpf(String d, int tamanho) {
        int soma = 0;
        for (int i = 0; i < tamanho; i++) {
            soma += (d.charAt(i) - '0') * (tamanho + 1 - i);
        }
        int resto = (soma * 10) % 11;
        return resto == 10 ? 0 : resto;
    }

    private static int digitoMod11(String base, int pesoInicial) {
        int soma = 0;
        int peso = pesoInicial;
        for (int i = 0; i < base.length(); i++) {
            soma += (base.charAt(i) - '0') * peso;
            peso = peso == 2 ? 9 : peso - 1;
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    public static String exigirUfValida(String uf) {
        String u = uf == null ? "" : uf.trim().toUpperCase();
        if (!CODIGO_UF.containsKey(u)) {
            throw new BusinessException("UF inválida: informe a sigla do estado da loja (ex.: DF, SP, GO).");
        }
        return u;
    }

    public static String codigoUf(String uf) {
        return CODIGO_UF.get(exigirUfValida(uf));
    }

    public static String exigirCodigoMunicipio(String codigo, String uf) {
        String d = somenteDigitos(codigo);
        if (d.length() != 7 || !d.startsWith(codigoUf(uf))) {
            throw new BusinessException(
                    "Código do município (IBGE) inválido: são 7 dígitos e ele precisa pertencer à UF da loja.");
        }
        return d;
    }

    public static String exigirNcm(String ncm) {
        String d = somenteDigitos(ncm);
        if (d.length() != 8) {
            throw new BusinessException("NCM inválido: informe os 8 dígitos do NCM do produto (o contador fornece).");
        }
        return d;
    }

    public static String exigirCfop(String cfop) {
        String d = somenteDigitos(cfop);
        if (d.length() != 4 || !"567".contains(d.substring(0, 1))) {
            throw new BusinessException("CFOP inválido para venda: informe os 4 dígitos (ex.: 5102 dentro do estado).");
        }
        return d;
    }

    public static String exigirCstIcms(String cst) {
        String d = somenteDigitos(cst);
        if (d.length() != 2) {
            throw new BusinessException("CST do ICMS inválido: são 2 dígitos (ex.: 00, 20, 40, 60).");
        }
        return d;
    }

    public static String exigirCsosn(String csosn) {
        String d = somenteDigitos(csosn);
        if (!CSOSN_VALIDOS.contains(d)) {
            throw new BusinessException("CSOSN inválido: use um código do Simples Nacional (ex.: 102, 500, 900).");
        }
        return d;
    }

    public static String exigirOrigem(String origem) {
        String d = somenteDigitos(origem);
        if (d.length() != 1 || Integer.parseInt(d) > 8) {
            throw new BusinessException("Origem da mercadoria inválida: informe um dígito de 0 a 8.");
        }
        return d;
    }

    public static BigDecimal exigirAliquota(BigDecimal aliquota, String nome) {
        if (aliquota == null) return null;
        if (aliquota.compareTo(BigDecimal.ZERO) < 0
                || aliquota.compareTo(new BigDecimal("100")) > 0) {
            throw new BusinessException("Alíquota de " + nome + " inválida: informe um percentual entre 0 e 100.");
        }
        return aliquota;
    }
}
