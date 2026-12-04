-- Fixed pages of every PDF: FRONT (cover, terms, about) and BACK (extra charges, thank you).
-- Same for all languages. Replacing them adds a new version; old versions are kept so a PDF
-- made earlier can be rebuilt exactly. The first versions are loaded from the app on startup.
CREATE TABLE constant_page_set (
    id          BIGSERIAL PRIMARY KEY,
    position    VARCHAR(5)   NOT NULL CHECK (position IN ('FRONT', 'BACK')),
    file_name   VARCHAR(200) NOT NULL,
    page_count  INT          NOT NULL,
    content     BYTEA        NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT FALSE,
    uploaded_by BIGINT REFERENCES app_user (id),
    uploaded_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_constant_page_set_active ON constant_page_set (position) WHERE active;

-- Every PDF made for an order. Only the generated menu pages are stored; the fixed pages are
-- referenced, so re-downloading gives exactly the file that was sent to the customer.
CREATE TABLE generated_pdf (
    id             BIGSERIAL PRIMARY KEY,
    order_id       BIGINT       NOT NULL REFERENCES menu_order (id) ON DELETE CASCADE,
    language       VARCHAR(2)   NOT NULL CHECK (language IN ('gu', 'hi', 'en')),
    order_version  INT          NOT NULL,
    file_name      VARCHAR(200) NOT NULL,
    menu_pages     BYTEA        NOT NULL,
    menu_page_count INT         NOT NULL,
    front_id       BIGINT       NOT NULL REFERENCES constant_page_set (id),
    back_id        BIGINT       NOT NULL REFERENCES constant_page_set (id),
    created_by     BIGINT REFERENCES app_user (id),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_generated_pdf_order ON generated_pdf (order_id);
