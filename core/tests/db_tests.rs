use englishlab_core::db::catalog::CatalogDb;
use englishlab_core::db::progress::ProgressDb;
use englishlab_core::db::schema::CATALOG_SCHEMA_SQL;
use englishlab_core::models::ItemType;
use englishlab_core::EnglishLabEngine;
use rusqlite::Connection;
use tempfile::tempdir;

fn seed_catalog(conn: &Connection, catalog_version: &str) {
    conn.execute_batch(CATALOG_SCHEMA_SQL).unwrap();
    conn.execute(
        "INSERT OR REPLACE INTO meta (key, value) VALUES ('schema_version', '1')",
        [],
    )
    .unwrap();
    conn.execute(
        "INSERT OR REPLACE INTO meta (key, value) VALUES ('catalog_version', ?1)",
        [catalog_version],
    )
    .unwrap();
    conn.execute(
        "INSERT OR REPLACE INTO levels (id, module, title, description, min_mastery_ratio)
         VALUES (1, 'irregular', 'Nivel 1', 'Basicos', 0.8)",
        [],
    )
    .unwrap();
    conn.execute(
        "INSERT OR REPLACE INTO irregular_verbs (
            id, level_id, frequency_rank, base_form, past_simple, past_participle,
            meaning_es, image_path, extra_letters, example_base, example_base_es,
            example_past, example_past_es, example_participle, example_part_es, is_active
        ) VALUES (
            'irr_go', 1, 1, 'go', 'went', 'gone', 'ir', 'irregular/go.webp', 'a',
            'I go home.', 'Voy a casa.', 'I went home.', 'Fui a casa.',
            'I have gone home.', 'Me he ido a casa.', 1
        )",
        [],
    )
    .unwrap();
    conn.execute(
        "INSERT OR REPLACE INTO phrasal_verbs (
            id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
            simple_equivalent, separability, formality, image_path, extra_letters,
            example_en, example_es, is_active
        ) VALUES (
            'pv_give_up', 1, 1, 'give', 'up', 'give up', 'rendirse', 'quit',
            'separable', 'informal', 'phrasal/give_up.webp', 'x',
            'Never give up.', 'Nunca te rindas.', 1
        )",
        [],
    )
    .unwrap();
}

#[test]
fn catalog_queries_and_dictionary_search_work() {
    let catalog = CatalogDb::open_in_memory().unwrap();
    seed_catalog(catalog.connection(), "1");

    assert_eq!(catalog.get_catalog_version().unwrap(), 1);
    assert_eq!(catalog.get_irregular_verbs_by_level(1).unwrap().len(), 1);
    assert_eq!(catalog.get_phrasal_verbs_by_base("give").unwrap().len(), 1);
    assert_eq!(catalog.get_phrasal_verbs_by_particle("UP").unwrap().len(), 1);
    assert_eq!(catalog.list_base_verbs().unwrap(), vec!["give"]);
    assert_eq!(catalog.list_particles().unwrap(), vec!["up"]);

    let results = catalog.search_dictionary("quit", 10).unwrap();
    assert_eq!(results.len(), 1);
    assert_eq!(results[0].id, "pv_give_up");
}

#[test]
fn progress_db_tracks_favorites_and_due_items() {
    let progress = ProgressDb::open_in_memory().unwrap();
    let profile = progress.get_profile().unwrap();
    assert_eq!(profile.daily_goal_minutes, 15);

    let fav = progress.toggle_favorite(ItemType::Irregular, "irr_go").unwrap();
    assert!(fav);
    assert_eq!(progress.get_favorites(None).unwrap().len(), 1);

    let now = 1_700_000_000;
    progress
        .record_review(ItemType::Irregular, "irr_go", 1, 4500, now)
        .unwrap();
    let due = progress
        .get_due_items(ItemType::Irregular, now + 90_000, 10)
        .unwrap();
    assert_eq!(due.len(), 1);
    assert_eq!(due[0].item_id, "irr_go");
}

#[test]
fn reloading_catalog_preserves_progress_db() {
    let dir = tempdir().unwrap();
    let catalog_v1 = dir.path().join("catalog_v1.db");
    let catalog_v2 = dir.path().join("catalog_v2.db");
    let progress_path = dir.path().join("progress.db");

    {
        let conn = Connection::open(&catalog_v1).unwrap();
        seed_catalog(&conn, "1");
    }
    {
        let conn = Connection::open(&catalog_v2).unwrap();
        seed_catalog(&conn, "2");
    }

    let engine = EnglishLabEngine::open(
        catalog_v1.to_string_lossy().to_string(),
        progress_path.to_string_lossy().to_string(),
    )
    .unwrap();

    engine
        .record_review(ItemType::Irregular, "irr_go".to_string(), 5, 3000, 1_700_000_000)
        .unwrap();
    assert_eq!(engine.get_catalog_version().unwrap(), 1);

    engine
        .reload_catalog(catalog_v2.to_string_lossy().to_string())
        .unwrap();
    assert_eq!(engine.get_catalog_version().unwrap(), 2);

    let due = engine
        .get_due_items(ItemType::Irregular, 1_700_200_000, 10)
        .unwrap();
    assert_eq!(due.len(), 1);
    assert_eq!(due[0].item_id, "irr_go");
    assert_eq!(due[0].correct_count, 1);
}

#[test]
fn new_direct_lookups_and_home_counts_work() {
    let dir = tempdir().unwrap();
    let catalog_path = dir.path().join("catalog.db");
    let progress_path = dir.path().join("progress.db");
    {
        let conn = Connection::open(&catalog_path).unwrap();
        seed_catalog(&conn, "1");
    }

    let engine = EnglishLabEngine::open(
        catalog_path.to_string_lossy().to_string(),
        progress_path.to_string_lossy().to_string(),
    )
    .unwrap();

    assert_eq!(engine.get_all_phrasal_verbs().unwrap().len(), 1);
    assert_eq!(engine.get_irregular_verb("irr_go".to_string()).unwrap().unwrap().base_form, "go");
    assert_eq!(engine.get_phrasal_verb("pv_give_up".to_string()).unwrap().unwrap().full_form, "give up");
    assert!(engine.get_irregular_verb("missing".to_string()).unwrap().is_none());

    let now = 1_700_000_000;
    engine.toggle_favorite(ItemType::Irregular, "irr_go".to_string()).unwrap();
    let fav_only_counts = engine.get_home_counts(now + 90_000).unwrap();
    assert_eq!(fav_only_counts.favorites_count, 1);
    assert_eq!(fav_only_counts.due_count, 0);
    assert!(engine.get_due_items(ItemType::Irregular, now + 90_000, 10).unwrap().is_empty());

    engine.record_review(ItemType::Irregular, "irr_go".to_string(), 1, 1000, now).unwrap();

    let counts = engine.get_home_counts(now + 90_000).unwrap();
    assert_eq!(counts.favorites_count, 1);
    assert_eq!(counts.due_count, 1);
}
