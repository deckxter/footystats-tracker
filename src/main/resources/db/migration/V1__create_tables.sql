-- Matches fetched from FootyStats
CREATE TABLE match (
    id            SERIAL PRIMARY KEY,
    fs_match_id   BIGINT UNIQUE NOT NULL,
    home_team     VARCHAR(100) NOT NULL,
    away_team     VARCHAR(100) NOT NULL,
    home_goals    INT,
    away_goals    INT,
    status        VARCHAR(20) NOT NULL,    -- incomplete, complete
    kickoff_utc   TIMESTAMPTZ NOT NULL,
    league_name   VARCHAR(100),
    raw_json      JSONB,
    fetched_at    TIMESTAMPTZ DEFAULT NOW(),
    updated_at    TIMESTAMPTZ DEFAULT NOW()
);

-- Teams the user wants to track
CREATE TABLE tracked_team (
    id            SERIAL PRIMARY KEY,
    team_name     VARCHAR(100) NOT NULL,
    fs_team_id    BIGINT,
    created_at    TIMESTAMPTZ DEFAULT NOW()
);

-- Email alert subscriptions
CREATE TABLE alert_subscription (
    id            SERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    team_id       INT REFERENCES tracked_team(id) ON DELETE CASCADE,
    active        BOOLEAN DEFAULT TRUE,
    created_at    TIMESTAMPTZ DEFAULT NOW()
);

CREATE INDEX idx_match_fs_id ON match (fs_match_id);
CREATE INDEX idx_match_status_kickoff ON match (status, kickoff_utc);
CREATE INDEX idx_tracked_team_name ON tracked_team (team_name);
CREATE INDEX idx_alert_sub_team ON alert_subscription (team_id) WHERE active = TRUE;
