SET client_min_messages TO WARNING;

DROP TABLE IF EXISTS payment_deadlines CASCADE;
DROP TABLE IF EXISTS tax_benefits CASCADE;
DROP TABLE IF EXISTS tax_accruals CASCADE;
DROP TABLE IF EXISTS taxpayers CASCADE;
DROP TABLE IF EXISTS tax_rates CASCADE;
DROP TABLE IF EXISTS tax_types CASCADE;
DROP TABLE IF EXISTS users CASCADE;

CREATE TABLE users (
    id            SERIAL PRIMARY KEY,
    username      VARCHAR(50)  UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(200) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN','INSPECTOR','TAXPAYER')),
    email         VARCHAR(100) UNIQUE,
    created_at    TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    is_active     BOOLEAN   DEFAULT TRUE
);

CREATE TABLE tax_types (
    id          SERIAL PRIMARY KEY,
    name        VARCHAR(200) UNIQUE NOT NULL,
    category    VARCHAR(20) NOT NULL CHECK (category IN ('FEDERAL','REGIONAL','LOCAL')),
    description TEXT,
    is_active   BOOLEAN DEFAULT TRUE
);

CREATE TABLE tax_rates (
    id          SERIAL PRIMARY KEY,
    tax_type_id INTEGER NOT NULL,
    rate        DECIMAL(5,2) NOT NULL CHECK (rate >= 0 AND rate <= 100),
    valid_from  DATE NOT NULL,
    valid_to    DATE,
    region_code VARCHAR(10),
    CHECK (valid_to IS NULL OR valid_to > valid_from)
);

CREATE TABLE taxpayers (
    id                    SERIAL PRIMARY KEY,
    inn                   VARCHAR(12) UNIQUE NOT NULL,
    kpp                   VARCHAR(9),
    ogrn                  VARCHAR(15),
    name                  VARCHAR(300) NOT NULL,
    taxpayer_type         VARCHAR(30) NOT NULL
                          CHECK (taxpayer_type IN ('INDIVIDUAL','LEGAL_ENTITY','INDIVIDUAL_ENTREPRENEUR')),
    address               TEXT,
    phone                 VARCHAR(20),
    email                 VARCHAR(100),
    registration_date     DATE NOT NULL,
    tax_inspectorate_code VARCHAR(10),
    created_by            INTEGER,
    created_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CHECK (
        (taxpayer_type = 'LEGAL_ENTITY' AND length(inn) = 10)
        OR (taxpayer_type IN ('INDIVIDUAL','INDIVIDUAL_ENTREPRENEUR') AND length(inn) = 12)
    ),
    CHECK (taxpayer_type = 'LEGAL_ENTITY' OR kpp IS NULL),
    CHECK (
        (taxpayer_type = 'LEGAL_ENTITY' AND ogrn IS NOT NULL AND length(ogrn) = 13)
        OR (taxpayer_type = 'INDIVIDUAL_ENTREPRENEUR' AND ogrn IS NOT NULL AND length(ogrn) = 15)
        OR (taxpayer_type = 'INDIVIDUAL' AND ogrn IS NULL)
    ),
    CHECK (inn ~ '^[0-9]+$')
);

CREATE TABLE tax_accruals (
    id           SERIAL PRIMARY KEY,
    taxpayer_id  INTEGER NOT NULL,
    tax_type_id  INTEGER NOT NULL,
    accrual_date DATE NOT NULL,
    due_date     DATE NOT NULL,
    amount       DECIMAL(15,2) NOT NULL CHECK (amount > 0),
    paid_amount  DECIMAL(15,2) DEFAULT 0 CHECK (paid_amount >= 0),
    penalty      DECIMAL(15,2) DEFAULT 0 CHECK (penalty >= 0),
    status       VARCHAR(20) NOT NULL
                 CHECK (status IN ('ACCRUED','PARTIALLY_PAID','PAID','OVERDUE')),
    period       VARCHAR(20) NOT NULL,
    created_by   INTEGER,
    created_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CHECK (paid_amount <= amount),
    CHECK (due_date >= accrual_date)
);

CREATE TABLE tax_benefits (
    id                   SERIAL PRIMARY KEY,
    tax_type_id          INTEGER NOT NULL,
    benefit_name         VARCHAR(200) NOT NULL,
    description          TEXT,
    benefit_percentage   DECIMAL(5,2)  CHECK (benefit_percentage BETWEEN 0 AND 100),
    deduction_amount     DECIMAL(15,2) CHECK (deduction_amount > 0),
    eligibility_criteria TEXT,
    valid_from           DATE NOT NULL,
    valid_to             DATE,
    CHECK (
        (benefit_percentage IS NOT NULL AND deduction_amount IS NULL) 
        OR (benefit_percentage IS NULL AND deduction_amount IS NOT NULL)
    )
);

CREATE TABLE payment_deadlines (
    id            SERIAL PRIMARY KEY,
    tax_type_id   INTEGER NOT NULL,
    deadline_date DATE NOT NULL,
    payment_type  VARCHAR(20) NOT NULL CHECK (payment_type IN ('ADVANCE','FINAL','ANNUAL')),
    description   VARCHAR(300)
);

ALTER TABLE tax_rates 
    ADD CONSTRAINT fk_rates_tax_type 
    FOREIGN KEY (tax_type_id) REFERENCES tax_types(id) ON DELETE CASCADE;

ALTER TABLE taxpayers 
    ADD CONSTRAINT fk_taxpayers_created_by 
    FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL;

ALTER TABLE tax_accruals 
    ADD CONSTRAINT fk_accruals_taxpayer 
    FOREIGN KEY (taxpayer_id) REFERENCES taxpayers(id) ON DELETE CASCADE;

ALTER TABLE tax_accruals 
    ADD CONSTRAINT fk_accruals_tax_type 
    FOREIGN KEY (tax_type_id) REFERENCES tax_types(id);

ALTER TABLE tax_accruals 
    ADD CONSTRAINT fk_accruals_created_by 
    FOREIGN KEY (created_by) REFERENCES users(id) ON DELETE SET NULL;

ALTER TABLE tax_benefits 
    ADD CONSTRAINT fk_benefits_tax_type 
    FOREIGN KEY (tax_type_id) REFERENCES tax_types(id) ON DELETE CASCADE;

ALTER TABLE payment_deadlines 
    ADD CONSTRAINT fk_deadlines_tax_type 
    FOREIGN KEY (tax_type_id) REFERENCES tax_types(id) ON DELETE CASCADE;

CREATE INDEX idx_taxpayers_inn ON taxpayers(inn);
CREATE INDEX idx_taxpayers_name ON taxpayers(name);
CREATE INDEX idx_taxpayers_type ON taxpayers(taxpayer_type);
CREATE INDEX idx_accruals_taxpayer ON tax_accruals(taxpayer_id);
CREATE INDEX idx_accruals_tax_type ON tax_accruals(tax_type_id);
CREATE INDEX idx_accruals_status ON tax_accruals(status);
CREATE INDEX idx_accruals_due_date ON tax_accruals(due_date);
CREATE INDEX idx_rates_tax_type ON tax_rates(tax_type_id);

CREATE OR REPLACE FUNCTION update_updated_at_column()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_taxpayers_updated
    BEFORE UPDATE ON taxpayers
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();

CREATE TRIGGER trg_accruals_updated
    BEFORE UPDATE ON tax_accruals
    FOR EACH ROW
    EXECUTE FUNCTION update_updated_at_column();