SET client_min_messages TO WARNING;

DROP TABLE IF EXISTS payment_deadlines CASCADE;
DROP TABLE IF EXISTS tax_benefits CASCADE;
DROP TABLE IF EXISTS tax_rates CASCADE;
DROP TABLE IF EXISTS payments CASCADE;
DROP TABLE IF EXISTS tax_declarations CASCADE;
DROP TABLE IF EXISTS tax_accruals CASCADE;
DROP TABLE IF EXISTS taxpayers CASCADE;
DROP TABLE IF EXISTS tax_types CASCADE;
DROP TABLE IF EXISTS users CASCADE;

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(100) UNIQUE NOT NULL,
    password VARCHAR(255) NOT NULL,
    full_name VARCHAR(200) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('ADMIN','INSPECTOR','TAXPAYER')),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE tax_types (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(200) UNIQUE NOT NULL,
    category VARCHAR(20) NOT NULL CHECK (category IN ('FEDERAL','REGIONAL','LOCAL')),
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE
);

CREATE TABLE taxpayers (
    id BIGSERIAL PRIMARY KEY,
    inn VARCHAR(12) UNIQUE NOT NULL,
    kpp VARCHAR(9),
    ogrn VARCHAR(15),
    name VARCHAR(300) NOT NULL,
    taxpayer_type VARCHAR(30) NOT NULL CHECK (taxpayer_type IN ('INDIVIDUAL','LEGAL_ENTITY','INDIVIDUAL_ENTREPRENEUR')),
    address TEXT,
    phone VARCHAR(20),
    email VARCHAR(100),
    registration_date DATE NOT NULL,
    tax_inspectorate_code VARCHAR(10),
    
    user_id BIGINT UNIQUE REFERENCES users(id) ON DELETE SET NULL,
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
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
    id BIGSERIAL PRIMARY KEY,
    taxpayer_id BIGINT NOT NULL REFERENCES taxpayers(id) ON DELETE CASCADE,
    tax_type_id BIGINT NOT NULL REFERENCES tax_types(id),
    accrual_date DATE NOT NULL,
    due_date DATE NOT NULL,
    amount DECIMAL(15,2) NOT NULL CHECK (amount > 0),
    paid_amount DECIMAL(15,2) DEFAULT 0 CHECK (paid_amount >= 0),
    penalty DECIMAL(15,2) DEFAULT 0 CHECK (penalty >= 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('ACCRUED','PARTIALLY_PAID','PAID','OVERDUE')),
    period VARCHAR(20) NOT NULL,
    
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CHECK (paid_amount <= amount),
    CHECK (due_date >= accrual_date)
);

CREATE TABLE tax_declarations (
    id BIGSERIAL PRIMARY KEY,
    taxpayer_id BIGINT NOT NULL REFERENCES taxpayers(id) ON DELETE CASCADE,
    tax_type_id BIGINT NOT NULL REFERENCES tax_types(id),
    period VARCHAR(20) NOT NULL,
    declared_amount DECIMAL(15,2),
    status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT','SUBMITTED','APPROVED','REJECTED')),
    rejection_reason TEXT,
    
    submitted_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    taxpayer_id BIGINT NOT NULL REFERENCES taxpayers(id) ON DELETE CASCADE,
    tax_accrual_id BIGINT REFERENCES tax_accruals(id) ON DELETE SET NULL,
    amount DECIMAL(15,2) NOT NULL CHECK (amount > 0),
    payment_date DATE NOT NULL,
    document_number VARCHAR(50),
    
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE tax_benefits (
    id BIGSERIAL PRIMARY KEY,
    tax_type_id BIGINT NOT NULL REFERENCES tax_types(id) ON DELETE CASCADE,
    benefit_name VARCHAR(200) NOT NULL,
    description TEXT,
    benefit_percentage DECIMAL(5,2) CHECK (benefit_percentage BETWEEN 0 AND 100),
    deduction_amount DECIMAL(15,2) CHECK (deduction_amount > 0),
    eligibility_criteria TEXT,
    valid_from DATE NOT NULL,
    valid_to DATE,
    CHECK (
        (benefit_percentage IS NOT NULL AND deduction_amount IS NULL)
        OR (benefit_percentage IS NULL AND deduction_amount IS NOT NULL)
    )
);

CREATE TABLE tax_rates (
    id BIGSERIAL PRIMARY KEY,
    tax_type_id BIGINT NOT NULL REFERENCES tax_types(id) ON DELETE CASCADE,
    rate DECIMAL(5,2) NOT NULL CHECK (rate >= 0 AND rate <= 100),
    valid_from DATE NOT NULL,
    valid_to DATE,
    region_code VARCHAR(10),
    CHECK (valid_to IS NULL OR valid_to > valid_from)
);

CREATE TABLE payment_deadlines (
    id BIGSERIAL PRIMARY KEY,
    tax_type_id BIGINT NOT NULL REFERENCES tax_types(id) ON DELETE CASCADE,
    deadline_date DATE NOT NULL,
    payment_type VARCHAR(20) NOT NULL CHECK (payment_type IN ('ADVANCE','FINAL','ANNUAL')),
    description VARCHAR(300)
);

CREATE INDEX idx_taxpayers_inn ON taxpayers(inn);
CREATE INDEX idx_taxpayers_name ON taxpayers(name);
CREATE INDEX idx_taxpayers_type ON taxpayers(taxpayer_type);
CREATE INDEX idx_accruals_taxpayer ON tax_accruals(taxpayer_id);
CREATE INDEX idx_accruals_status ON tax_accruals(status);
CREATE INDEX idx_accruals_due_date ON tax_accruals(due_date);