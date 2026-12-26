package com.mercadofacil.service;

import com.mercadofacil.config.LojaContext;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.Usuario;
import com.mercadofacil.repository.LojaRepository;
import com.mercadofacil.repository.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LojaService — autorização multi-loja")
class LojaServiceTest {

    @Mock LojaRepository lojaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @InjectMocks LojaService lojaService;

    @AfterEach
    void limparContexto() {
        SecurityContextHolder.clearContext();
        LojaContext.clear();
    }

    private Usuario usuario(Usuario.Perfil perfil, Long lojaId) {
        Usuario usuario = Usuario.builder()
                .nome("Usuário Teste")
                .email("usuario@teste.local")
                .senha("hash")
                .perfil(perfil)
                .ativo(true)
                .build();
        if (lojaId != null) {
            Loja loja = new Loja();
            loja.setId(lojaId);
            usuario.setLojaAtual(loja);
        }
        org.mockito.Mockito.lenient().when(usuarioRepository.findByEmail("usuario@teste.local"))
                .thenReturn(Optional.of(usuario));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "usuario@teste.local", null, List.of()));
        return usuario;
    }

    @Test
    @DisplayName("Operador não acessa outra loja trocando o X-Loja-Id")
    void operador_naoAcessaOutraLojaPeloHeader() {
        usuario(Usuario.Perfil.OPERADOR, 1L);
        LojaContext.set(2L);

        assertThatThrownBy(() -> lojaService.getLojaIdDoUsuario())
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Gerente não acessa outra loja pelo parâmetro lojaId")
    void gerente_naoAcessaOutraLojaPeloParametro() {
        usuario(Usuario.Perfil.GERENTE, 1L);

        assertThatThrownBy(() -> lojaService.resolverLojaId(2L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Operador acessa a própria loja")
    void operador_acessaPropriaLoja() {
        usuario(Usuario.Perfil.OPERADOR, 1L);
        LojaContext.set(1L);

        assertThat(lojaService.getLojaIdDoUsuario()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Sem header, usa a loja vinculada ao usuário")
    void semHeader_usaLojaDoUsuario() {
        usuario(Usuario.Perfil.GERENTE, 3L);

        assertThat(lojaService.getLojaIdDoUsuario()).isEqualTo(3L);
    }

    @Test
    @DisplayName("Admin pode escolher a loja")
    void admin_podeEscolherLoja() {
        usuario(Usuario.Perfil.ADMIN, null);
        LojaContext.set(2L);

        assertThat(lojaService.getLojaIdDoUsuario()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Usuário sem loja vinculada é negado")
    void usuarioSemLoja_eNegado() {
        usuario(Usuario.Perfil.OPERADOR, null);

        assertThatThrownBy(() -> lojaService.resolverLojaId(null))
                .isInstanceOf(AccessDeniedException.class);
    }
}
