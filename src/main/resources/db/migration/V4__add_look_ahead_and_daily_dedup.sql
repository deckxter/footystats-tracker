-- Add look-ahead days setting to subscriptions (0 = today only, up to 7)
ALTER TABLE alert_subscription
    ADD COLUMN look_ahead_days SMALLINT NOT NULL DEFAULT 0;

-- Add sent_date for daily dedup (one notification per match+subscription per day)
ALTER TABLE sent_notification
    ADD COLUMN sent_date DATE;

-- Backfill sent_date from existing sent_at timestamps
UPDATE sent_notification
   SET sent_date = CAST(sent_at AT TIME ZONE 'UTC' AS DATE)
 WHERE sent_date IS NULL;

-- Make sent_date NOT NULL after backfill
ALTER TABLE sent_notification
    ALTER COLUMN sent_date SET NOT NULL;

-- Drop old permanent dedup constraint
ALTER TABLE sent_notification
    DROP CONSTRAINT sent_notification_match_id_subscription_id_key;

-- Create new daily dedup constraint
ALTER TABLE sent_notification
    ADD CONSTRAINT uq_sent_notification_daily UNIQUE (match_id, subscription_id, sent_date);

-- Index on sent_date for cleanup queries
CREATE INDEX idx_sent_notification_date ON sent_notification (sent_date);
