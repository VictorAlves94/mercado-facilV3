package com.mercadofacil.service;

import com.mercadofacil.dto.request.AlterarSenhaRequest;
import com.mercadofacil.dto.request.UsuarioRequest;
import com.mercadofacil.dto.response.UsuarioResponse;
import com.mercadofacil.entity.AuditLog;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.Usuario;
import com.mercadofacil.exception.BusinessException;
import com.mercadofacil.exception.ResourceNotFoundException;
import com.mercadofacil.repository.LojaRepository;
import com.mercadofacil.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder   passwordEncoder;
    private final LojaRepository    lojaRepository;
    private final AuditService auditService;

    public List<UsuarioResponse> listarTodos() {
        return usuarioRepository.findAll().stream()
                .map(UsuarioResponse::from).toList();
    }

    public UsuarioResponse buscarPorId(Long id) {
        return UsuarioResponse.from(findOrThrow(id));
    }

    @Transactional
    public UsuarioResponse criar(UsuarioRequest request) {
        // Senha obrigatória na criação
        validarSenha(request.senha(), true);

        // Gerente obrigatoriamente precisa de loja
        validarLojaParaPerfil(request.perfil(), request.lojaId());

        if (usuarioRepository.existsByEmail(request.email())) {
            throw new BusinessException("Já existe um usuário com o email: " + request.email());
        }

        Loja loja = resolverLoja(request.lojaId());

        Usuario usuario = Usuario.builder()
                .nome(request.nome())
                .email(request.email())
                .senha(passwordEncoder.encode(request.senha()))
                .perfil(request.perfil())
                .lojaAtual(loja)
                .ativo(true)
                .build();

        Usuario salvo = usuarioRepository.save(usuario);
        auditService.registrar(
                AuditLog.TipoAcao.USUARIO_CRIADO,
                "Usuario",
                salvo.getId(),
                salvo.getEmail(),
                "Usuário criado: " + salvo.getNome() + " (" + salvo.getPerfil() + ")",
                null,
                salvo.getEmail()
        );
        log.info("✅ Usuário criado: {} ({})", salvo.getNome(), salvo.getPerfil());
        return UsuarioResponse.from(salvo);
    }


    @Transactional
    public UsuarioResponse atualizar(Long id, UsuarioRequest request) {
        // Senha opcional na edição — só valida se vier preenchida
        validarSenha(request.senha(), false);

        // Gerente continua precisando de loja
        validarLojaParaPerfil(request.perfil(), request.lojaId());

        Usuario usuario = findOrThrow(id);

        String antes = usuario.getNome()
                + " | " + usuario.getEmail()
                + " | " + usuario.getPerfil();

        usuarioRepository.findByEmail(request.email())
                .filter(u -> !u.getId().equals(id))
                .ifPresent(u -> {
                    throw new BusinessException("Email já em uso por outro usuário.");
                });

        Loja loja = resolverLoja(request.lojaId());

        usuario.setNome(request.nome());
        usuario.setEmail(request.email());
        usuario.setPerfil(request.perfil());
        usuario.setLojaAtual(loja);

        if (request.senha() != null && !request.senha().isBlank()) {
            usuario.setSenha(passwordEncoder.encode(request.senha()));
        }

        Usuario salvo = usuarioRepository.save(usuario);

        String depois = salvo.getNome()
                + " | " + salvo.getEmail()
                + " | " + salvo.getPerfil();

        auditService.registrar(
                AuditLog.TipoAcao.USUARIO_EDITADO,
                "Usuario",
                salvo.getId(),
                salvo.getEmail(),
                "Usuário editado: " + salvo.getNome(),
                antes,
                depois
        );

        return UsuarioResponse.from(salvo);
    }

    @Transactional
    public void alterarSenha(AlterarSenhaRequest request) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));

        if (!passwordEncoder.matches(request.senhaAtual(), usuario.getSenha())) {
            throw new BusinessException("Senha atual incorreta.");
        }

        // Validação dupla — AlterarSenhaRequest já valida via @Pattern no DTO
        validarSenha(request.novaSenha(), true);

        usuario.setSenha(passwordEncoder.encode(request.novaSenha()));
        usuarioRepository.save(usuario);
        auditService.registrar(
                AuditLog.TipoAcao.SENHA_ALTERADA,
                "Usuario",
                usuario.getId(),
                usuario.getEmail(),
                "Senha alterada pelo usuário",
                null,
                null
        );
        log.info("🔑 Senha alterada para usuário: {}", email);
    }

    @Transactional
    public void alterarStatus(Long id, boolean ativo) {
        Usuario usuario = findOrThrow(id);

        if (!ativo && usuario.getPerfil() == Usuario.Perfil.ADMIN) {
            long totalAdmins = usuarioRepository.findAll().stream()
                    .filter(u -> u.getPerfil() == Usuario.Perfil.ADMIN && u.isAtivo()).count();
            if (totalAdmins <= 1) {
                throw new BusinessException("Não é possível desativar o único administrador do sistema.");
            }
        }

        usuario.setAtivo(ativo);
        usuarioRepository.save(usuario);
        auditService.registrar(
                AuditLog.TipoAcao.USUARIO_DESATIVADO,
                "Usuario",
                usuario.getId(),
                usuario.getEmail(),
                "Usuário " + (ativo ? "ativado" : "desativado"),
                null,
                ativo ? "ATIVO" : "INATIVO"
        );
        log.info("👤 Usuário {} {}", usuario.getEmail(), ativo ? "ativado" : "desativado");
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    /**
     * Valida a política de senha.
     * @param senha       valor da senha
     * @param obrigatoria true = lança exceção se vazia; false = ignora se vazia
     */
    private void validarSenha(String senha, boolean obrigatoria) {
        if (senha == null || senha.isBlank()) {
            if (obrigatoria) throw new BusinessException("Senha é obrigatória.");
            return;
        }
        if (senha.length() < 8) {
            throw new BusinessException("Senha deve ter no mínimo 8 caracteres.");
        }
        if (!senha.matches("^(?=.*[a-zA-Z])(?=.*\\d).+$")) {
            throw new BusinessException("Senha deve conter letras e números.");
        }
    }

    /**
     * Regra de negócio de loja por perfil:
     * - ADMIN    → não precisa de loja (visão global)
     * - GERENTE  → loja OBRIGATÓRIA (vê apenas sua loja)
     * - OPERADOR → loja opcional
     */
    private void validarLojaParaPerfil(Usuario.Perfil perfil, Long lojaId) {
        if (perfil == Usuario.Perfil.GERENTE && lojaId == null) {
            throw new BusinessException("Gerente deve ter uma loja vinculada.");
        }
    }

    private Usuario findOrThrow(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", id));
    }

    private Loja resolverLoja(Long lojaId) {
        if (lojaId == null) return null;
        return lojaRepository.findById(lojaId)
                .orElseThrow(() -> new BusinessException("Loja não encontrada: " + lojaId));
    }
}