-- Raw materials (products) for recipes and the quantity calculator.
-- units:          fixed list. kg / L / pc are the base units; g, quintal, ml, dozen convert to them.
--                 Packs (tin, bag, box, crate, can) are how a product is bought; their size is per product.
-- material_group: like categories (3 languages, order, hide).
-- product:        rate is per base unit (₹/kg, ₹/L, ₹/piece …); every rate change is kept in product_rate.

CREATE TABLE unit (
    id        BIGSERIAL PRIMARY KEY,
    code      VARCHAR(10)  NOT NULL UNIQUE,
    name_gu   VARCHAR(30)  NOT NULL,
    name_hi   VARCHAR(30),
    name_en   VARCHAR(30),
    kind      VARCHAR(6)   NOT NULL CHECK (kind IN ('WEIGHT', 'VOLUME', 'COUNT', 'PACK')),
    base_code VARCHAR(10),                 -- the unit it converts to (NULL for packs)
    factor    NUMERIC(12, 6),              -- 1 of this = factor × base
    sort_order INT NOT NULL
);

CREATE TABLE material_group (
    id         BIGSERIAL PRIMARY KEY,
    name_gu    VARCHAR(100) NOT NULL,
    name_hi    VARCHAR(100),
    name_en    VARCHAR(100),
    sort_order INT          NOT NULL DEFAULT 0,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_material_group_name ON material_group (lower(name_gu));

CREATE TABLE supplier (
    id         BIGSERIAL PRIMARY KEY,
    name       VARCHAR(150) NOT NULL,
    mobile     VARCHAR(15),
    address    VARCHAR(300),
    notes      VARCHAR(500),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_supplier_name ON supplier (lower(name));

CREATE TABLE product (
    id               BIGSERIAL PRIMARY KEY,
    name_gu          VARCHAR(150) NOT NULL,
    name_hi          VARCHAR(150),
    name_en          VARCHAR(150),
    group_id         BIGINT REFERENCES material_group (id),
    unit_id          BIGINT       NOT NULL REFERENCES unit (id),     -- base unit (kg, L, pc, bunch …)
    purchase_unit_id BIGINT REFERENCES unit (id),                    -- a pack: tin, bag, box …
    purchase_size    NUMERIC(12, 3),                                 -- base units in one pack
    rate             NUMERIC(12, 2),                                 -- ₹ per base unit, current
    min_stock        NUMERIC(12, 3),
    supplier_id      BIGINT REFERENCES supplier (id),
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CHECK ((purchase_unit_id IS NULL) = (purchase_size IS NULL))
);
CREATE UNIQUE INDEX ux_product_name ON product (lower(name_gu));
CREATE INDEX ix_product_group ON product (group_id);

CREATE TABLE product_rate (
    id             BIGSERIAL PRIMARY KEY,
    product_id     BIGINT        NOT NULL REFERENCES product (id) ON DELETE CASCADE,
    rate           NUMERIC(12, 2) NOT NULL,
    effective_from DATE          NOT NULL,
    created_by     BIGINT REFERENCES app_user (id),
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX ix_product_rate_product ON product_rate (product_id, effective_from);

INSERT INTO unit (code, name_gu, name_hi, name_en, kind, base_code, factor, sort_order) VALUES
  ('kg', 'કિલો', 'किलो', 'kg', 'WEIGHT', 'kg', 1, 1),
  ('g', 'ગ્રામ', 'ग्राम', 'g', 'WEIGHT', 'kg', 0.001, 2),
  ('qtl', 'ક્વિન્ટલ', 'क्विंटल', 'quintal', 'WEIGHT', 'kg', 100, 3),
  ('L', 'લિટર', 'लीटर', 'litre', 'VOLUME', 'L', 1, 4),
  ('ml', 'મિ.લિ.', 'मि.ली.', 'ml', 'VOLUME', 'L', 0.001, 5),
  ('pc', 'નંગ', 'नग', 'piece', 'COUNT', 'pc', 1, 6),
  ('dz', 'ડઝન', 'दर्जन', 'dozen', 'COUNT', 'pc', 12, 7),
  ('bunch', 'ઝૂડી', 'गड्डी', 'bunch', 'COUNT', 'bunch', 1, 8),
  ('btl', 'બૉટલ', 'बोतल', 'bottle', 'COUNT', 'btl', 1, 9),
  ('cyl', 'સિલિન્ડર', 'सिलेंडर', 'cylinder', 'COUNT', 'cyl', 1, 10),
  ('pkt', 'પેકેટ', 'पैकेट', 'packet', 'COUNT', 'pkt', 1, 11),
  ('tin', 'ડબ્બો', 'डिब्बा', 'tin', 'PACK', NULL, NULL, 12),
  ('bag', 'બોરી', 'बोरी', 'bag', 'PACK', NULL, NULL, 13),
  ('box', 'બૉક્સ', 'बॉक्स', 'box', 'PACK', NULL, NULL, 14),
  ('crate', 'ક્રેટ', 'क्रेट', 'crate', 'PACK', NULL, NULL, 15),
  ('can', 'કેન', 'कैन', 'can', 'PACK', NULL, NULL, 16);

INSERT INTO material_group (name_gu, name_hi, name_en, sort_order) VALUES
  ('અનાજ અને કઠોળ', 'अनाज और दालें', 'Grains & Pulses', 1),
  ('લોટ', 'आटा', 'Flours', 2),
  ('તેલ અને ઘી', 'तेल और घी', 'Oil & Ghee', 3),
  ('ડેરી', 'डेयरी', 'Dairy', 4),
  ('શાકભાજી', 'सब्ज़ियाँ', 'Vegetables', 5),
  ('ફળ', 'फल', 'Fruits', 6),
  ('મસાલા', 'मसाले', 'Spices', 7),
  ('સૂકો મેવો', 'सूखे मेवे', 'Dry Fruits', 8),
  ('ખાંડ અને ગોળ', 'चीनी और गुड़', 'Sugar & Jaggery', 9),
  ('પેકેટ માલ', 'पैक्ड सामान', 'Packaged Goods', 10),
  ('પીણાં', 'पेय', 'Beverages', 11),
  ('ડિસ્પોઝેબલ', 'डिस्पोज़ेबल', 'Disposables', 12),
  ('ગેસ અને બળતણ', 'गैस और ईंधन', 'Gas & Fuel', 13);

-- ~95 common raw materials, no rates yet
INSERT INTO product (name_gu, name_hi, name_en, group_id, unit_id, purchase_unit_id, purchase_size) VALUES
  ('ચોખા', 'चावल', 'Rice', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 25),
  ('બાસમતી ચોખા', 'बासमती चावल', 'Basmati Rice', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 25),
  ('ઘઉં', 'गेहूँ', 'Wheat', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 50),
  ('તુવેર દાળ', 'तुअर दाल', 'Toor Dal', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 25),
  ('મગની દાળ', 'मूंग दाल', 'Moong Dal', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ચણાની દાળ', 'चना दाल', 'Chana Dal', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('અડદની દાળ', 'उड़द दाल', 'Urad Dal', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('આખા મગ', 'साबुत मूंग', 'Whole Moong', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કાબુલી ચણા', 'काबुली चना', 'Kabuli Chana', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('રાજમા', 'राजमा', 'Rajma', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('પૌંઆ', 'पोहा', 'Poha', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('સાબુદાણા', 'साबूदाना', 'Sabudana', (SELECT id FROM material_group WHERE name_gu = 'અનાજ અને કઠોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ઘઉંનો લોટ', 'गेहूँ का आटा', 'Wheat Flour', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 50),
  ('મેંદો', 'मैदा', 'Maida', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 50),
  ('બેસન', 'बेसन', 'Besan (Gram Flour)', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 25),
  ('રવો', 'सूजी', 'Rava (Semolina)', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('બાજરીનો લોટ', 'बाजरे का आटा', 'Bajra Flour', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ચોખાનો લોટ', 'चावल का आटा', 'Rice Flour', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કોર્ન ફ્લોર', 'कॉर्न फ्लोर', 'Corn Flour', (SELECT id FROM material_group WHERE name_gu = 'લોટ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('સીંગતેલ', 'मूंगफली का तेल', 'Groundnut Oil', (SELECT id FROM material_group WHERE name_gu = 'તેલ અને ઘી'), (SELECT id FROM unit WHERE code = 'L'), (SELECT id FROM unit WHERE code = 'tin'), 15),
  ('કપાસિયા તેલ', 'बिनौला तेल', 'Cottonseed Oil', (SELECT id FROM material_group WHERE name_gu = 'તેલ અને ઘી'), (SELECT id FROM unit WHERE code = 'L'), (SELECT id FROM unit WHERE code = 'tin'), 15),
  ('સૂર્યમુખી તેલ', 'सूरजमुखी तेल', 'Sunflower Oil', (SELECT id FROM material_group WHERE name_gu = 'તેલ અને ઘી'), (SELECT id FROM unit WHERE code = 'L'), (SELECT id FROM unit WHERE code = 'tin'), 15),
  ('શુદ્ધ ઘી', 'देसी घी', 'Pure Ghee', (SELECT id FROM material_group WHERE name_gu = 'તેલ અને ઘી'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'tin'), 15),
  ('વનસ્પતિ ઘી', 'वनस्पति घी', 'Vanaspati Ghee', (SELECT id FROM material_group WHERE name_gu = 'તેલ અને ઘી'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'tin'), 15),
  ('માખણ', 'मक्खन', 'Butter', (SELECT id FROM material_group WHERE name_gu = 'તેલ અને ઘી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('દૂધ', 'दूध', 'Milk', (SELECT id FROM material_group WHERE name_gu = 'ડેરી'), (SELECT id FROM unit WHERE code = 'L'), NULL, NULL),
  ('દહીં', 'दही', 'Curd', (SELECT id FROM material_group WHERE name_gu = 'ડેરી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('પનીર', 'पनीर', 'Paneer', (SELECT id FROM material_group WHERE name_gu = 'ડેરી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('માવો', 'मावा', 'Mawa (Khoya)', (SELECT id FROM material_group WHERE name_gu = 'ડેરી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ફ્રેશ ક્રીમ', 'फ्रेश क्रीम', 'Fresh Cream', (SELECT id FROM material_group WHERE name_gu = 'ડેરી'), (SELECT id FROM unit WHERE code = 'L'), NULL, NULL),
  ('ચીઝ', 'चीज़', 'Cheese', (SELECT id FROM material_group WHERE name_gu = 'ડેરી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('બટાકા', 'आलू', 'Potato', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 50),
  ('ડુંગળી', 'प्याज़', 'Onion', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 50),
  ('ટામેટાં', 'टमाटर', 'Tomato', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'crate'), 25),
  ('લીલા વટાણા', 'हरी मटर', 'Green Peas', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ભીંડા', 'भिंडी', 'Okra (Bhindi)', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('રીંગણ', 'बैंगन', 'Brinjal', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ફ્લાવર', 'फूलगोभी', 'Cauliflower', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કોબીજ', 'पत्तागोभी', 'Cabbage', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ગાજર', 'गाजर', 'Carrot', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કેપ્સીકમ', 'शिमला मिर्च', 'Capsicum', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('લીલાં મરચાં', 'हरी मिर्च', 'Green Chilli', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('આદુ', 'अदरक', 'Ginger', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('લસણ', 'लहसुन', 'Garlic', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('લીંબુ', 'नींबू', 'Lemon', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'pc'), NULL, NULL),
  ('કાકડી', 'खीरा', 'Cucumber', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કોથમીર', 'हरा धनिया', 'Coriander Leaves', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'bunch'), NULL, NULL),
  ('ફુદીનો', 'पुदीना', 'Mint Leaves', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'bunch'), NULL, NULL),
  ('મેથીની ભાજી', 'मेथी', 'Fenugreek Leaves', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'bunch'), NULL, NULL),
  ('ગુવાર', 'ग्वार फली', 'Cluster Beans', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('દૂધી', 'लौकी', 'Bottle Gourd', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ટીંડોરા', 'टिंडोरा', 'Ivy Gourd (Tindora)', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('બીટ', 'चुकंदर', 'Beetroot', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('મકાઈના દાણા', 'मक्के के दाने', 'Sweet Corn', (SELECT id FROM material_group WHERE name_gu = 'શાકભાજી'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કેળાં', 'केले', 'Banana', (SELECT id FROM material_group WHERE name_gu = 'ફળ'), (SELECT id FROM unit WHERE code = 'dz'), NULL, NULL),
  ('સફરજન', 'सेब', 'Apple', (SELECT id FROM material_group WHERE name_gu = 'ફળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('દ્રાક્ષ', 'अंगूर', 'Grapes', (SELECT id FROM material_group WHERE name_gu = 'ફળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('સીતાફળનો પલ્પ', 'सीताफल पल्प', 'Custard Apple Pulp', (SELECT id FROM material_group WHERE name_gu = 'ફળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કેરીનો રસ', 'आम रस', 'Mango Pulp', (SELECT id FROM material_group WHERE name_gu = 'ફળ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'can'), 3),
  ('મીઠું', 'नमक', 'Salt', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('હળદર', 'हल्दी', 'Turmeric Powder', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('લાલ મરચું પાવડર', 'लाल मिर्च पाउडर', 'Red Chilli Powder', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ધાણાજીરું', 'धनिया-जीरा पाउडर', 'Dhana-Jeeru Powder', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('જીરું', 'जीरा', 'Cumin Seeds', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('રાઈ', 'राई', 'Mustard Seeds', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('હિંગ', 'हींग', 'Asafoetida (Hing)', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ગરમ મસાલો', 'गरम मसाला', 'Garam Masala', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('એલચી', 'इलायची', 'Cardamom', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કેસર', 'केसर', 'Saffron', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('તજ', 'दालचीनी', 'Cinnamon', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('લવિંગ', 'लौंग', 'Cloves', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('મરી', 'काली मिर्च', 'Black Pepper', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કસૂરી મેથી', 'कसूरी मेथी', 'Kasuri Methi', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('આમચૂર', 'अमचूर', 'Amchur', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ચાટ મસાલો', 'चाट मसाला', 'Chaat Masala', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('પાઉંભાજી મસાલો', 'पाव भाजी मसाला', 'Pav Bhaji Masala', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('અજમો', 'अजवाइन', 'Ajwain', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('તલ', 'तिल', 'Sesame Seeds', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ખાવાનો સોડા', 'खाने का सोडा', 'Baking Soda', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('લીંબુના ફૂલ', 'साइट्रिक एसिड', 'Citric Acid', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('આમલી', 'इमली', 'Tamarind', (SELECT id FROM material_group WHERE name_gu = 'મસાલા'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કાજુ', 'काजू', 'Cashew', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('બદામ', 'बादाम', 'Almond', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('પિસ્તા', 'पिस्ता', 'Pistachio', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કિસમિસ', 'किशमिश', 'Raisins', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ખજૂર', 'खजूर', 'Dates', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ટોપરું', 'सूखा नारियल', 'Dry Coconut', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ચારોળી', 'चिरौंजी', 'Charoli', (SELECT id FROM material_group WHERE name_gu = 'સૂકો મેવો'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ખાંડ', 'चीनी', 'Sugar', (SELECT id FROM material_group WHERE name_gu = 'ખાંડ અને ગોળ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'bag'), 50),
  ('ગોળ', 'गुड़', 'Jaggery', (SELECT id FROM material_group WHERE name_gu = 'ખાંડ અને ગોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('દળેલી ખાંડ', 'पिसी चीनी', 'Powdered Sugar', (SELECT id FROM material_group WHERE name_gu = 'ખાંડ અને ગોળ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('પાપડ', 'पापड़', 'Papad', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('નૂડલ્સ', 'नूडल्स', 'Noodles', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ટોમેટો કેચપ', 'टमाटर केचप', 'Tomato Ketchup', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), (SELECT id FROM unit WHERE code = 'can'), 5),
  ('સોયા સોસ', 'सोया सॉस', 'Soy Sauce', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'L'), NULL, NULL),
  ('વિનેગર', 'सिरका', 'Vinegar', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'L'), NULL, NULL),
  ('અથાણું', 'अचार', 'Pickle', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('મુખવાસ', 'मुखवास', 'Mukhwas', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('ચાની ભૂકી', 'चाय पत्ती', 'Tea Leaves', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('કોફી', 'कॉफ़ी', 'Coffee', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL),
  ('પાઉં', 'पाव', 'Pav', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'pc'), NULL, NULL),
  ('બ્રેડ', 'ब्रेड', 'Bread', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'pkt'), NULL, NULL),
  ('આઈસક્રીમ', 'आइसक्रीम', 'Ice Cream', (SELECT id FROM material_group WHERE name_gu = 'પેકેટ માલ'), (SELECT id FROM unit WHERE code = 'L'), NULL, NULL),
  ('મિનરલ વૉટર બૉટલ 200ml', 'मिनरल वाटर बोतल 200ml', 'Mineral Water Bottle 200 ml', (SELECT id FROM material_group WHERE name_gu = 'પીણાં'), (SELECT id FROM unit WHERE code = 'btl'), (SELECT id FROM unit WHERE code = 'box'), 48),
  ('સોફ્ટ ડ્રિંક', 'सॉफ्ट ड्रिंक', 'Soft Drink', (SELECT id FROM material_group WHERE name_gu = 'પીણાં'), (SELECT id FROM unit WHERE code = 'btl'), (SELECT id FROM unit WHERE code = 'crate'), 24),
  ('પેપર ડીશ', 'पेपर प्लेट', 'Paper Plate', (SELECT id FROM material_group WHERE name_gu = 'ડિસ્પોઝેબલ'), (SELECT id FROM unit WHERE code = 'pc'), NULL, NULL),
  ('પેપર ગ્લાસ', 'पेपर गिलास', 'Paper Cup', (SELECT id FROM material_group WHERE name_gu = 'ડિસ્પોઝેબલ'), (SELECT id FROM unit WHERE code = 'pc'), NULL, NULL),
  ('ચમચી', 'चम्मच', 'Spoon (disposable)', (SELECT id FROM material_group WHERE name_gu = 'ડિસ્પોઝેબલ'), (SELECT id FROM unit WHERE code = 'pc'), NULL, NULL),
  ('ટિશ્યૂ પેપર', 'टिश्यू पेपर', 'Tissue Paper', (SELECT id FROM material_group WHERE name_gu = 'ડિસ્પોઝેબલ'), (SELECT id FROM unit WHERE code = 'pkt'), NULL, NULL),
  ('ગેસ સિલિન્ડર (19 કિલો)', 'गैस सिलेंडर (19 किलो)', 'Gas Cylinder (19 kg)', (SELECT id FROM material_group WHERE name_gu = 'ગેસ અને બળતણ'), (SELECT id FROM unit WHERE code = 'cyl'), NULL, NULL),
  ('કોલસો', 'कोयला', 'Charcoal', (SELECT id FROM material_group WHERE name_gu = 'ગેસ અને બળતણ'), (SELECT id FROM unit WHERE code = 'kg'), NULL, NULL);
