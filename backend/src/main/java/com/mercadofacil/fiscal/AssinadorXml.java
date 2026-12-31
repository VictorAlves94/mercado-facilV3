package com.mercadofacil.fiscal;

/**
 * Assinatura XMLDSig da NFC-e com o certificado A1 da loja.
 * Sem certificado configurado, o resultado é {@link Status#AGUARDANDO_CERTIFICADO}
 * e o XML volta sem assinatura — a nota fica pendente, nunca é fingida
 * como assinada/autorizada.
 */
public interface AssinadorXml {

    enum Status {
        ASSINADO,
        AGUARDANDO_CERTIFICADO,
        ERRO_ASSINATURA
    }

    record Resultado(Status status, String xml, String mensagem) {
        public boolean assinado() { return status == Status.ASSINADO; }
    }

    /**
     * Assina o elemento infNFe (Id="NFe{chave}") do XML informado.
     * @param lojaId loja dona do certificado
     * @param xml    XML da NFC-e ainda sem assinatura
     */
    Resultado assinar(Long lojaId, String xml);

    boolean certificadoConfigurado(Long lojaId);
}
