CREATE INDEX idx_order_temple_date_status ON prasadam_order (temple_id, collection_date, status, placed_at, id);

CREATE INDEX idx_order_temple_phone ON prasadam_order (temple_id, phone, placed_at, id);
