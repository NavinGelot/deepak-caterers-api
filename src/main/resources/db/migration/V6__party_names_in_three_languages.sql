-- Party name, locality and venue are typed in one language (usually English); the Gujarati and
-- Hindi versions are suggested by transliteration and can be edited. The PDF prints the version
-- of its own language and falls back to what was typed.
ALTER TABLE menu_order ADD COLUMN party_name_gu VARCHAR(150);
ALTER TABLE menu_order ADD COLUMN party_name_hi VARCHAR(150);
ALTER TABLE menu_order ADD COLUMN locality_gu   VARCHAR(150);
ALTER TABLE menu_order ADD COLUMN locality_hi   VARCHAR(150);
ALTER TABLE menu_order ADD COLUMN venue_gu      VARCHAR(250);
ALTER TABLE menu_order ADD COLUMN venue_hi      VARCHAR(250);
