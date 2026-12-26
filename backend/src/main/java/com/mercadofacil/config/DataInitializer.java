package com.mercadofacil.config;

import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.Usuario;
import com.mercadofacil.repository.LojaRepository;
import com.mercadofacil.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Inicialização controlada por ambiente.
 *
 * Nenhuma credencial fica no código: o primeiro administrador só é criado
 * quando APP_ADMIN_EMAIL e APP_ADMIN_PASSWORD estão definidos no ambiente.
 * As lojas de exemplo só são criadas com APP_SEED_LOJAS=true.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final LojaRepository lojaRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String adminEmail;

    @Value("${app.admin.password:}")
    private String adminPassword;

    @Value("${app.seed.lojas:false}")
    private boolean seedLojas;

    @Override
    public void run(String... args) {
        if (seedLojas && lojaRepository.count() == 0) {
            lojaRepository.save(Loja.builder()
                    .nome("Loja 1")
                    .codigo("BSB-01")
                    .ativa(true)
                    .build());

            lojaRepository.save(Loja.builder()
                    .nome("Loja 2")
                    .codigo("BSB-02")
                    .ativa(true)
                    .build());

            log.info("Lojas de exemplo criadas (APP_SEED_LOJAS=true).");
        }

        if (adminEmail == null || adminEmail.isBlank()
                || adminPassword == null || adminPassword.isBlank()) {
            log.warn("APP_ADMIN_EMAIL/APP_ADMIN_PASSWORD não definidos: "
                    + "nenhum administrador inicial será criado.");
            return;
        }

        if (adminPassword.length() < 12) {
            throw new IllegalStateException(
                    "APP_ADMIN_PASSWORD deve ter pelo menos 12 caracteres.");
        }

        if (usuarioRepository.findByEmail(adminEmail).isEmpty()) {
            Usuario admin = Usuario.builder()
                    .nome("Administrador")
                    .email(adminEmail)
                    .senha(passwordEncoder.encode(adminPassword))
                    .perfil(Usuario.Perfil.ADMIN)
                    .ativo(true)
                    .build();

            usuarioRepository.save(admin);
            log.info("Administrador inicial criado a partir do ambiente.");
        }
    }
}
