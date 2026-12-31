-- Migração manual 2026-12-31: coluna loja_id em audit_log
-- Motivo: isolamento multi-loja (PR #4). O perfil prod usa ddl-auto: validate,
-- então a coluna precisa existir ANTES de subir a versão nova do back-end.
-- Banco alvo: PostgreSQL (produção no Railway). Script idempotente:
-- pode rodar mais de uma vez sem erro.
-- Faça backup do banco antes de aplicar.

BEGIN;

ALTER TABLE audit_log ADD COLUMN IF NOT EXISTS loja_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_audit_log_loja'
    ) THEN
        ALTER TABLE audit_log
            ADD CONSTRAINT fk_audit_log_loja
            FOREIGN KEY (loja_id) REFERENCES lojas(id);
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_audit_loja ON audit_log (loja_id);

COMMIT;

-- Conferência (opcional):
-- SELECT column_name, data_type FROM information_schema.columns
--  WHERE table_name = 'audit_log' AND column_name = 'loja_id';
