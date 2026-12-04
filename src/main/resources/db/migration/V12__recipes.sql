-- Recipe of a dish: raw materials for a reference batch (100 persons unless changed).
-- A line is in any unit that converts to the raw material's unit (g for a kg item, ml for litres,
-- dozen for pieces). Wastage % is added on top. A "fixed" line does not grow with persons
-- (e.g. 1 gas cylinder per live counter).
CREATE TABLE recipe (
    id            BIGSERIAL PRIMARY KEY,
    item_id       BIGINT      NOT NULL UNIQUE REFERENCES item (id) ON DELETE CASCADE,
    batch_persons INT         NOT NULL DEFAULT 100 CHECK (batch_persons > 0),
    notes         VARCHAR(1000),
    updated_by    BIGINT REFERENCES app_user (id),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE recipe_line (
    id          BIGSERIAL PRIMARY KEY,
    recipe_id   BIGINT         NOT NULL REFERENCES recipe (id) ON DELETE CASCADE,
    position    INT            NOT NULL,
    product_id  BIGINT         NOT NULL REFERENCES product (id),
    qty         NUMERIC(12, 3) NOT NULL CHECK (qty > 0),
    unit_id     BIGINT         NOT NULL REFERENCES unit (id),
    wastage_pct NUMERIC(5, 2)  NOT NULL DEFAULT 0 CHECK (wastage_pct >= 0 AND wastage_pct <= 100),
    fixed       BOOLEAN        NOT NULL DEFAULT FALSE
);
CREATE INDEX ix_recipe_line_recipe ON recipe_line (recipe_id);
CREATE INDEX ix_recipe_line_product ON recipe_line (product_id);
