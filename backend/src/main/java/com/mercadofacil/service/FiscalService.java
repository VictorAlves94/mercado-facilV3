package com.mercadofacil.service;

import com.mercadofacil.dto.request.CancelarNotaRequest;
import com.mercadofacil.dto.request.ConfiguracaoFiscalRequest;
import com.mercadofacil.dto.request.EmitirNfceRequest;
import com.mercadofacil.dto.request.InutilizarNumeracaoRequest;
import com.mercadofacil.dto.request.ProdutoFiscalRequest;
import com.mercadofacil.dto.response.ConfiguracaoFiscalResponse;
import com.mercadofacil.dto.response.DanfeNfceResponse;
import com.mercadofacil.dto.response.NotaFiscalResponse;
import com.mercadofacil.dto.response.ProdutoFiscalResponse;
import com.mercadofacil.entity.AuditLog.TipoAcao;
import com.mercadofacil.entity.ConfiguracaoFiscalLoja;
import com.mercadofacil.entity.ItemVenda;
import com.mercadofacil.entity.Loja;
import com.mercadofacil.entity.NotaFiscal;
import com.mercadofacil.entity.Produto;
import com.mercadofacil.entity.ProdutoFiscal;
import com.mercadofacil.entity.Venda;
import com.mercadofacil.exception.BusinessException;
import com.mercadofacil.exception.ResourceNotFoundException;
import com.mercadofacil.fiscal.AssinadorXml;
import com.mercadofacil.fiscal.ChaveAcessoNfce;
import com.mercadofacil.fiscal.NfceXmlBuilder;
import com.mercadofacil.fiscal.QrCodeNfce;
import com.mercadofacil.fiscal.SefazClient;
import com.mercadofacil.fiscal.SegredosFiscais;
import com.mercadofacil.fiscal.ValidadorFiscal;
import com.mercadofacil.repository.ConfiguracaoFiscalRepository;
import com.mercadofacil.repository.NotaFiscalRepository;
import com.mercadofacil.repository.ProdutoFiscalRepository;
import com.mercadofacil.repository.ProdutoRepository;
import com.mercadofacil.repository.VendaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Módulo fiscal NFC-e: configuração por loja, dados fiscais do produto,
 * emissão a partir de uma venda finalizada, cancelamento, inutilização
 * e dados do DANFE para impressão.
 *
 * Isolamento: toda operação valida a loja do recurso (LojaService) —
 * gerente/operador só alcançam a própria loja, ADMIN qualquer uma.
 *
 * Honestidade operacional: sem certificado A1, sem CSC ou em modo
 * simulado, a nota NÃO é dada como autorizada de verdade. Ela fica
 * PENDENTE (aguardando certificado/CSC) ou autorizada apenas no
 * simulador, com a mensagem dizendo isso.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FiscalService {

    private final ConfiguracaoFiscalRepository configuracaoRepository;
    private final ProdutoFiscalRepository produtoFiscalRepository;
    private final NotaFiscalRepository notaFiscalRepository;
    private final ProdutoRepository produtoRepository;
    private final VendaRepository vendaRepository;
    private final LojaService lojaService;
    private final AuditService auditService;
    private final NfceXmlBuilder xmlBuilder;
    private final AssinadorXml assinador;
    private final SefazClient sefazClient;
    private final SegredosFiscais segredos;

    // ─── Configuração fiscal da loja ───────────────────────────────────────

    public ConfiguracaoFiscalResponse buscarConfiguracao(Long lojaId) {
        lojaService.validarAcessoLoja(lojaId);
        ConfiguracaoFiscalLoja config = configuracaoRepository.findByLojaId(lojaId)
                .orElseThrow(() -> new BusinessException(
                        "Esta loja ainda não tem configuração fiscal. "
                                + "Cadastre CNPJ, inscrição estadual e os dados do contador para começar."));
        return respostaConfig(config);
    }

    @Transactional
    public ConfiguracaoFiscalResponse salvarConfiguracao(Long lojaId, ConfiguracaoFiscalRequest req) {
        lojaService.validarAcessoLoja(lojaId);
        Loja loja = lojaService.findOrThrow(lojaId);

        String uf = ValidadorFiscal.exigirUfValida(req.uf());
        String cep = ValidadorFiscal.somenteDigitos(req.cep());
        if (cep.length() != 8) {
            throw new BusinessException("CEP inválido: informe os 8 dígitos do CEP da loja.");
        }
        String cscId = req.cscId() == null || req.cscId().isBlank()
                ? null : ValidadorFiscal.somenteDigitos(req.cscId());
        if (cscId != null && cscId.isEmpty()) {
            throw new BusinessException("Identificador do CSC inválido: informe só os dígitos (ex.: 000001).");
        }

        ConfiguracaoFiscalLoja config = configuracaoRepository.findByLojaId(lojaId)
                .orElseGet(() -> ConfiguracaoFiscalLoja.builder().loja(loja).build());
        config.setCnpj(ValidadorFiscal.exigirCnpjValido(req.cnpj()));
        config.setInscricaoEstadual(req.inscricaoEstadual().trim());
        config.setRazaoSocial(req.razaoSocial().trim());
        config.setNomeFantasia(req.nomeFantasia());
        config.setLogradouro(req.logradouro().trim());
        config.setNumeroEndereco(req.numeroEndereco().trim());
        config.setComplemento(req.complemento());
        config.setBairro(req.bairro().trim());
        config.setCodigoMunicipioIbge(ValidadorFiscal.exigirCodigoMunicipio(req.codigoMunicipioIbge(), uf));
        config.setMunicipio(req.municipio().trim());
        config.setUf(uf);
        config.setCep(cep);
        config.setTelefone(req.telefone());
        config.setRegimeTributario(req.regimeTributario());
        if (req.serie() != null) config.setSerie(req.serie());
        if (config.getSerie() == null) config.setSerie(1);
        if (req.proximoNumero() != null) config.setProximoNumero(req.proximoNumero());
        if (config.getProximoNumero() == null) config.setProximoNumero(1L);
        if (req.ambiente() != null) config.setAmbiente(req.ambiente());
        if (config.getAmbiente() == null) {
            config.setAmbiente(ConfiguracaoFiscalLoja.AmbienteFiscal.HOMOLOGACAO);
        }
        config.setCscId(cscId);
        config.setAtiva(true);

        ConfiguracaoFiscalLoja salva = configuracaoRepository.save(config);
        auditService.registrar(TipoAcao.FISCAL_CONFIGURACAO_SALVA, "ConfiguracaoFiscalLoja",
                salva.getId(), loja.getNome(),
                "Configuração fiscal da loja " + loja.getNome() + " salva (ambiente "
                        + salva.getAmbiente() + ").",
                null, salva.getCnpj());
        return respostaConfig(salva);
    }

    private ConfiguracaoFiscalResponse respostaConfig(ConfiguracaoFiscalLoja config) {
        Long lojaId = config.getLoja().getId();
        return ConfiguracaoFiscalResponse.from(config,
                segredos.cscConfigurado(lojaId),
                segredos.certificadoConfigurado(lojaId),
                sefazClient.simulado());
    }

    // ─── Dados fiscais do produto ──────────────────────────────────────────

    public ProdutoFiscalResponse buscarProdutoFiscal(Long produtoId) {
        Produto produto = produtoOrThrow(produtoId);
        lojaService.validarAcessoLoja(produto.getLoja());
        return produtoFiscalRepository.findByProdutoId(produtoId)
                .map(ProdutoFiscalResponse::from)
                .orElseThrow(() -> new BusinessException(
                        "O produto '" + produto.getNome() + "' ainda não tem dados fiscais (NCM, CFOP etc.)."));
    }

    @Transactional
    public ProdutoFiscalResponse salvarProdutoFiscal(Long produtoId, ProdutoFiscalRequest req) {
        Produto produto = produtoOrThrow(produtoId);
        lojaService.validarAcessoLoja(produto.getLoja());

        boolean temCst = req.cstIcms() != null && !req.cstIcms().isBlank();
        boolean temCsosn = req.csosnIcms() != null && !req.csosnIcms().isBlank();
        if (!temCst && !temCsosn) {
            throw new BusinessException(
                    "Informe o CST do ICMS (regime normal) ou o CSOSN (Simples Nacional) do produto.");
        }

        ProdutoFiscal fiscal = produtoFiscalRepository.findByProdutoId(produtoId)
                .orElseGet(() -> ProdutoFiscal.builder().produto(produto).build());
        fiscal.setNcm(ValidadorFiscal.exigirNcm(req.ncm()));
        fiscal.setCfop(ValidadorFiscal.exigirCfop(req.cfop()));
        fiscal.setCstIcms(temCst ? ValidadorFiscal.exigirCstIcms(req.cstIcms()) : null);
        fiscal.setCsosnIcms(temCsosn ? ValidadorFiscal.exigirCsosn(req.csosnIcms()) : null);
        fiscal.setOrigem(ValidadorFiscal.exigirOrigem(req.origem()));
        fiscal.setAliquotaIcms(ValidadorFiscal.exigirAliquota(req.aliquotaIcms(), "ICMS"));
        fiscal.setCstPis(validarCstOpcional(req.cstPis(), "PIS"));
        fiscal.setAliquotaPis(ValidadorFiscal.exigirAliquota(req.aliquotaPis(), "PIS"));
        fiscal.setCstCofins(validarCstOpcional(req.cstCofins(), "COFINS"));
        fiscal.setAliquotaCofins(ValidadorFiscal.exigirAliquota(req.aliquotaCofins(), "COFINS"));
        fiscal.setUnidadeTributavel(req.unidadeTributavel() == null || req.unidadeTributavel().isBlank()
                ? "UN" : req.unidadeTributavel().trim().toUpperCase());

        ProdutoFiscal salvo = produtoFiscalRepository.save(fiscal);
        auditService.registrar(TipoAcao.FISCAL_PRODUTO_SALVO, "ProdutoFiscal",
                salvo.getId(), produto.getNome(),
                "Dados fiscais do produto " + produto.getNome() + " salvos (NCM " + salvo.getNcm() + ").",
                null, salvo.getNcm());
        return ProdutoFiscalResponse.from(salvo);
    }

    private String validarCstOpcional(String cst, String nome) {
        if (cst == null || cst.isBlank()) return null;
        String d = ValidadorFiscal.somenteDigitos(cst);
        if (d.length() != 2) {
            throw new BusinessException("CST do " + nome + " inválido: são 2 dígitos.");
        }
        return d;
    }

    // ─── Emissão ───────────────────────────────────────────────────────────

    @Transactional
    public NotaFiscalResponse emitir(Long vendaId, EmitirNfceRequest req) {
        Venda venda = vendaRepository.findByIdWithItens(vendaId)
                .orElseThrow(() -> new ResourceNotFoundException("Venda", vendaId));
        lojaService.validarAcessoLoja(venda.getLoja());

        if (venda.getStatus() != Venda.StatusVenda.FINALIZADA) {
            throw new BusinessException(
                    "Só dá para emitir NFC-e de venda finalizada. Esta venda está " + venda.getStatus() + ".");
        }
        Long lojaId = venda.getLoja() != null ? venda.getLoja().getId() : null;
        if (lojaId == null) {
            throw new BusinessException("Venda sem loja vinculada: não é possível emitir a nota.");
        }
        ConfiguracaoFiscalLoja config = configuracaoRepository.findByLojaId(lojaId)
                .filter(ConfiguracaoFiscalLoja::isAtiva)
                .orElseThrow(() -> new BusinessException(
                        "Esta loja ainda não tem configuração fiscal ativa. "
                                + "Cadastre os dados fiscais antes de emitir."));

        notaFiscalRepository.findFirstByVendaIdOrderByCriadoEmDesc(vendaId)
                .filter(n -> n.getStatus() == NotaFiscal.StatusNotaFiscal.AUTORIZADA
                        || n.getStatus() == NotaFiscal.StatusNotaFiscal.CONTINGENCIA)
                .ifPresent(n -> {
                    throw new BusinessException(
                            "Esta venda já tem NFC-e " + n.getStatus().name().toLowerCase()
                                    + " (número " + n.getNumero() + ").");
                });

        Map<Long, ProdutoFiscal> fiscalPorProduto = validarProdutosFiscais(venda, config);

        String cpf = req != null && req.cpfDestinatario() != null && !req.cpfDestinatario().isBlank()
                ? ValidadorFiscal.exigirCpfValido(req.cpfDestinatario()) : null;
        boolean contingencia = req != null && Boolean.TRUE.equals(req.contingencia());
        int tipoEmissao = contingencia ? 9 : 1;

        long numero = config.getProximoNumero();
        String chave = ChaveAcessoNfce.gerar(config.getUf(), LocalDate.now(), config.getCnpj(),
                config.getSerie(), numero, tipoEmissao, ChaveAcessoNfce.gerarCodigoNumerico());
        String urlQrCode = QrCodeNfce.montar(chave, config.getAmbiente(), config.getUf(),
                config.getCscId(), segredos.csc(lojaId));

        String xml = xmlBuilder.gerar(new NfceXmlBuilder.DadosEmissao(
                config, venda, fiscalPorProduto, chave, tipoEmissao, cpf, urlQrCode,
                OffsetDateTime.now(ZoneId.of("America/Sao_Paulo"))));

        NotaFiscal nota = NotaFiscal.builder()
                .venda(venda)
                .loja(venda.getLoja())
                .serie(config.getSerie())
                .numero(numero)
                .chaveAcesso(chave)
                .ambiente(config.getAmbiente())
                .tipoEmissao(tipoEmissao)
                .cpfDestinatario(cpf)
                .valorTotal(venda.getValorTotal())
                .xmlNota(xml)
                .urlQrCode(urlQrCode)
                .emitidaEm(LocalDateTime.now())
                .status(NotaFiscal.StatusNotaFiscal.PENDENTE)
                .build();

        // Número é consumido na geração da chave, mesmo se a SEFAZ recusar:
        // reaproveitar número gera duplicidade; faixa perdida se inutiliza.
        config.setProximoNumero(numero + 1);
        configuracaoRepository.save(config);

        AssinadorXml.Resultado assinatura = assinador.assinar(lojaId, xml);
        if (!assinatura.assinado() && !sefazClient.simulado()) {
            nota.setStatus(NotaFiscal.StatusNotaFiscal.PENDENTE);
            nota.setMensagemRetorno(assinatura.mensagem()
                    + (urlQrCode == null
                            ? " QR Code também pendente: falta CSC/id do CSC da loja." : ""));
            NotaFiscal salva = notaFiscalRepository.save(nota);
            auditarEmissao(salva, "pendente");
            return NotaFiscalResponse.from(salva);
        }
        if (assinatura.assinado()) {
            nota.setXmlNota(assinatura.xml());
        }

        if (contingencia) {
            // Offline: guarda a nota assinada (ou pendente de assinatura no
            // simulador) para transmitir quando a internet voltar.
            nota.setStatus(NotaFiscal.StatusNotaFiscal.CONTINGENCIA);
            nota.setMensagemRetorno("Emitida em contingência offline. "
                    + "Transmitir à SEFAZ assim que a conexão voltar.");
            NotaFiscal salva = notaFiscalRepository.save(nota);
            auditarEmissao(salva, "em contingência");
            return NotaFiscalResponse.from(salva);
        }

        SefazClient.ResultadoSefaz resultado = sefazClient.autorizar(config, nota.getXmlNota());
        nota.setCodigoRetornoSefaz(resultado.codigoRetorno());
        nota.setMensagemRetorno(resultado.mensagem()
                + (urlQrCode == null && !resultado.simulado()
                        ? " Atenção: QR Code pendente de CSC." : ""));
        if (resultado.sucesso()) {
            nota.setStatus(NotaFiscal.StatusNotaFiscal.AUTORIZADA);
            nota.setProtocoloAutorizacao(resultado.protocolo());
            nota.setAutorizadaEm(LocalDateTime.now());
        } else if ("SEM_CONEXAO".equals(resultado.codigoRetorno())) {
            nota.setStatus(NotaFiscal.StatusNotaFiscal.CONTINGENCIA);
            nota.setTipoEmissao(9);
        } else {
            nota.setStatus(NotaFiscal.StatusNotaFiscal.REJEITADA);
        }
        NotaFiscal salva = notaFiscalRepository.save(nota);
        auditarEmissao(salva, salva.getStatus().name().toLowerCase());
        return NotaFiscalResponse.from(salva);
    }

    private Map<Long, ProdutoFiscal> validarProdutosFiscais(Venda venda, ConfiguracaoFiscalLoja config) {
        List<ItemVenda> itens = venda.getItens().stream()
                .filter(i -> i.getStatus() == ItemVenda.StatusItem.ATIVO)
                .toList();
        if (itens.isEmpty()) {
            throw new BusinessException("Venda sem itens ativos: não é possível emitir a nota.");
        }
        List<Long> produtoIds = itens.stream().map(i -> i.getProduto().getId()).distinct().toList();
        Map<Long, ProdutoFiscal> porProduto = produtoFiscalRepository.findByProdutoIdIn(produtoIds)
                .stream().collect(Collectors.toMap(p -> p.getProduto().getId(), Function.identity()));

        List<String> semDados = new ArrayList<>();
        for (ItemVenda item : itens) {
            ProdutoFiscal fiscal = porProduto.get(item.getProduto().getId());
            if (fiscal == null) {
                semDados.add(item.getProduto().getNome());
                continue;
            }
            if (config.getRegimeTributario().isSimples() && fiscal.getCsosnIcms() == null) {
                throw new BusinessException("O produto '" + item.getProduto().getNome()
                        + "' não tem CSOSN cadastrado (a loja é do Simples Nacional).");
            }
            if (!config.getRegimeTributario().isSimples() && fiscal.getCstIcms() == null) {
                throw new BusinessException("O produto '" + item.getProduto().getNome()
                        + "' não tem CST de ICMS cadastrado (a loja é do regime normal).");
            }
        }
        if (!semDados.isEmpty()) {
            throw new BusinessException(
                    "Produtos sem dados fiscais (NCM/CFOP): " + String.join(", ", semDados)
                            + ". Cadastre os dados fiscais antes de emitir a nota.");
        }
        return porProduto;
    }

    private void auditarEmissao(NotaFiscal nota, String situacao) {
        auditService.registrar(TipoAcao.FISCAL_NOTA_EMITIDA, "NotaFiscal",
                nota.getId(), nota.getChaveAcesso(),
                "NFC-e nº " + nota.getNumero() + " (série " + nota.getSerie() + ") "
                        + situacao + " para a venda " + nota.getVenda().getNumeroVenda() + ".",
                null, nota.getStatus().name());
    }

    // ─── Consulta, cancelamento, inutilização, status ─────────────────────

    public List<NotaFiscalResponse> listarNotas(Long lojaIdSolicitada) {
        Long lojaId = lojaService.resolverLojaId(lojaIdSolicitada);
        List<NotaFiscal> notas = lojaId == null
                ? notaFiscalRepository.findAllByOrderByCriadoEmDesc()
                : notaFiscalRepository.findByLojaIdOrderByCriadoEmDesc(lojaId);
        return notas.stream().map(NotaFiscalResponse::from).toList();
    }

    public NotaFiscalResponse buscarNota(Long notaId) {
        return NotaFiscalResponse.from(notaOrThrowValidandoLoja(notaId));
    }

    public String buscarXml(Long notaId) {
        NotaFiscal nota = notaOrThrowValidandoLoja(notaId);
        if (nota.getXmlNota() == null) {
            throw new BusinessException("Esta nota ainda não tem XML gerado.");
        }
        return nota.getXmlNota();
    }

    @Transactional
    public NotaFiscalResponse cancelar(Long notaId, CancelarNotaRequest req) {
        NotaFiscal nota = notaOrThrowValidandoLoja(notaId);
        if (nota.getStatus() != NotaFiscal.StatusNotaFiscal.AUTORIZADA) {
            throw new BusinessException(
                    "Só dá para cancelar na SEFAZ uma nota autorizada. Esta nota está "
                            + nota.getStatus() + ".");
        }
        ConfiguracaoFiscalLoja config = configuracaoDaNota(nota);
        SefazClient.ResultadoSefaz resultado = sefazClient.cancelar(config, nota.getChaveAcesso(),
                nota.getProtocoloAutorizacao(), req.justificativa().trim(), assinador);
        nota.setCodigoRetornoSefaz(resultado.codigoRetorno());
        nota.setMensagemRetorno(resultado.mensagem());
        if (resultado.sucesso()) {
            nota.setStatus(NotaFiscal.StatusNotaFiscal.CANCELADA);
            nota.setProtocoloCancelamento(resultado.protocolo());
            nota.setJustificativaCancelamento(req.justificativa().trim());
            nota.setCanceladaEm(LocalDateTime.now());
        }
        NotaFiscal salva = notaFiscalRepository.save(nota);
        auditService.registrar(TipoAcao.FISCAL_NOTA_CANCELADA, "NotaFiscal",
                salva.getId(), salva.getChaveAcesso(),
                "Cancelamento da NFC-e nº " + salva.getNumero() + ": "
                        + (resultado.sucesso() ? "aceito" : "recusado")
                        + " — " + req.justificativa().trim(),
                NotaFiscal.StatusNotaFiscal.AUTORIZADA.name(), salva.getStatus().name());
        return NotaFiscalResponse.from(salva);
    }

    @Transactional
    public String inutilizar(Long lojaId, InutilizarNumeracaoRequest req) {
        lojaService.validarAcessoLoja(lojaId);
        if (req.numeroFinal() < req.numeroInicial()) {
            throw new BusinessException("Número final da inutilização deve ser maior ou igual ao inicial.");
        }
        ConfiguracaoFiscalLoja config = configuracaoRepository.findByLojaId(lojaId)
                .orElseThrow(() -> new BusinessException(
                        "Esta loja ainda não tem configuração fiscal."));
        SefazClient.ResultadoSefaz resultado = sefazClient.inutilizar(config,
                req.numeroInicial(), req.numeroFinal(), req.justificativa().trim(), assinador);
        auditService.registrar(TipoAcao.FISCAL_NUMERACAO_INUTILIZADA, "ConfiguracaoFiscalLoja",
                config.getId(), config.getLoja().getNome(),
                "Inutilização de numeração NFC-e " + req.numeroInicial() + " a " + req.numeroFinal()
                        + " (série " + config.getSerie() + "): "
                        + (resultado.sucesso() ? "aceita" : "recusada") + ".",
                null, resultado.codigoRetorno());
        if (!resultado.sucesso()) {
            throw new BusinessException(resultado.mensagem());
        }
        return resultado.mensagem();
    }

    public String statusServico(Long lojaId) {
        lojaService.validarAcessoLoja(lojaId);
        ConfiguracaoFiscalLoja config = configuracaoRepository.findByLojaId(lojaId)
                .orElseThrow(() -> new BusinessException(
                        "Esta loja ainda não tem configuração fiscal."));
        SefazClient.ResultadoSefaz resultado = sefazClient.statusServico(config);
        return resultado.mensagem();
    }

    // ─── DANFE (dados para o front imprimir) ───────────────────────────────

    public DanfeNfceResponse danfe(Long notaId) {
        NotaFiscal nota = notaOrThrowValidandoLoja(notaId);
        ConfiguracaoFiscalLoja config = configuracaoDaNota(nota);
        Venda venda = vendaRepository.findByIdWithItens(nota.getVenda().getId())
                .orElse(nota.getVenda());
        Map<Long, ProdutoFiscal> fiscalPorProduto = produtoFiscalRepository
                .findByProdutoIdIn(venda.getItens().stream()
                        .map(i -> i.getProduto().getId()).distinct().toList())
                .stream().collect(Collectors.toMap(p -> p.getProduto().getId(), Function.identity()));

        List<DanfeNfceResponse.Item> itens = venda.getItens().stream()
                .filter(i -> i.getStatus() == ItemVenda.StatusItem.ATIVO)
                .map(i -> new DanfeNfceResponse.Item(
                        i.getProduto().getNome(),
                        i.getProduto().getCodigoBarras(),
                        BigDecimal.valueOf(i.getQuantidade()),
                        fiscalPorProduto.containsKey(i.getProduto().getId())
                                ? fiscalPorProduto.get(i.getProduto().getId()).getUnidadeTributavel()
                                : "UN",
                        i.getPrecoUnitario(),
                        i.getSubtotal()))
                .toList();

        String endereco = config.getLogradouro() + ", " + config.getNumeroEndereco()
                + (config.getComplemento() != null ? " - " + config.getComplemento() : "")
                + " - " + config.getBairro() + " - CEP " + config.getCep();
        String mensagem = switch (nota.getStatus()) {
            case AUTORIZADA -> sefazClient.simulado()
                    ? "DOCUMENTO SIMULADO - SEM VALOR FISCAL"
                    : "Documento Auxiliar da Nota Fiscal de Consumidor Eletrônica";
            case CONTINGENCIA -> "EMITIDA EM CONTINGÊNCIA - pendente de autorização";
            case PENDENTE -> "NOTA PENDENTE - ainda não autorizada";
            case REJEITADA -> "NOTA REJEITADA PELA SEFAZ";
            case CANCELADA -> "NOTA CANCELADA";
        };

        return new DanfeNfceResponse(
                config.getRazaoSocial(), config.getNomeFantasia(), config.getCnpj(),
                config.getInscricaoEstadual(), endereco,
                config.getMunicipio() + "/" + config.getUf(),
                nota.getSerie(), nota.getNumero(), nota.getChaveAcesso(),
                formatarChave(nota.getChaveAcesso()), nota.getStatus().name(),
                nota.getAmbiente().name(),
                nota.getTipoEmissao() != null && nota.getTipoEmissao() == 9,
                nota.getEmitidaEm(), nota.getProtocoloAutorizacao(),
                nota.getCpfDestinatario(), itens,
                venda.getValorSubtotal(), venda.getValorDesconto(), venda.getValorTotal(),
                venda.getFormaPagamento().name(), venda.getValorRecebido(), venda.getValorTroco(),
                nota.getUrlQrCode(),
                QrCodeNfce.urlConsulta(config.getUf(), config.getAmbiente()),
                mensagem);
    }

    private String formatarChave(String chave) {
        if (chave == null) return null;
        return chave.replaceAll("(.{4})", "$1 ").trim();
    }

    // ─── Helpers ───────────────────────────────────────────────────────────

    private Produto produtoOrThrow(Long produtoId) {
        return produtoRepository.findById(produtoId)
                .orElseThrow(() -> new ResourceNotFoundException("Produto", produtoId));
    }

    private NotaFiscal notaOrThrowValidandoLoja(Long notaId) {
        NotaFiscal nota = notaFiscalRepository.findById(notaId)
                .orElseThrow(() -> new ResourceNotFoundException("NotaFiscal", notaId));
        lojaService.validarAcessoLoja(nota.getLoja());
        return nota;
    }

    private ConfiguracaoFiscalLoja configuracaoDaNota(NotaFiscal nota) {
        return configuracaoRepository.findByLojaId(nota.getLoja().getId())
                .orElseThrow(() -> new BusinessException(
                        "Configuração fiscal da loja não encontrada."));
    }
}
