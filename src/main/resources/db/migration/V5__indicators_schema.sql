-- Percentuais históricos podem ser nulos; novos POSTs exigem todos os campos básicos.
ALTER TABLE periods ADD CONSTRAINT uq_periods_id_sector UNIQUE (id, sector_id);
CREATE TABLE compliance_indicators (
    id uuid PRIMARY KEY,
    period_id uuid NOT NULL UNIQUE REFERENCES periods(id) ON DELETE CASCADE,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    complete_wristband double precision CHECK (complete_wristband >= 0 AND complete_wristband <= 100),
    patient_communication double precision CHECK (patient_communication >= 0 AND patient_communication <= 100),
    medication_identified double precision CHECK (medication_identified >= 0 AND medication_identified <= 100),
    hand_hygiene_adherence double precision CHECK (hand_hygiene_adherence >= 0 AND hand_hygiene_adherence <= 100),
    fall_risk_assessment double precision CHECK (fall_risk_assessment >= 0 AND fall_risk_assessment <= 100),
    pressure_injury_risk_assessment double precision CHECK (pressure_injury_risk_assessment >= 0 AND pressure_injury_risk_assessment <= 100),
    fall_risk_assessment_admission double precision CHECK (fall_risk_assessment_admission >= 0 AND fall_risk_assessment_admission <= 100),
    pressure_injury_risk_assessment_admission double precision CHECK (pressure_injury_risk_assessment_admission >= 0 AND pressure_injury_risk_assessment_admission <= 100),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_compliance_indicators_sector ON compliance_indicators(sector_id);

CREATE TABLE fall_risk_assessments (
    id uuid PRIMARY KEY,
    period_id uuid NOT NULL UNIQUE REFERENCES periods(id) ON DELETE CASCADE,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    assessed_on_admission double precision CHECK (assessed_on_admission >= 0 AND assessed_on_admission <= 100),
    high_risk double precision CHECK (high_risk >= 0 AND high_risk <= 100),
    medium_risk double precision CHECK (medium_risk >= 0 AND medium_risk <= 100),
    low_risk double precision CHECK (low_risk >= 0 AND low_risk <= 100),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_fall_risk_assessments_sector ON fall_risk_assessments(sector_id);

CREATE TABLE pressure_injury_risk_assessments (
    id uuid PRIMARY KEY,
    period_id uuid NOT NULL UNIQUE REFERENCES periods(id) ON DELETE CASCADE,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    assessed_on_admission double precision CHECK (assessed_on_admission >= 0 AND assessed_on_admission <= 100),
    very_high double precision CHECK (very_high >= 0 AND very_high <= 100),
    high_risk double precision CHECK (high_risk >= 0 AND high_risk <= 100),
    medium_risk double precision CHECK (medium_risk >= 0 AND medium_risk <= 100),
    low_risk double precision CHECK (low_risk >= 0 AND low_risk <= 100),
    moderate_risk double precision CHECK (moderate_risk >= 0 AND moderate_risk <= 100),
    not_assessed double precision CHECK (not_assessed >= 0 AND not_assessed <= 100),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_pressure_injury_risk_assessments_sector ON pressure_injury_risk_assessments(sector_id);
