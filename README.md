<div align="center">

# 🏪 CaixaBsb G.F. — Mercado Fácil

### API REST de gestão para pequenos mercados e distribuidoras

Ponto de venda (PDV), caixa, estoque, fiado e financeiro em um back-end
Java com Spring Boot, pensado para a rotina real de um mercadinho:
vender rápido, fechar o caixa sem dor de cabeça e saber para onde o
dinheiro foi.

[![Backend CI](https://github.com/VictorAlves94/mercado-facilV3/actions/workflows/backend-ci.yml/badge.svg?branch=master)](https://github.com/VictorAlves94/mercado-facilV3/actions/workflows/backend-ci.yml)
![Java](https://img.shields.io/badge/Java-17-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.4-brightgreen)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue)
![Testes](https://img.shields.io/badge/testes-173%20automatizados-success)

**[Front-end Angular](https://github.com/VictorAlves94/mercado-facilV3-Front)** ·
[Funcionalidades](#-funcionalidades) ·
[Como rodar](#-como-rodar-localmente) ·
[Endpoints](#-principais-endpoints) ·
[Changelog](#-changelog)

</div>

---

## 📖 Visão geral

O **CaixaBsb G.F. (Mercado Fácil)** é o back-end de um sistema de gestão
para pequenos mercados, mercearias e distribuidoras. Ele concentra as
operações do dia a dia do comércio — venda no balcão com baixa automática
de estoque, abertura e fechamento de caixa, sangria e suprimento,
controle de fiado (o "caderninho" digital), despesas e relatórios de
vendas por forma de pagamento — em uma API REST autenticada por JWT,
com perfis de acesso e suporte a mais de uma loja.

> **Status do projeto:** em desenvolvimento ativo. É um projeto pessoal,
> construído e testado com usuários reais de teste, ainda sem cliente
> comercial. O foco atual é segurança multi-loja e qualidade (testes e CI).

## ✨ Funcionalidades

### 🔐 Autenticação e usuários
- Login com **JWT** (stateless), senha com hash BCrypt e **rate limit** no login (Bucket4j)
- Perfis **ADMIN**, **GERENTE** e **OPERADOR**, com regras aplicadas no back-end
- Gestão de usuários (criar, editar, ativar/desativar) restrita ao ADMIN
- Troca da própria senha pelo usuário logado
- **Sem usuário padrão no código**: o primeiro administrador nasce de variáveis de ambiente

### 🏬 Multi-loja
- Cadastro de lojas (criar/editar/ativar é papel do ADMIN)
- Requisições operacionais identificam a loja pelo header **`X-Loja-Id`**
- Usuário vinculado à sua loja; gerente só autoriza operações da própria loja

### 🛒 Vendas (PDV)
- Venda com múltiplos itens, desconto e **baixa automática de estoque**
- Formas de pagamento: **dinheiro, Pix, cartão de débito, cartão de crédito e misto**
- Busca por ID, por número da venda (ex.: `V202506010001`), por caixa e vendas do dia
- **Cancelar venda devolve os itens ao estoque** — e, para operador, exige autorização do gerente (ver [regras de autorização](#-perfis-e-regras-de-autorização))

### 💰 Caixa
- Abertura e fechamento com resumo completo do turno
- **Sangria e suprimento** registrados como movimentações, com auditoria de quem fez e de quem autorizou
- Status do caixa atual, histórico de caixas e movimentações por caixa

### 📦 Produtos, categorias e estoque
- CRUD de produtos com busca por nome, categoria e **código de barras** (leitor no balcão)
- Ajuste manual de estoque e histórico de movimentações por produto
- Alertas de **estoque baixo/zerado**, produtos **vencidos** e **validade próxima**
- Categorias com criação/edição por ADMIN/GERENTE e exclusão só por ADMIN

### 📒 Fiado
- Cadastro de clientes de fiado com limite e lançamentos (compra/pagamento)
- Bloquear, desbloquear, quitar e reativar cliente
- Histórico de lançamentos por cliente

### 📊 Financeiro, dashboard e relatórios
- Despesas por tipo, com lançamento, edição e exclusão
- Relatório financeiro do dia, do mês e por período; saldo do caixa do dia
- **Relatório de vendas** (hoje, semana, mês e período) com totais separados por
  **dinheiro, Pix, débito e crédito**, ticket médio, total cancelado e
  **produtos mais vendidos** — apoio direto à contabilidade
- Dashboard com resumo do dia: vendas, despesas, lucro estimado e alertas

### 🕵️ Auditoria
- Registro de ações sensíveis (sangria, suprimento, cancelamento etc.),
  incluindo **quem autorizou** a operação
- Consulta paginada com filtros (usuário, entidade, período), histórico por
  entidade, ações suspeitas e cancelamentos por operador
- Acesso restrito a ADMIN e GERENTE

## 👥 Perfis e regras de autorização

| Perfil | Papel no sistema |
|---|---|
| **ADMIN** | Acesso total: lojas, usuários, todas as operações |
| **GERENTE** | Opera a própria loja, gerencia produtos/categorias, autoriza operações do operador e consulta auditoria |
| **OPERADOR** | Vende, opera o caixa e o fiado no dia a dia; operações sensíveis exigem autorização |

Regras aplicadas **no back-end** (não só na tela — chamar a API direto não fura a regra):

- **Sangria/suprimento e cancelar venda:** se quem está logado é OPERADOR, a
  requisição precisa trazer e-mail e senha válidos de um **GERENTE da mesma
  loja** (ou de um ADMIN). GERENTE e ADMIN executam direto, sem autorização extra.
- Quem autorizou fica registrado na **auditoria**.
- As respostas de negação são mensagens claras para quem está no caixa,
  sem código técnico: *"Você não tem autorização para esta operação.
  Autorização do gerente necessária."*, *"Autorização não aceita: este
  gerente não pertence a esta loja…"*, entre outras.
- Exclusões (`DELETE`) exigem ADMIN ou GERENTE; gestão de usuários e de
  lojas é exclusiva do ADMIN; auditoria é de ADMIN/GERENTE.
- Toda rota operacional exige autenticação JWT e o header `X-Loja-Id`.
- **Isolamento entre lojas:** só o ADMIN acessa todas as lojas; GERENTE e
  OPERADOR só alcançam registros da própria loja — inclusive chamando a API
  direto pelo ID do registro (*"Você não tem acesso a este registro, pois
  ele pertence a outra loja."*).

## 🛠️ Stack

| Camada | Tecnologia | Versão |
|---|---|---|
| Linguagem | Java | 17 |
| Framework | Spring Boot (Web, Data JPA, Security, Validation) | 3.2.4 |
| Autenticação | Spring Security + JWT (JJWT) | 0.12.3 |
| Rate limit | Bucket4j | 8.10.1 |
| Banco (produção) | PostgreSQL | 16 (Docker) |
| Banco (dev/testes) | H2 em memória | — |
| Build | Maven | 3.8+ |
| Utilitários | Lombok | — |
| Testes | JUnit 5 + Mockito + Spring Security Test | 173 testes |
| CI | GitHub Actions (Temurin JDK 17) | — |
| Container | Docker multi-stage (Temurin 17, usuário não-root) + Docker Compose | — |
| Front-end | Angular (repositório separado) | [mercado-facilV3-Front](https://github.com/VictorAlves94/mercado-facilV3-Front) |

Valores monetários usam `BigDecimal` em todo o sistema — nada de `double`
para dinheiro.

## 🏗️ Arquitetura

Monólito modular em camadas clássicas do Spring, organizado por domínio
dentro de cada camada:

```text
mercado-facilV3/
├── backend/
│   ├── Dockerfile                  # build multi-stage, runtime não-root
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/mercadofacil/
│       │   │   ├── config/         # Security, filtro de loja (X-Loja-Id), seed inicial
│       │   │   ├── controller/     # 12 controllers REST (/api/v1/...)
│       │   │   ├── dto/            # request/response validados (Bean Validation)
│       │   │   ├── entity/         # Venda, Caixa, Produto, Fiado, AuditLog...
│       │   │   ├── exception/      # handler global com mensagens limpas
│       │   │   ├── repository/     # Spring Data JPA
│       │   │   ├── security/       # filtro JWT, serviço de token, rate limit
│       │   │   └── service/        # regras de negócio por módulo
│       │   └── resources/
│       │       ├── application.yml # perfis dev (H2) e prod (PostgreSQL)
│       │       └── data-dev.sql
│       └── test/                   # 23 classes, 173 testes
├── docker-compose.yml              # PostgreSQL 16 + back-end
└── .github/workflows/backend-ci.yml
```

> O pacote Java mantém o nome original `com.mercadofacil` por
> compatibilidade, mesmo com o nome comercial CaixaBsb G.F.

## 🚀 Como rodar localmente

### Pré-requisitos

- **Java 17+** e **Maven 3.8+** (ou só Docker, na opção 1)
- **Docker + Docker Compose** (opção recomendada)
- PostgreSQL 14+ apenas se for rodar o perfil `prod` sem Docker

### Variáveis de ambiente

Nenhum segredo fica no código. As variáveis reconhecidas são:

| Variável | Obrigatória | Descrição |
|---|---|---|
| `JWT_SECRET` | ✅ sempre | Segredo de assinatura do JWT (sem valor padrão; gere um longo e aleatório) |
| `APP_ADMIN_EMAIL` | 1ª execução | E-mail do primeiro administrador (criado na inicialização) |
| `APP_ADMIN_PASSWORD` | 1ª execução | Senha do primeiro administrador (mínimo de 12 caracteres) |
| `APP_SEED_LOJAS` | — | `true` cria duas lojas de exemplo (só desenvolvimento; padrão `false`) |
| `SPRING_PROFILES_ACTIVE` | — | `dev` (H2, padrão) ou `prod` (PostgreSQL) |
| `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASS` | perfil `prod` | Conexão com o PostgreSQL |
| `JWT_EXPIRATION` | — | Validade do token em ms (padrão `86400000` = 1 dia) |
| `FRONTEND_URL` | — | Origem liberada no CORS (padrão `http://localhost:4200`) |
| `SERVER_PORT` | — | Porta da API (padrão `8080`) |

Sem `APP_ADMIN_EMAIL`/`APP_ADMIN_PASSWORD`, nenhum administrador é criado —
e sem administrador não há como entrar. Defina as duas na primeira subida.

### Opção 1 — Docker Compose (recomendado)

Sobe PostgreSQL 16 + back-end no perfil `prod`:

```bash
export JWT_SECRET='<segredo-longo-e-aleatorio>'
export DB_PASS='<senha-do-banco>'
export APP_ADMIN_EMAIL='admin@exemplo.com'
export APP_ADMIN_PASSWORD='<senha-forte-com-12-ou-mais-caracteres>'
# opcional, só em desenvolvimento: export APP_SEED_LOJAS=true
docker compose up -d --build
```

API em `http://localhost:8080`.

> O `docker-compose.yml` repassa `APP_ADMIN_EMAIL`,
> `APP_ADMIN_PASSWORD` e `APP_SEED_LOJAS` do ambiente para o container do
> back-end — nenhum valor fica no código. Defina as duas primeiras antes da
> primeira subida para criar o administrador. Troque também os valores
> padrão de desenvolvimento do compose antes de qualquer uso fora da sua
> máquina.

### Opção 2 — Maven, perfil `dev` (H2 em memória)

Ideal para desenvolver e testar rápido, sem instalar banco:

```bash
cd backend
export JWT_SECRET='<segredo-longo-e-aleatorio>'
export APP_ADMIN_EMAIL='admin@exemplo.com'
export APP_ADMIN_PASSWORD='<senha-com-12-ou-mais-caracteres>'
export APP_SEED_LOJAS=true
mvn spring-boot:run
```

- API: `http://localhost:8080`
- Console H2 (só no perfil `dev`): `http://localhost:8080/h2-console`
  (JDBC URL `jdbc:h2:mem:mercadofacildb`, usuário `sa`, senha vazia)

### Opção 3 — Maven, perfil `prod` (PostgreSQL)

```bash
cd backend
export SPRING_PROFILES_ACTIVE=prod
export JWT_SECRET='<segredo-longo-e-aleatorio>'
export DB_HOST=localhost DB_PORT=5432 DB_NAME=caixabsbdb
export DB_USER=postgres DB_PASS='<senha-do-banco>'
export APP_ADMIN_EMAIL='admin@exemplo.com'
export APP_ADMIN_PASSWORD='<senha-com-12-ou-mais-caracteres>'
mvn spring-boot:run
```

No perfil `prod`, o Hibernate roda com `ddl-auto: validate` (não altera o
schema sozinho) e o console H2 fica desabilitado.

### Front-end

A interface Angular vive em repositório próprio:
**[VictorAlves94/mercado-facilV3-Front](https://github.com/VictorAlves94/mercado-facilV3-Front)**.
Com a API no ar, siga o README de lá (`npm install` + `ng serve`,
`http://localhost:4200`).

## 🔗 Principais endpoints

Base: `/api/v1`. Rotas operacionais exigem `Authorization: Bearer <token>`
e header `X-Loja-Id: <id da loja>`.

| Módulo | Endpoints |
|---|---|
| Auth | `POST /auth/login` · `GET /auth/me` · `POST /auth/autorizar` |
| Lojas | `GET /lojas` · `GET /lojas/{id}` · `POST /lojas`¹ · `PUT /lojas/{id}`¹ · `PATCH /lojas/{id}/status`¹ |
| Usuários | `GET/POST /usuarios`¹ · `GET/PUT /usuarios/{id}`¹ · `PATCH /usuarios/{id}/status`¹ · `PATCH /usuarios/minha-senha` |
| Dashboard | `GET /dashboard/resumo` |
| Produtos | `GET /produtos` · `GET /produtos/{id}` · `GET /produtos/codigo-barras/{codigo}` · `POST/PUT/DELETE /produtos...`² · `PATCH /produtos/{id}/estoque`² · `GET /produtos/{id}/movimentacoes` · `GET /produtos/alertas` · `GET /produtos/estoque-baixo` · `GET /produtos/vencidos` · `GET /produtos/validade-proxima` |
| Categorias | `GET /categorias` · `GET /categorias/{id}` · `POST/PUT /categorias...`² · `DELETE /categorias/{id}`¹ |
| Vendas | `POST /vendas` · `GET /vendas/{id}` · `GET /vendas/numero/{numero}` · `GET /vendas/caixa/{caixaId}` · `GET /vendas/hoje` · `POST /vendas/{id}/cancelar`³ |
| Caixa | `GET /caixa/status` · `GET /caixa/atual` · `GET /caixa/historico` · `GET /caixa/{id}` · `POST /caixa/abrir` · `POST /caixa/fechar` · `POST /caixa/movimentacao`³ · `GET /caixa/{id}/movimentacoes` |
| Fiado | `GET/POST /fiado` · `GET/PUT /fiado/{id}` · `GET/POST /fiado/{id}/lancamentos` · `POST /fiado/{id}/bloquear` · `POST /fiado/{id}/desbloquear` · `POST /fiado/{id}/quitar` · `POST /fiado/{id}/reativar` |
| Financeiro | `GET /financeiro/tipos-despesa` · `GET/POST /financeiro/despesas` · `GET/PUT/DELETE /financeiro/despesas/{id}` · `GET /financeiro/saldo-hoje` · `GET /financeiro/relatorio/hoje` · `GET /financeiro/relatorio/mes` · `GET /financeiro/relatorio/periodo` |
| Relatórios | `GET /relatorios/vendas/hoje` · `GET /relatorios/vendas/semana` · `GET /relatorios/vendas/mes` · `GET /relatorios/vendas/periodo` |
| Auditoria | `GET /auditoria`² · `GET /auditoria/entidade/{entidade}/{id}`² · `GET /auditoria/suspeitas`² · `GET /auditoria/cancelamentos-por-operador`² |

¹ Somente ADMIN. ² ADMIN ou GERENTE. ³ Operador precisa de autorização de
gerente/admin da mesma loja (credenciais no corpo da requisição).

## 🧪 Testes e CI

São **173 testes automatizados** em 23 classes (serviços, controllers,
entidades e handler de exceções), rodando sobre H2:

```bash
cd backend
mvn test
```

O **GitHub Actions** roda a suíte a cada push na `master` (e em branches
`fix/**`) e em pull requests que tocam `backend/**` — workflow
[Backend CI](https://github.com/VictorAlves94/mercado-facilV3/actions/workflows/backend-ci.yml),
JDK Temurin 17 com cache do Maven.

## 🗓️ Changelog

### 31/12/2026 — Isolamento entre lojas em todos os módulos
- Auditoria de 30/12/2026 encontrou acessos diretos por ID sem conferência
  da loja do recurso em vários módulos (produtos/estoque, vendas, caixa,
  fiado, financeiro, relatórios, auditoria e autorização). Correção
  mergeada na `master` pelo
  [PR #4](https://github.com/VictorAlves94/mercado-facilV3/pull/4):
  só o **ADMIN** acessa todas as lojas; gerente e operador só alcançam
  registros da própria loja, mesmo chamando a API direto pelo ID.
  Código de barras passou a ser único dentro da loja e a auditoria ganhou
  o vínculo com a loja. Suíte subiu para 173 testes, com 15 testes novos
  dedicados ao isolamento.

### 29/12/2026 — Cancelar venda com autorização do gerente
- Operador só cancela venda com credenciais válidas de gerente/admin da
  mesma loja (mesmo padrão da sangria); quem autorizou fica na auditoria
  e o estoque é devolvido (PR #3).

### 27/12/2026 — Sangria/suprimento com autorização do gerente
- Fechada no back-end a brecha em que a trava de sangria existia só na
  tela: operador agora precisa de autorização de gerente/admin da mesma
  loja, com mensagens de erro claras para o usuário do caixa (PR #2).

### 26/12/2026 — Segurança multi-loja e fim do admin padrão
- Validação do vínculo usuário ↔ loja e remoção do administrador padrão
  hardcoded: o primeiro admin passou a nascer de
  `APP_ADMIN_EMAIL`/`APP_ADMIN_PASSWORD`, e as lojas de exemplo só com
  `APP_SEED_LOJAS=true` (PR #1).
- CI do back-end no GitHub Actions e suíte de testes revisada.

## 🧾 NFC-e (nota fiscal do consumidor)

Módulo fiscal para emitir **NFC-e (modelo 65, leiaute 4.00)** a partir de uma
venda finalizada: configuração fiscal por loja, dados fiscais por produto
(NCM, CFOP, CST/CSOSN, origem, alíquotas), geração do XML com chave de acesso
de 44 dígitos e QR Code, assinatura com certificado **A1**, cliente SOAP da
SEFAZ (autorização, cancelamento, inutilização e status do serviço),
contingência offline (`tpEmis=9`) e os dados do **DANFE** em JSON para o
front imprimir na térmica (ESC/POS é do front).

> **Limite honesto:** sem os dados fiscais da loja, o certificado A1 e o CSC
> da SEFAZ, **nenhuma nota real é emitida**. Por padrão o sistema roda em
> **modo simulado** (`FISCAL_MODO=SIMULADO`): as notas são geradas e marcadas
> como `SIMULADO`, sem valor fiscal. Sem certificado, a nota fica `PENDENTE`
> com a mensagem "aguardando certificado" — nunca é dada como autorizada.

### Como uma loja ativa a emissão de verdade

1. **Contador primeiro:** ele define regime tributário, NCM/CFOP/CST ou CSOSN
   e alíquotas de cada produto. O sistema valida o formato, não a
   classificação tributária.
2. **Certificado digital A1** (arquivo `.pfx`) no CNPJ da loja.
3. **CSC** (Código de Segurança do Contribuinte) e o identificador dele,
   gerados no portal da SEFAZ do estado — é o segredo do QR Code.
4. **Cadastrar a configuração fiscal da loja** (`PUT /api/v1/fiscal/lojas/{id}/configuracao`,
   ADMIN/GERENTE da própria loja): CNPJ, inscrição estadual, razão social,
   endereço, município IBGE/UF, regime, série, próximo número, ambiente e
   o identificador do CSC. **CSC, certificado e senha nunca vão para o banco
   nem para a API** — ficam em variáveis de ambiente por loja:
   `FISCAL_LOJA_{id}_CSC`, `FISCAL_LOJA_{id}_CERT_SENHA` e
   `FISCAL_LOJA_{id}_CERT_BASE64` (ou `FISCAL_LOJA_{id}_CERT_CAMINHO`).
5. **Cadastrar os dados fiscais dos produtos**
   (`PUT /api/v1/fiscal/produtos/{id}`).
6. **Homologação primeiro:** ambiente `HOMOLOGACAO` + `FISCAL_MODO=REAL`
   até a SEFAZ autorizar notas de teste sem rejeição. Só depois trocar a
   loja para `PRODUCAO` (série/numeração próprias, combinadas com o contador).
7. Antes de subir a versão em produção, aplicar a migração
   `backend/src/main/resources/db/migration/manual/V20261231_02__nfce_fiscal.sql`
   (o perfil `prod` usa `ddl-auto: validate`).

### Endpoints fiscais

Base `/api/v1/fiscal`. Configuração, produto fiscal, cancelamento e
inutilização: **ADMIN/GERENTE da própria loja**. Emitir, listar, DANFE:
qualquer perfil autenticado da própria loja (operador emite no balcão).
O isolamento entre lojas vale também aqui, inclusive por ID direto.

| Ação | Endpoint |
|---|---|
| Configuração da loja | `GET/PUT /fiscal/lojas/{lojaId}/configuracao` |
| Status da SEFAZ | `GET /fiscal/lojas/{lojaId}/status-sefaz` |
| Inutilizar numeração | `POST /fiscal/lojas/{lojaId}/inutilizar` |
| Dados fiscais do produto | `GET/PUT /fiscal/produtos/{produtoId}` |
| Emitir NFC-e da venda | `POST /fiscal/vendas/{vendaId}/emitir` (CPF opcional, `contingencia: true` emite offline) |
| Notas | `GET /fiscal/notas` · `GET /fiscal/notas/{id}` · `GET /fiscal/notas/{id}/xml` |
| DANFE (dados p/ imprimir) | `GET /fiscal/notas/{id}/danfe` |
| Cancelar na SEFAZ | `POST /fiscal/notas/{id}/cancelar` (justificativa de 15–255 caracteres) |

Status da nota: `PENDENTE` (ex.: aguardando certificado/CSC), `AUTORIZADA`,
`REJEITADA` (com a mensagem da SEFAZ), `CONTINGENCIA` (offline, transmitir
depois) e `CANCELADA`. Endpoints da SEFAZ e URLs de consulta do QR Code
variam por UF e podem ser sobrescritos por ambiente
(`FISCAL_ENDPOINT_{UF}_{SERVICO}_{AMBIENTE}`, `FISCAL_URL_CONSULTA_{UF}_{AMBIENTE}`)
sem recompilar. Grupos especiais de imposto (ICMS-ST, FCP, DIFAL) ainda não
são gerados — produto com ST precisa de revisão do contador antes de emitir
em produção.

## 🗺️ Próximos passos

- [ ] Migrations de banco (Flyway) no lugar de `ddl-auto`
- [ ] Testes de integração da API
- [ ] Relatórios em PDF e impressão térmica de comprovante
- [ ] Backup automático do banco

## 📄 Licença

Sistema proprietário — CaixaBsb G.F. © 2026. Todos os direitos reservados.

---

<div align="center">

Desenvolvido por **Victor Alves** — Java back-end ·
[GitHub](https://github.com/VictorAlves94)

</div>
