# Migrações manuais do banco

Scripts SQL versionados para aplicar manualmente no PostgreSQL de produção,
enquanto o projeto não usa Flyway/Liquibase. Não rode em produção sem backup.

## Ordem de aplicação

1. `V20261231_01__audit_log_loja_id.sql` — cria `audit_log.loja_id`
   (coluna + FK para `lojas(id)` + índice). Necessária antes de subir a
   versão com isolamento multi-loja, porque o perfil `prod` usa
   `ddl-auto: validate` e a aplicação não sobe se a coluna não existir.
   O script é idempotente (rodar de novo não quebra).

## Como aplicar (Railway)

O back-end está publicado em
`https://mercado-facilv3-production.up.railway.app` (URL usada pelo front),
ou seja, o servidor é o Railway.

1. No painel do Railway, abra o projeto e o serviço PostgreSQL.
2. Faça um backup/snapshot do banco antes de qualquer alteração.
3. Abra a aba de query do Postgres (ou conecte com `psql` usando a
   `DATABASE_URL` do serviço) e execute o conteúdo do script `.sql`.
4. Rode a consulta de conferência no fim do script.
5. Só depois faça o deploy da versão nova do back-end e teste:
   login, `/auth/me`, lista de lojas, sangria e cancelar venda.

## Próximo passo recomendado

Introduzir Flyway com baseline do schema atual para as próximas migrações
rodarem automaticamente no deploy, sem passo manual.
