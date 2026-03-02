-- Add notification channel support (strategy pattern)
ALTER TABLE alert_subscription ADD COLUMN channel_type VARCHAR(20) NOT NULL DEFAULT 'TELEGRAM';
ALTER TABLE alert_subscription RENAME COLUMN email TO destination;

-- Rebuild partial index with new column name
DROP INDEX idx_alert_sub_team;
CREATE INDEX idx_alert_sub_team ON alert_subscription (team_id) WHERE active = TRUE;
