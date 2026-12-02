ALTER TABLE stock_movements ADD COLUMN movement_type VARCHAR(32) NOT NULL DEFAULT 'ADJUSTMENT';
ALTER TABLE stock_movements ADD COLUMN actor VARCHAR(100) NOT NULL DEFAULT 'system';
ALTER TABLE stock_movements ADD COLUMN idempotency_key VARCHAR(100);

ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIPT', 'SALE', 'ADJUSTMENT', 'RETURN'));

CREATE UNIQUE INDEX uk_stock_movements_idempotency_key
    ON stock_movements (idempotency_key);
