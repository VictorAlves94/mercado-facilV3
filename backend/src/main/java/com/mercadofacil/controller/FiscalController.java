package com.mercadofacil.controller;

import com.mercadofacil.dto.request.CancelarNotaRequest;
import com.mercadofacil.dto.request.ConfiguracaoFiscalRequest;
import com.mercadofacil.dto.request.EmitirNfceRequest;
import com.mercadofacil.dto.request.InutilizarNumeracaoRequest;
import com.mercadofacil.dto.request.ProdutoFiscalRequest;
import com.mercadofacil.dto.response.ConfiguracaoFiscalResponse;
import com.mercadofacil.dto.response.DanfeNfceResponse;
import com.mercadofacil.dto.response.NotaFiscalResponse;
import com.mercadofacil.dto.response.ProdutoFiscalResponse;
import com.mercadofacil.service.FiscalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Módulo fiscal NFC-e.
 * Configuração e dados fiscais: ADMIN/GERENTE da própria loja.
 * Emitir/consultar/DANFE: qualquer perfil autenticado da própria loja
 * (operador emite no balcão). Cancelar/inutilizar: ADMIN/GERENTE.
 * O isolamento por loja é validado no FiscalService, não só aqui.
 */
@RestController
@RequestMapping("/api/v1/fiscal")
@RequiredArgsConstructor
public class FiscalController {

    private final FiscalService fiscalService;

    // ─── Configuração da loja ──────────────────────────────────────────────

    @GetMapping("/lojas/{lojaId}/configuracao")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<ConfiguracaoFiscalResponse> buscarConfiguracao(@PathVariable Long lojaId) {
        return ResponseEntity.ok(fiscalService.buscarConfiguracao(lojaId));
    }

    @PutMapping("/lojas/{lojaId}/configuracao")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<ConfiguracaoFiscalResponse> salvarConfiguracao(
            @PathVariable Long lojaId,
            @Valid @RequestBody ConfiguracaoFiscalRequest request) {
        return ResponseEntity.ok(fiscalService.salvarConfiguracao(lojaId, request));
    }

    @GetMapping("/lojas/{lojaId}/status-sefaz")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<Map<String, String>> statusSefaz(@PathVariable Long lojaId) {
        return ResponseEntity.ok(Map.of("mensagem", fiscalService.statusServico(lojaId)));
    }

    @PostMapping("/lojas/{lojaId}/inutilizar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<Map<String, String>> inutilizar(
            @PathVariable Long lojaId,
            @Valid @RequestBody InutilizarNumeracaoRequest request) {
        return ResponseEntity.ok(Map.of("mensagem", fiscalService.inutilizar(lojaId, request)));
    }

    // ─── Dados fiscais do produto ──────────────────────────────────────────

    @GetMapping("/produtos/{produtoId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<ProdutoFiscalResponse> buscarProdutoFiscal(@PathVariable Long produtoId) {
        return ResponseEntity.ok(fiscalService.buscarProdutoFiscal(produtoId));
    }

    @PutMapping("/produtos/{produtoId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<ProdutoFiscalResponse> salvarProdutoFiscal(
            @PathVariable Long produtoId,
            @Valid @RequestBody ProdutoFiscalRequest request) {
        return ResponseEntity.ok(fiscalService.salvarProdutoFiscal(produtoId, request));
    }

    // ─── Notas ─────────────────────────────────────────────────────────────

    @PostMapping("/vendas/{vendaId}/emitir")
    public ResponseEntity<NotaFiscalResponse> emitir(
            @PathVariable Long vendaId,
            @RequestBody(required = false) EmitirNfceRequest request) {
        return ResponseEntity.ok(fiscalService.emitir(vendaId,
                request != null ? request : new EmitirNfceRequest(null, false)));
    }

    @GetMapping("/notas")
    public ResponseEntity<List<NotaFiscalResponse>> listarNotas(
            @RequestParam(required = false) Long lojaId) {
        return ResponseEntity.ok(fiscalService.listarNotas(lojaId));
    }

    @GetMapping("/notas/{notaId}")
    public ResponseEntity<NotaFiscalResponse> buscarNota(@PathVariable Long notaId) {
        return ResponseEntity.ok(fiscalService.buscarNota(notaId));
    }

    @GetMapping(value = "/notas/{notaId}/xml", produces = MediaType.APPLICATION_XML_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<String> buscarXml(@PathVariable Long notaId) {
        return ResponseEntity.ok(fiscalService.buscarXml(notaId));
    }

    @GetMapping("/notas/{notaId}/danfe")
    public ResponseEntity<DanfeNfceResponse> danfe(@PathVariable Long notaId) {
        return ResponseEntity.ok(fiscalService.danfe(notaId));
    }

    @PostMapping("/notas/{notaId}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'GERENTE')")
    public ResponseEntity<NotaFiscalResponse> cancelar(
            @PathVariable Long notaId,
            @Valid @RequestBody CancelarNotaRequest request) {
        return ResponseEntity.ok(fiscalService.cancelar(notaId, request));
    }
}
