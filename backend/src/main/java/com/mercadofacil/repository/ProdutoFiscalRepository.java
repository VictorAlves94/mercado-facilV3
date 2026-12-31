package com.mercadofacil.repository;

import com.mercadofacil.entity.ProdutoFiscal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProdutoFiscalRepository extends JpaRepository<ProdutoFiscal, Long> {
    Optional<ProdutoFiscal> findByProdutoId(Long produtoId);
    List<ProdutoFiscal> findByProdutoIdIn(Collection<Long> produtoIds);
}
