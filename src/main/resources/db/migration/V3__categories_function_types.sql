-- Menu master data, part 1: categories, function types, times of day.
-- All three share the same shape: a name in Gujarati (required, the PDF's main language),
-- optional Hindi / English names, a display order and an active flag.
-- "Hidden" (active = false) entries stay valid on old orders but are not offered for new ones.

CREATE TABLE category (
    id          BIGSERIAL PRIMARY KEY,
    name_gu     VARCHAR(100) NOT NULL,
    name_hi     VARCHAR(100),
    name_en     VARCHAR(100),
    sort_order  INT          NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_category_name_gu ON category (lower(name_gu));

CREATE TABLE function_type (
    id          BIGSERIAL PRIMARY KEY,
    name_gu     VARCHAR(100) NOT NULL,
    name_hi     VARCHAR(100),
    name_en     VARCHAR(100),
    sort_order  INT          NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_function_type_name_gu ON function_type (lower(name_gu));

CREATE TABLE time_of_day (
    id          BIGSERIAL PRIMARY KEY,
    name_gu     VARCHAR(100) NOT NULL,
    name_hi     VARCHAR(100),
    name_en     VARCHAR(100),
    sort_order  INT          NOT NULL DEFAULT 0,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_time_of_day_name_gu ON time_of_day (lower(name_gu));

-- ---------------------------------------------------------------- starting data (from the sample menu PDF)

INSERT INTO category (name_gu, name_hi, name_en, sort_order) VALUES
    ('વેલકમ ડ્રિંક',   'वेलकम ड्रिंक',   'Welcome Drink', 1),
    ('સ્ટાર્ટર',        'स्टार्टर',        'Starter',       2),
    ('સ્ટાર્ટર લાઈવ',   'लाइव स्टार्टर',   'Live Starter',  3),
    ('સ્વીટ',           'मिठाई',           'Sweet',         4),
    ('ફરસાણ',          'फरसाण',          'Farsan',        5),
    ('મેન કોર્સ',        'मेन कोर्स',        'Main Course',   6),
    ('સલાડ',           'सलाद',           'Salad',         7),
    ('નાસ્તા કાઉન્ટર',   'नाश्ता काउंटर',   'Snack Counter', 8),
    ('ડેઝર્ટ',          'डेज़र्ट',          'Dessert',       9);

INSERT INTO function_type (name_gu, name_hi, name_en, sort_order) VALUES
    ('નાસ્તો',                   'नाश्ता',                 'Breakfast',             1),
    ('જમણવાર',                  'भोजन',                  'Meal',                  2),
    ('પાટ બેસવાનું જમણવાર',      'पाट बैठने का भोजन',      'Pat Besvanu Meal',      3),
    ('મામેરું માટે સ્પેશિયલ',     'मामेरा स्पेशल',          'Mameru Special',        4),
    ('જાન આવે ત્યારે',            'बारात आगमन पर',          'On Baraat Arrival',     5),
    ('જાન આવે જમણવાર',          'बारात भोजन',             'Baraat Meal',           6),
    ('જાન પરતનું જમણવાર',        'बारात वापसी भोजन',       'Baraat Return Meal',    7),
    ('રિસેપ્શન',                 'रिसेप्शन',               'Reception',             8),
    ('દાંડિયા રાસ - નાસ્તો',       'डांडिया रास - नाश्ता',    'Dandiya Raas - Snacks', 9);

INSERT INTO time_of_day (name_gu, name_hi, name_en, sort_order) VALUES
    ('સવારે', 'सुबह',  'Morning',   1),
    ('બપોરે', 'दोपहर', 'Afternoon', 2),
    ('સાંજે',  'शाम',  'Evening',   3),
    ('રાત્રે', 'रात',  'Night',     4);
