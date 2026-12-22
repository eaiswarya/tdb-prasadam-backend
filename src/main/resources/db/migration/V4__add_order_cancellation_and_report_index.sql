ALTER TABLE prasadam_order ADD COLUMN cancelled_at TIMESTAMP WITH TIME ZONE;

CREATE INDEX idx_order_temple_placed_at ON prasadam_order (temple_id, placed_at, status);
