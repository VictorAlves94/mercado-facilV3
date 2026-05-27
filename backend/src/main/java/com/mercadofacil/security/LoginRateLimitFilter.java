package com.mercadofacil.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    private Bucket criarBucket() {
        Bandwidth limite = Bandwidth.classic(
                5,
                Refill.intervally(5, Duration.ofMinutes(15))
        );

        return Bucket.builder()
                .addLimit(limite)
                .build();
    }

    private String obterIpCliente(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");

        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }

        return request.getRemoteAddr();
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        boolean isLogin = request.getRequestURI().equals("/api/v1/auth/login")
                && request.getMethod().equalsIgnoreCase("POST");

        if (!isLogin) {
            filterChain.doFilter(request, response);
            return;
        }

        String ip = obterIpCliente(request);
        Bucket bucket = buckets.computeIfAbsent(ip, key -> criarBucket());

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType("application/json");
        response.getWriter().write("""
                {
                  "erro": "Muitas tentativas de login. Tente novamente em 15 minutos."
                }
                """);
    }
}
