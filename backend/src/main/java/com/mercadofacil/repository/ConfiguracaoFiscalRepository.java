package com.mercadofacil.repository;

import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConfiguracaoFiscalRepository extends JpaRepository<ConfiguracaoFiscalLoja, Long> {
    Optional<ConfiguracaoFiscalLoja> findByLojaId(Long lojaId);
}
