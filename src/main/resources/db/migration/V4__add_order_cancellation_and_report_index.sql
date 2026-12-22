ALTER TABLE prasadam_order ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_order_temple_placed_at ON prasadam_order (temple_id, placed_at, status);

ALTER TABLE order_line ADD COLUMN item_name VARCHAR(100);

UPDATE order_line SET item_name = (SELECT i.name FROM prasadam_item i WHERE i.id = order_line.item_id);

ALTER TABLE order_line ALTER COLUMN item_name SET NOT NULL;
