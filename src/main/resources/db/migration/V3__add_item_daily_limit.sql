ALTER TABLE prasadam_item ADD COLUMN daily_limit INT;

ALTER TABLE prasadam_item ADD CONSTRAINT ck_item_daily_limit_positive CHECK (daily_limit IS NULL OR daily_limit > 0);

CREATE INDEX idx_order_line_item_order ON order_line (item_id, order_id);
