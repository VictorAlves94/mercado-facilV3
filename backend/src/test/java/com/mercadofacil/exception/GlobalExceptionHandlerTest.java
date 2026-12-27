package com.mercadofacil.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private HttpServletRequest request() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/caixa/movimentacao");
        return request;
    }

    @Test
    @DisplayName("403 da sangria retorna mensagem limpa para o usuário")
    void accessDenied_comMensagemDaRegra_retornaMensagemLimpa() {
        var ex = new AccessDeniedException(
                "Você não tem autorização para esta operação. Autorização do gerente necessária.");

        var response = handler.handleAccessDenied(ex, request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message())
                .isEqualTo("Você não tem autorização para esta operação. "
                        + "Autorização do gerente necessária.");
    }

    @Test
    @DisplayName("403 sem mensagem da regra não expõe texto técnico")
    void accessDenied_semMensagem_retornaMensagemGenericaLimpa() {
        var response = handler.handleAccessDenied(
                new AccessDeniedException("Access Denied"), request());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message())
                .isEqualTo("Você não tem autorização para esta operação.");
    }
}
