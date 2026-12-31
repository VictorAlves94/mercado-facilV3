package com.mercadofacil.config;

import com.mercadofacil.fiscal.SefazClient;
import com.mercadofacil.fiscal.SefazSimuladoClient;
import com.mercadofacil.fiscal.SefazSoapClient;
import com.mercadofacil.fiscal.SegredosFiscais;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Escolhe o cliente SEFAZ pelo ambiente:
 *   FISCAL_MODO=SIMULADO (padrão) — desenvolvimento/testes, nada é enviado;
 *   FISCAL_MODO=REAL — SOAP de verdade (exige certificado A1 e CSC da loja).
 * O padrão simulado é de propósito: ninguém emite nota real sem decidir.
 */
@Configuration
public class FiscalConfig {

    @Bean
    public SefazClient sefazClient(SegredosFiscais segredos, Environment environment,
                                   @Value("${app.fiscal.modo:SIMULADO}") String modo,
                                   @Value("${app.fiscal.timeout-segundos:30}") int timeoutSegundos) {
        if ("REAL".equalsIgnoreCase(modo)) {
            return new SefazSoapClient(segredos, environment::getProperty, timeoutSegundos);
        }
        return new SefazSimuladoClient();
    }
}
