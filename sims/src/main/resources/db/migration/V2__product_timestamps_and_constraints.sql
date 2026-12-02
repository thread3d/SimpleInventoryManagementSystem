ALTER TABLE products ADD COLUMN created_at TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE products ADD COLUMN updated_at TIMESTAMP(6) WITH TIME ZONE;

UPDATE products SET created_at = CURRENT_TIMESTAMP WHERE created_at IS NULL;
UPDATE products SET updated_at = CURRENT_TIMESTAMP WHERE updated_at IS NULL;

ALTER TABLE products ALTER COLUMN created_at SET NOT NULL;
ALTER TABLE products ALTER COLUMN updated_at SET NOT NULL;

ALTER TABLE products ADD CONSTRAINT chk_products_price CHECK (price > 0);
ALTER TABLE products ADD CONSTRAINT chk_products_quantity CHECK (quantity >= 0);

ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_delta CHECK (delta <> 0);
ALTER TABLE stock_movements
    ADD CONSTRAINT chk_stock_movements_resulting_quantity CHECK (resulting_quantity >= 0);
