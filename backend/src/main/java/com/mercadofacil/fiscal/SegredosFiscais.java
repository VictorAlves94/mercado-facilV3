package com.mercadofacil.fiscal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Base64;
import java.util.function.Function;

/**
 * Segredos fiscais por loja, lidos só do ambiente/cofre — nunca do banco,
 * nunca do código, nunca devolvidos na API.
 *
 * Variáveis por loja (id = id da loja no sistema):
 *   FISCAL_LOJA_{id}_CSC            CSC da SEFAZ (segredo do QR Code)
 *   FISCAL_LOJA_{id}_CERT_SENHA     senha do certificado A1
 *   FISCAL_LOJA_{id}_CERT_BASE64    arquivo .pfx do certificado em base64
 *   FISCAL_LOJA_{id}_CERT_CAMINHO   caminho do .pfx no servidor (alternativa)
 */
@Component
public class SegredosFiscais {

    private final Function<String, String> fonte;

    @Autowired
    public SegredosFiscais(Environment environment) {
        this.fonte = environment::getProperty;
    }

    /** Para testes: fonte controlada, sem tocar no ambiente real. */
    public SegredosFiscais(Function<String, String> fonte) {
        this.fonte = fonte;
    }

    private String ler(Long lojaId, String sufixo) {
        String valor = fonte.apply("FISCAL_LOJA_" + lojaId + "_" + sufixo);
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    public String csc(Long lojaId) {
        return ler(lojaId, "CSC");
    }

    public boolean cscConfigurado(Long lojaId) {
        return csc(lojaId) != null;
    }

    public String senhaCertificado(Long lojaId) {
        return ler(lojaId, "CERT_SENHA");
    }

    public String caminhoCertificado(Long lojaId) {
        return ler(lojaId, "CERT_CAMINHO");
    }

    public byte[] certificadoBase64(Long lojaId) {
        String base64 = ler(lojaId, "CERT_BASE64");
        if (base64 == null) return null;
        try {
            return Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean certificadoConfigurado(Long lojaId) {
        return senhaCertificado(lojaId) != null
                && (certificadoBase64(lojaId) != null || caminhoCertificado(lojaId) != null);
    }
}
