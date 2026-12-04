-- Menu templates: a ready-made menu for one function ("Standard Gujarati Lunch") that the
-- Menu Builder applies to a function and then edits. Unlike orders, templates point at the
-- current dish / category names (no copies) – a renamed dish is renamed in templates too.

CREATE TABLE menu_template (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    function_type_id BIGINT REFERENCES function_type (id),
    time_of_day_id   BIGINT REFERENCES time_of_day (id),
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    sort_order       INT          NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_menu_template_name ON menu_template (lower(name));

CREATE TABLE menu_template_section (
    id          BIGSERIAL PRIMARY KEY,
    template_id BIGINT NOT NULL REFERENCES menu_template (id) ON DELETE CASCADE,
    position    INT    NOT NULL,
    category_id BIGINT REFERENCES category (id)   -- NULL = dishes without a heading
);
CREATE INDEX ix_menu_template_section_template ON menu_template_section (template_id);
CREATE INDEX ix_menu_template_section_category ON menu_template_section (category_id);

CREATE TABLE menu_template_line (
    id                   BIGSERIAL PRIMARY KEY,
    section_id           BIGINT  NOT NULL REFERENCES menu_template_section (id) ON DELETE CASCADE,
    position             INT     NOT NULL,
    item_id              BIGINT  NOT NULL REFERENCES item (id),
    live                 BOOLEAN NOT NULL DEFAULT FALSE,
    choice_with_previous BOOLEAN NOT NULL DEFAULT FALSE,
    note                 VARCHAR(150)
);
CREATE INDEX ix_menu_template_line_section ON menu_template_line (section_id);
CREATE INDEX ix_menu_template_line_item ON menu_template_line (item_id);
