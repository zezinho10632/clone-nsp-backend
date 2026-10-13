CREATE TABLE sectors (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    created_by uuid,
    CONSTRAINT ck_sectors_name CHECK (length(btrim(name)) BETWEEN 1 AND 120)
);
CREATE UNIQUE INDEX uq_sectors_name ON sectors (lower(btrim(name)));

CREATE TABLE periods (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    month integer NOT NULL,
    year integer NOT NULL,
    status varchar(10) NOT NULL DEFAULT 'OPEN',
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT uq_periods_sector_month_year UNIQUE (sector_id, month, year),
    CONSTRAINT ck_periods_month CHECK (month BETWEEN 1 AND 12),
    CONSTRAINT ck_periods_year CHECK (year BETWEEN 2000 AND 2100),
    CONSTRAINT ck_periods_status CHECK (status IN ('OPEN', 'CLOSED'))
);

CREATE TABLE classifications (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT ck_classifications_name CHECK (length(btrim(name)) BETWEEN 1 AND 120)
);
CREATE UNIQUE INDEX uq_classifications_name ON classifications (lower(btrim(name)));

CREATE TABLE professional_categories (
    id uuid PRIMARY KEY,
    name varchar(120) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT ck_professional_categories_name CHECK (length(btrim(name)) BETWEEN 1 AND 120)
);
CREATE UNIQUE INDEX uq_professional_categories_name ON professional_categories (lower(btrim(name)));
-- created_by é um identificador histórico, como em identity; não impede remover usuários.
