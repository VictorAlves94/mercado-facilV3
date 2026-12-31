package com.mercadofacil.repository;

import com.mercadofacil.entity.NotaFiscal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotaFiscalRepository extends JpaRepository<NotaFiscal, Long> {
    List<NotaFiscal> findByLojaIdOrderByCriadoEmDesc(Long lojaId);
    List<NotaFiscal> findAllByOrderByCriadoEmDesc();
    Optional<NotaFiscal> findFirstByVendaIdOrderByCriadoEmDesc(Long vendaId);
    boolean existsByLojaIdAndSerieAndNumero(Long lojaId, Integer serie, Long numero);
}
