package com.mercadofacil.service;

import com.mercadofacil.config.LojaContext;
import com.mercadofacil.dto.request.LojaRequest;
import com.mercadofacil.dto.response.LojaResponse;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.Usuario;
import com.mercadofacil.exception.BusinessException;
import com.mercadofacil.exception.ResourceNotFoundException;
import com.mercadofacil.repository.LojaRepository;
import com.mercadofacil.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LojaService {

    private final LojaRepository    lojaRepository;
    private final UsuarioRepository usuarioRepository;

    public List<LojaResponse> listarAtivas() {
        Usuario usuario = exigirAutenticado();
        return lojaRepository.findByAtivaOrderByNomeAsc(true)
                .stream()
                .filter(loja -> podeAcessarLoja(usuario, loja.getId()))
                .map(LojaResponse::from).toList();
    }

    public List<LojaResponse> listarTodas() {
        Usuario usuario = exigirAutenticado();
        return lojaRepository.findAll().stream()
                .filter(loja -> podeAcessarLoja(usuario, loja.getId()))
                .sorted((a, b) -> a.getNome().compareToIgnoreCase(b.getNome()))
                .map(LojaResponse::from).toList();
    }

    public LojaResponse buscarPorId(Long id) {
        validarAcessoLoja(id);
        return LojaResponse.from(findOrThrow(id));
    }

    /**
     * Valida se o usuário autenticado pode acessar um registro pertencente
     * à loja informada. ADMIN acessa qualquer loja; GERENTE/OPERADOR só a
     * própria loja — inclusive chamando a API diretamente pelo ID.
     * Registro sem loja vinculada só é acessível ao ADMIN.
     */
    public void validarAcessoLoja(Long lojaIdDoRecurso) {
        Usuario usuario = exigirAutenticado();
        if (!podeAcessarLoja(usuario, lojaIdDoRecurso)) {
            throw new AccessDeniedException(
                    "Você não tem acesso a este registro, pois ele pertence a outra loja.");
        }
    }

    public void validarAcessoLoja(Loja lojaDoRecurso) {
        validarAcessoLoja(lojaDoRecurso != null ? lojaDoRecurso.getId() : null);
    }

    private boolean podeAcessarLoja(Usuario usuario, Long lojaIdDoRecurso) {
        if (usuario.getPerfil() == Usuario.Perfil.ADMIN) {
            return true;
        }
        Long lojaDoUsuario = usuario.getLojaAtual() != null
                ? usuario.getLojaAtual().getId() : null;
        return lojaDoUsuario != null && lojaDoUsuario.equals(lojaIdDoRecurso);
    }

    private Usuario exigirAutenticado() {
        Usuario usuario = usuarioAutenticado();
        if (usuario == null) {
            throw new AccessDeniedException("Usuário não autenticado.");
        }
        return usuario;
    }

    /**
     * Retorna o ID da loja da requisição atual, validando o vínculo do
     * usuário autenticado. O header X-Loja-Id nunca é aceito sozinho:
     * ADMIN pode escolher a loja; GERENTE/OPERADOR só acessam a loja
     * vinculada ao próprio usuário.
     */
    public Long getLojaIdDoUsuario() {
        return resolverLojaId(LojaContext.get());
    }

    /**
     * Resolve a loja efetiva a partir de um ID solicitado (header ou
     * parâmetro), aplicando a mesma validação de vínculo.
     * Sem ID solicitado, usa a loja do usuário; ADMIN sem loja vinculada
     * retorna null (acesso global).
     */
    public Long resolverLojaId(Long lojaIdSolicitada) {
        Usuario usuario = usuarioAutenticado();
        if (usuario == null) {
            if (lojaIdSolicitada != null) {
                throw new AccessDeniedException("Usuário não autenticado.");
            }
            return null;
        }

        Long lojaDoUsuario = usuario.getLojaAtual() != null
                ? usuario.getLojaAtual().getId() : null;

        if (usuario.getPerfil() == Usuario.Perfil.ADMIN) {
            return lojaIdSolicitada != null ? lojaIdSolicitada : lojaDoUsuario;
        }

        if (lojaDoUsuario == null) {
            throw new AccessDeniedException("Usuário sem loja vinculada.");
        }
        if (lojaIdSolicitada != null && !lojaIdSolicitada.equals(lojaDoUsuario)) {
            throw new AccessDeniedException("Sem acesso à loja solicitada.");
        }
        return lojaDoUsuario;
    }

    private Usuario usuarioAutenticado() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getName() == null
                || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        return usuarioRepository.findByEmail(auth.getName()).orElse(null);
    }

    /**
     * Retorna a entidade Loja do contexto atual.
     * null → ADMIN sem loja vinculada = acesso global.
     */
    public Loja getLojaDoUsuarioLogado() {
        Long lojaId = getLojaIdDoUsuario();
        if (lojaId == null) return null;
        return lojaRepository.findById(lojaId).orElse(null);
    }

    @Transactional
    public LojaResponse criar(LojaRequest request) {
        if (lojaRepository.existsByCodigo(request.codigo())) {
            throw new BusinessException("Já existe uma loja com o código: " + request.codigo());
        }
        Loja loja = Loja.builder()
                .nome(request.nome())
                .codigo(request.codigo().toUpperCase())
                .endereco(request.endereco())
                .telefone(request.telefone())
                .cnpj(request.cnpj())
                .ativa(true)
                .build();
        Loja salva = lojaRepository.save(loja);
        log.info("Loja criada: {} ({})", salva.getNome(), salva.getCodigo());
        return LojaResponse.from(salva);
    }

    @Transactional
    public LojaResponse atualizar(Long id, LojaRequest request) {
        Loja loja = findOrThrow(id);
        lojaRepository.findByCodigo(request.codigo())
                .filter(l -> !l.getId().equals(id))
                .ifPresent(l -> { throw new BusinessException("Código já em uso por outra loja."); });
        loja.setNome(request.nome());
        loja.setCodigo(request.codigo().toUpperCase());
        loja.setEndereco(request.endereco());
        loja.setTelefone(request.telefone());
        loja.setCnpj(request.cnpj());
        return LojaResponse.from(lojaRepository.save(loja));
    }

    @Transactional
    public void alterarStatus(Long id, boolean ativa) {
        Loja loja = findOrThrow(id);
        loja.setAtiva(ativa);
        lojaRepository.save(loja);
        log.info("Loja {} {}", loja.getNome(), ativa ? "ativada" : "desativada");
    }

    public Loja findOrThrow(Long id) {
        return lojaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Loja", id));
    }
}