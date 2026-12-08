-- Sample seed data for local development (F&B Customer Loyalty System)

INSERT INTO customer (id, customer_name, email, total_points, created_at) VALUES
    (1, 'Taro Yamada', 'taro.yamada@example.com', 150, CURRENT_TIMESTAMP - INTERVAL '400' DAY),
    (2, 'Hanako Sato', 'hanako.sato@example.com', 0, CURRENT_TIMESTAMP - INTERVAL '60' DAY),
    (3, 'Kenji Takahashi', 'kenji.takahashi@example.com', 0, CURRENT_TIMESTAMP - INTERVAL '30' DAY);

-- Purchase transactions:
-- 1) Completed historical transaction (already processed, expired > 12 months ago)
-- 2) Completed transaction (unprocessed, >= 100 yen)
-- 3) Completed transaction (unprocessed, < 100 yen -> 0 points)
-- 4) Cancelled transaction (must be ignored)
-- 5) Completed transaction for Hanako (unprocessed, 1,999 yen -> 19 points)
-- 6) Completed transaction for Kenji (unprocessed, 1,250 yen -> 12 points)
INSERT INTO purchase_transaction (id, customer_id, total_amount, status, transaction_date, points_processed) VALUES
    (1, 1, 15000.00, 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL '400' DAY, TRUE),
    (2, 1, 2500.00, 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL '10' DAY, FALSE),
    (3, 1, 99.00, 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL '5' DAY, FALSE),
    (4, 2, 5000.00, 'CANCELLED', CURRENT_TIMESTAMP - INTERVAL '4' DAY, FALSE),
    (5, 2, 1999.00, 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL '3' DAY, FALSE),
    (6, 3, 1250.00, 'COMPLETED', CURRENT_TIMESTAMP - INTERVAL '2' DAY, FALSE);

-- Existing point lot for Taro Yamada that is already expired (earned 400 days ago, expired 35 days ago)
INSERT INTO point_lot (id, customer_id, source_purchase_transaction_id, original_points, remaining_points, expires_at, created_at) VALUES
    (1, 1, 1, 150, 150, CURRENT_TIMESTAMP - INTERVAL '35' DAY, CURRENT_TIMESTAMP - INTERVAL '400' DAY);

INSERT INTO point_transaction (id, customer_id, purchase_transaction_id, points, type, created_at) VALUES
    (1, 1, 1, 150, 'EARN', CURRENT_TIMESTAMP - INTERVAL '400' DAY);

-- Reset identity sequences so subsequent inserts do not collide with seeded IDs
ALTER TABLE customer ALTER COLUMN id RESTART WITH 100;
ALTER TABLE purchase_transaction ALTER COLUMN id RESTART WITH 100;
ALTER TABLE point_lot ALTER COLUMN id RESTART WITH 100;
ALTER TABLE point_transaction ALTER COLUMN id RESTART WITH 100;
