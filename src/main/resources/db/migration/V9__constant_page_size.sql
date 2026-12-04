-- File size of the fixed pages, shown on the Admin screen.
ALTER TABLE constant_page_set ADD COLUMN size_bytes INT;
UPDATE constant_page_set SET size_bytes = octet_length(content);
ALTER TABLE constant_page_set ALTER COLUMN size_bytes SET NOT NULL;
