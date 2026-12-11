--liquibase formatted sql

--changeset tax-system:002-indexes
CREATE INDEX IF NOT EXISTS idx_taxpayers_inn ON taxpayers(inn);
CREATE INDEX IF NOT EXISTS idx_taxpayers_name ON taxpayers(name);
CREATE INDEX IF NOT EXISTS idx_taxpayers_type ON taxpayers(taxpayer_type);
CREATE INDEX IF NOT EXISTS idx_accruals_taxpayer ON tax_accruals(taxpayer_id);
CREATE INDEX IF NOT EXISTS idx_accruals_status ON tax_accruals(status);
CREATE INDEX IF NOT EXISTS idx_accruals_due_date ON tax_accruals(due_date);
CREATE INDEX IF NOT EXISTS idx_declarations_taxpayer ON tax_declarations(taxpayer_id);
CREATE INDEX IF NOT EXISTS idx_declarations_status ON tax_declarations(status);
CREATE INDEX IF NOT EXISTS idx_payments_taxpayer ON payments(taxpayer_id);
--rollback DROP INDEX idx_taxpayers_inn, idx_taxpayers_name, idx_taxpayers_type, idx_accruals_taxpayer, idx_accruals_status, idx_accruals_due_date, idx_declarations_taxpayer, idx_declarations_status, idx_payments_taxpayer;
