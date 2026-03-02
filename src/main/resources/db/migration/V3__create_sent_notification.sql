CREATE TABLE sent_notification (
    id          SERIAL PRIMARY KEY,
    match_id    INTEGER NOT NULL,
    subscription_id INTEGER NOT NULL REFERENCES alert_subscription(id),
    sent_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    UNIQUE (match_id, subscription_id)
);

CREATE INDEX idx_sent_notif_match ON sent_notification (match_id);
