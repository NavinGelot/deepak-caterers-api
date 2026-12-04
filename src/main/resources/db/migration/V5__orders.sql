-- Orders (party menus): order → functions → sections (category heading, optional) → lines (dishes).
-- Names of categories / function types / times / dishes are COPIED onto the order when it is saved,
-- so renaming a dish later does not change a menu that was already sent to the customer.

CREATE SEQUENCE menu_order_no_seq START 1;

CREATE TABLE menu_order (
    id          BIGSERIAL PRIMARY KEY,
    order_no    VARCHAR(20)  NOT NULL UNIQUE,
    party_name  VARCHAR(150) NOT NULL,
    locality    VARCHAR(150),
    venue       VARCHAR(250),
    mobile      VARCHAR(15),
    invocation  VARCHAR(100),
    notes       TEXT,
    status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                CHECK (status IN ('DRAFT', 'QUOTED', 'CONFIRMED', 'COMPLETED', 'CANCELLED')),
    created_by  BIGINT REFERENCES app_user (id),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version     INT          NOT NULL DEFAULT 0
);
CREATE INDEX ix_menu_order_status ON menu_order (status);

CREATE TABLE menu_function (
    id               BIGSERIAL PRIMARY KEY,
    order_id         BIGINT       NOT NULL REFERENCES menu_order (id) ON DELETE CASCADE,
    position         INT          NOT NULL,
    event_date       DATE         NOT NULL,
    time_of_day_id   BIGINT REFERENCES time_of_day (id),
    time_gu          VARCHAR(100),
    time_hi          VARCHAR(100),
    time_en          VARCHAR(100),
    function_type_id BIGINT REFERENCES function_type (id),
    type_gu          VARCHAR(100),
    type_hi          VARCHAR(100),
    type_en          VARCHAR(100),
    custom_title     VARCHAR(150),
    persons          INT          NOT NULL CHECK (persons > 0)
);
CREATE INDEX ix_menu_function_order ON menu_function (order_id);
CREATE INDEX ix_menu_function_date ON menu_function (event_date);

CREATE TABLE menu_section (
    id           BIGSERIAL PRIMARY KEY,
    function_id  BIGINT NOT NULL REFERENCES menu_function (id) ON DELETE CASCADE,
    position     INT    NOT NULL,
    category_id  BIGINT REFERENCES category (id),   -- NULL = dishes without a heading
    name_gu      VARCHAR(100),
    name_hi      VARCHAR(100),
    name_en      VARCHAR(100)
);
CREATE INDEX ix_menu_section_function ON menu_section (function_id);
CREATE INDEX ix_menu_section_category ON menu_section (category_id);

CREATE TABLE menu_line (
    id                   BIGSERIAL PRIMARY KEY,
    section_id           BIGINT       NOT NULL REFERENCES menu_section (id) ON DELETE CASCADE,
    position             INT          NOT NULL,
    item_id              BIGINT       NOT NULL REFERENCES item (id),
    name_gu              VARCHAR(150) NOT NULL,
    name_hi              VARCHAR(150),
    name_en              VARCHAR(150),
    live                 BOOLEAN      NOT NULL DEFAULT FALSE,
    -- printed on the same line as the previous dish: "A / B / C"
    choice_with_previous BOOLEAN      NOT NULL DEFAULT FALSE,
    note                 VARCHAR(150)
);
CREATE INDEX ix_menu_line_section ON menu_line (section_id);
CREATE INDEX ix_menu_line_item ON menu_line (item_id);
