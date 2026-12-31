package com.mercadofacil.dto.request;

/**
 * Pedido de emissão de NFC-e para uma venda já finalizada.
 * cpfDestinatario é opcional (nota sem CPF é o comum no balcão).
 * contingencia=true emite offline (tpEmis=9) para transmitir depois.
 */
public record EmitirNfceRequest(
        String cpfDestinatario,
        Boolean contingencia
) {}
