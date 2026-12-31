package com.mercadofacil.service;

import com.mercadofacil.dto.request.LoginRequest;
import com.mercadofacil.dto.response.AuthResponse;
import com.mercadofacil.entity.Usuario;
import com.mercadofacil.repository.UsuarioRepository;
import com.mercadofacil.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    public AuthResponse login(LoginRequest request) {
        try {
            Authentication auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.senha()));

            Usuario usuario = (Usuario) auth.getPrincipal();
            String token = jwtService.gerarToken(usuario);

            auditService.loginRealizado(request.email()); // ← login ok

            return AuthResponse.of(token, usuario);

        } catch (org.springframework.security.authentication.BadCredentialsException e) {
            auditService.loginFalhou(request.email()); // ← senha errada
            throw e; // relança para o GlobalExceptionHandler tratar
        }
    }

    public AuthResponse me(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));
        String token = jwtService.gerarToken(usuario);
        return AuthResponse.of(token, usuario);
    }

    public void autorizar(String email, String senha, List<String> perfisPermitidos) {
        // Quem pede a autorização precisa estar logado (a loja dele é a
        // referência para conferir a loja do autorizador).
        Usuario solicitante = usuarioSolicitante();

        Usuario autorizador = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Autorização não aceita: e-mail ou senha incorretos. Tente novamente."));

        if (!passwordEncoder.matches(senha, autorizador.getSenha())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Autorização não aceita: e-mail ou senha incorretos. Tente novamente.");
        }

        if (!autorizador.isAtivo()) {
            throw new AccessDeniedException(
                    "Autorização não aceita: este usuário está desativado. Peça a autorização de outro gerente.");
        }

        // O cliente não amplia quem pode autorizar: só ADMIN/GERENTE,
        // mesmo que a requisição peça outros perfis.
        boolean perfilAceito = autorizador.getPerfil() != Usuario.Perfil.OPERADOR
                && perfisPermitidos != null
                && perfisPermitidos.contains(autorizador.getPerfil().name());
        if (!perfilAceito) {
            throw new AccessDeniedException(
                    "Autorização não aceita: apenas gerente ou administrador pode autorizar esta operação.");
        }

        // Gerente de outra loja não autoriza operação nesta loja.
        if (autorizador.getPerfil() == Usuario.Perfil.GERENTE
                && solicitante.getPerfil() != Usuario.Perfil.ADMIN
                && (autorizador.getLojaAtual() == null
                    || solicitante.getLojaAtual() == null
                    || !autorizador.getLojaAtual().getId()
                            .equals(solicitante.getLojaAtual().getId()))) {
            throw new AccessDeniedException(
                    "Autorização não aceita: este gerente não pertence a esta loja. Peça a autorização do gerente desta loja.");
        }
    }

    private Usuario usuarioSolicitante() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null
                || "anonymousUser".equals(auth.getName())) {
            throw new AccessDeniedException("Usuário não autenticado.");
        }
        return usuarioRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new AccessDeniedException("Usuário não autenticado."));
    }
}
