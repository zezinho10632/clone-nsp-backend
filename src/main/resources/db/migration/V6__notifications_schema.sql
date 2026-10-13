-- Unicidades seguem upsert; normalização de descrição não observada: trim de espaços e caixa.
CREATE TABLE notification_totals (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    total_quantity integer NOT NULL CHECK (total_quantity >= 0),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (period_id),
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_notification_totals_sector ON notification_totals(sector_id);

CREATE TABLE notifications_by_classification (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    classification_id uuid NOT NULL REFERENCES classifications(id),
    quantity integer NOT NULL CHECK (quantity >= 0),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (period_id, classification_id),
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_notifications_by_classification_sector ON notifications_by_classification(sector_id);

CREATE TABLE notifications_by_description (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    description text NOT NULL CHECK (description !~ '^[[:space:]]*$'),
    description_quantity integer NOT NULL CHECK (description_quantity >= 0),
    normalized_description text GENERATED ALWAYS AS (lower(btrim(description))) STORED,
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (period_id, normalized_description),
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_notifications_by_description_sector ON notifications_by_description(sector_id);

CREATE TABLE notifications_by_professional_category (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    professional_category_id uuid NOT NULL REFERENCES professional_categories(id),
    quantity integer NOT NULL CHECK (quantity >= 0),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (period_id, professional_category_id),
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_notifications_by_professional_category_sector ON notifications_by_professional_category(sector_id);

CREATE TABLE self_notifications (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    notification_quantity integer NOT NULL CHECK (notification_quantity >= 0),
    notification_percentage numeric(4,1) NOT NULL CHECK (notification_percentage BETWEEN 0 AND 100),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (period_id),
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_self_notifications_sector ON self_notifications(sector_id);

CREATE TABLE adverse_events (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    period_id uuid NOT NULL REFERENCES periods(id) ON DELETE CASCADE,
    quantity_cases integer NOT NULL CHECK (quantity_cases >= 0),
    quantity_notifications integer NOT NULL CHECK (quantity_notifications >= 0),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (period_id),
    FOREIGN KEY (period_id, sector_id) REFERENCES periods(id, sector_id) ON DELETE CASCADE
);
CREATE INDEX ix_adverse_events_sector ON adverse_events(sector_id);

CREATE TABLE notification_growth_rates (
    id uuid PRIMARY KEY,
    sector_id uuid NOT NULL REFERENCES sectors(id) ON DELETE CASCADE,
    year integer NOT NULL CHECK (year BETWEEN 2000 AND 2100),
    growth_percentage double precision NOT NULL CHECK (growth_percentage NOT IN ('NaN'::float8, 'Infinity'::float8, '-Infinity'::float8)),
    created_by uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    UNIQUE (sector_id, year)
);
CREATE INDEX ix_notification_growth_rates_sector ON notification_growth_rates(sector_id);

