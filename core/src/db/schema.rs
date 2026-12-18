pub const CATALOG_SCHEMA_SQL: &str = r#"
CREATE TABLE IF NOT EXISTS meta (
    key   TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS levels (
    id                INTEGER NOT NULL,
    module            TEXT NOT NULL CHECK (module IN ('irregular', 'phrasal')),
    title             TEXT NOT NULL,
    description       TEXT NOT NULL,
    min_mastery_ratio REAL NOT NULL DEFAULT 0.80,
    PRIMARY KEY (module, id)
);

CREATE TABLE IF NOT EXISTS irregular_verbs (
    id                 TEXT PRIMARY KEY,
    level_id           INTEGER NOT NULL,
    frequency_rank     INTEGER NOT NULL,
    base_form          TEXT NOT NULL,
    past_simple        TEXT NOT NULL,
    past_participle    TEXT NOT NULL,
    meaning_es         TEXT NOT NULL,
    image_path         TEXT NOT NULL,
    extra_letters      TEXT NOT NULL DEFAULT '',
    example_base       TEXT NOT NULL,
    example_base_es    TEXT NOT NULL,
    example_past       TEXT NOT NULL,
    example_past_es    TEXT NOT NULL,
    example_participle TEXT NOT NULL,
    example_part_es    TEXT NOT NULL,
    is_active          INTEGER NOT NULL DEFAULT 1
);

CREATE INDEX IF NOT EXISTS idx_irr_level_rank
    ON irregular_verbs (level_id, frequency_rank);

CREATE INDEX IF NOT EXISTS idx_irr_search
    ON irregular_verbs (base_form, past_simple, past_participle, meaning_es);

CREATE TABLE IF NOT EXISTS phrasal_verbs (
    id                TEXT PRIMARY KEY,
    level_id          INTEGER NOT NULL,
    frequency_rank    INTEGER NOT NULL,
    base_verb         TEXT NOT NULL,
    particle          TEXT NOT NULL,
    full_form         TEXT NOT NULL,
    meaning_es        TEXT NOT NULL,
    simple_equivalent TEXT NOT NULL,
    separability      TEXT NOT NULL CHECK (separability IN ('separable', 'inseparable', 'both')),
    formality         TEXT NOT NULL CHECK (formality IN ('informal', 'neutral', 'formal')),
    image_path        TEXT NOT NULL,
    extra_letters     TEXT NOT NULL DEFAULT '',
    example_en        TEXT NOT NULL,
    example_es        TEXT NOT NULL,
    is_active         INTEGER NOT NULL DEFAULT 1
);

CREATE INDEX IF NOT EXISTS idx_pv_base_verb
    ON phrasal_verbs (base_verb, frequency_rank);

CREATE INDEX IF NOT EXISTS idx_pv_particle
    ON phrasal_verbs (particle, frequency_rank);

CREATE INDEX IF NOT EXISTS idx_pv_level_rank
    ON phrasal_verbs (level_id, frequency_rank);

CREATE INDEX IF NOT EXISTS idx_pv_search
    ON phrasal_verbs (full_form, meaning_es, simple_equivalent);
"#;

pub const PROGRESS_SCHEMA_SQL: &str = r#"
CREATE TABLE IF NOT EXISTS user_profile (
    id                      INTEGER PRIMARY KEY CHECK (id = 1),
    daily_goal_minutes      INTEGER NOT NULL DEFAULT 15,
    current_irregular_level INTEGER NOT NULL DEFAULT 1,
    current_phrasal_level   INTEGER NOT NULL DEFAULT 1,
    streak_days             INTEGER NOT NULL DEFAULT 0,
    last_study_date         TEXT
);

CREATE TABLE IF NOT EXISTS item_progress (
    item_type        TEXT NOT NULL CHECK (item_type IN ('irregular', 'phrasal')),
    item_id          TEXT NOT NULL,
    repetitions      INTEGER NOT NULL DEFAULT 0,
    interval_days    INTEGER NOT NULL DEFAULT 0,
    ease_factor      REAL NOT NULL DEFAULT 2.5,
    next_review_at   INTEGER NOT NULL DEFAULT 0,
    last_reviewed_at INTEGER,
    correct_count    INTEGER NOT NULL DEFAULT 0,
    wrong_count      INTEGER NOT NULL DEFAULT 0,
    is_favorite      INTEGER NOT NULL DEFAULT 0,
    is_mastered      INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (item_type, item_id)
);

CREATE INDEX IF NOT EXISTS idx_progress_due
    ON item_progress (item_type, next_review_at);

CREATE INDEX IF NOT EXISTS idx_progress_fav
    ON item_progress (is_favorite, item_type);

CREATE TABLE IF NOT EXISTS review_logs (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    item_type   TEXT NOT NULL CHECK (item_type IN ('irregular', 'phrasal')),
    item_id     TEXT NOT NULL,
    quality     INTEGER NOT NULL CHECK (quality BETWEEN 0 AND 5),
    duration_ms INTEGER NOT NULL DEFAULT 0,
    reviewed_at INTEGER NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_review_logs_date
    ON review_logs (reviewed_at);

CREATE TABLE IF NOT EXISTS daily_widget (
    date_key  TEXT PRIMARY KEY,
    item_type TEXT NOT NULL CHECK (item_type IN ('irregular', 'phrasal')),
    item_id   TEXT NOT NULL
);

INSERT OR IGNORE INTO user_profile (id, daily_goal_minutes, current_irregular_level, current_phrasal_level, streak_days)
VALUES (1, 15, 1, 1, 0);
"#;
