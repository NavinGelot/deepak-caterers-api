-- Inquiries sent from the public landing page (name optional, mobile required).
-- type_* keeps the occasion's names as the visitor saw them, also after the function type is renamed or deleted.
CREATE TABLE inquiry (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(100),
    mobile           VARCHAR(10)  NOT NULL,
    function_type_id BIGINT REFERENCES function_type (id) ON DELETE SET NULL,
    type_gu          VARCHAR(100),
    type_hi          VARCHAR(100),
    type_en          VARCHAR(100),
    status           VARCHAR(20)  NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW', 'CALLED')),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_inquiry_created_at ON inquiry (created_at DESC);
CREATE INDEX ix_inquiry_status ON inquiry (status);
