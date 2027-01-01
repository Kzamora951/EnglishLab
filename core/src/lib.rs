pub mod db;
pub mod error;
pub mod game;
pub mod models;
pub mod ota;
pub mod srs;

use std::sync::Mutex;

use db::catalog::CatalogDb;
use db::progress::ProgressDb;
use error::{CoreError, CoreResult};
use game::levels::{is_level_completed, mastery_ratio};
use models::{
    DailyWidgetItem, HomeCounts, IrregularVerb, ItemProgress, ItemType, LevelStatus,
    LocalImageState, OtaPlan, PhrasalVerb, ScrambledWord, SearchResult, TriadValidation,
    UserProfile,
};

uniffi::setup_scaffolding!();

#[derive(uniffi::Object)]
pub struct EnglishLabEngine {
    catalog: Mutex<CatalogDb>,
    progress: Mutex<ProgressDb>,
}

#[uniffi::export]
impl EnglishLabEngine {
    #[uniffi::constructor]
    pub fn open(catalog_db_path: String, progress_db_path: String) -> CoreResult<Self> {
        let catalog = CatalogDb::open_readonly(&catalog_db_path)?;
        let progress = ProgressDb::open(&progress_db_path)?;
        Ok(Self {
            catalog: Mutex::new(catalog),
            progress: Mutex::new(progress),
        })
    }

    pub fn reload_catalog(&self, catalog_db_path: String) -> CoreResult<()> {
        let new_catalog = CatalogDb::open_readonly(&catalog_db_path)?;
        if !new_catalog.verify_integrity()? {
            return Err(CoreError::Integrity(
                "Catalog integrity check failed".to_string(),
            ));
        }
        let mut guard = self
            .catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?;
        *guard = new_catalog;
        Ok(())
    }

    pub fn get_catalog_version(&self) -> CoreResult<u32> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_catalog_version()
    }

    pub fn get_schema_version(&self) -> CoreResult<u32> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_schema_version()
    }

    pub fn get_profile(&self) -> CoreResult<UserProfile> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .get_profile()
    }

    pub fn set_daily_goal(&self, minutes: i32) -> CoreResult<()> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .set_daily_goal(minutes)
    }

    pub fn get_level_statuses(&self, module: ItemType) -> CoreResult<Vec<LevelStatus>> {
        let level_items = {
            let catalog = self
                .catalog
                .lock()
                .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?;
            let levels = catalog.get_levels(module)?;
            let mut items = Vec::with_capacity(levels.len());
            for level in levels {
                let ids = catalog.list_item_ids_in_level(module, level.id)?;
                items.push((level, ids));
            }
            items
        };

        let progress = self
            .progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?;

        let mut statuses = Vec::with_capacity(level_items.len());
        let mut previous_completed = true;

        for (level, ids) in level_items {
            let total_items = ids.len() as u32;
            let mastered_items = progress.count_mastered_in_ids(module, &ids)?;
            let ratio = mastery_ratio(total_items, mastered_items);
            let is_completed =
                is_level_completed(total_items, mastered_items, level.min_mastery_ratio);
            let is_unlocked = level.id == 1 || previous_completed;

            statuses.push(LevelStatus {
                level,
                total_items,
                mastered_items,
                mastery_ratio: ratio,
                is_unlocked,
                is_completed,
            });
            previous_completed = is_completed;
        }

        Ok(statuses)
    }

    pub fn get_irregular_verbs_by_level(&self, level_id: i32) -> CoreResult<Vec<IrregularVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_irregular_verbs_by_level(level_id)
    }

    pub fn get_irregular_verb(&self, id: String) -> CoreResult<Option<IrregularVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_irregular_verb(&id)
    }

    pub fn get_all_phrasal_verbs(&self) -> CoreResult<Vec<PhrasalVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_all_phrasal_verbs()
    }

    pub fn get_phrasal_verb(&self, id: String) -> CoreResult<Option<PhrasalVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_phrasal_verb(&id)
    }

    pub fn get_home_counts(&self, now_epoch: i64) -> CoreResult<HomeCounts> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .count_home_stats(now_epoch)
    }

    pub fn get_phrasal_verbs_by_level(&self, level_id: i32) -> CoreResult<Vec<PhrasalVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_phrasal_verbs_by_level(level_id)
    }

    pub fn get_phrasal_verbs_by_base(&self, base_verb: String) -> CoreResult<Vec<PhrasalVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_phrasal_verbs_by_base(&base_verb)
    }

    pub fn get_phrasal_verbs_by_particle(&self, particle: String) -> CoreResult<Vec<PhrasalVerb>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .get_phrasal_verbs_by_particle(&particle)
    }

    pub fn list_base_verbs(&self) -> CoreResult<Vec<String>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .list_base_verbs()
    }

    pub fn list_particles(&self) -> CoreResult<Vec<String>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .list_particles()
    }

    pub fn search_dictionary(&self, query: String, limit: u32) -> CoreResult<Vec<SearchResult>> {
        self.catalog
            .lock()
            .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?
            .search_dictionary(&query, limit)
    }

    pub fn record_review(
        &self,
        item_type: ItemType,
        item_id: String,
        quality: u8,
        duration_ms: i64,
        now_epoch: i64,
    ) -> CoreResult<ItemProgress> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .record_review(item_type, &item_id, quality, duration_ms, now_epoch)
    }

    pub fn toggle_favorite(&self, item_type: ItemType, item_id: String) -> CoreResult<bool> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .toggle_favorite(item_type, &item_id)
    }

    pub fn get_favorites(&self, item_type: Option<ItemType>) -> CoreResult<Vec<ItemProgress>> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .get_favorites(item_type)
    }

    pub fn get_due_items(
        &self,
        item_type: ItemType,
        now_epoch: i64,
        limit: u32,
    ) -> CoreResult<Vec<ItemProgress>> {
        self.progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?
            .get_due_items(item_type, now_epoch, limit)
    }

    pub fn get_or_assign_daily_widget(
        &self,
        date_key: String,
        seed: u64,
    ) -> CoreResult<Option<DailyWidgetItem>> {
        {
            let progress = self
                .progress
                .lock()
                .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?;
            if let Some(existing) = progress.get_daily_widget(&date_key)? {
                return Ok(Some(existing));
            }
        }

        let items = {
            let catalog = self
                .catalog
                .lock()
                .map_err(|_| CoreError::LockPoisoned("catalog".to_string()))?;
            catalog.list_all_active_items()?
        };
        if items.is_empty() {
            return Ok(None);
        }
        let idx = (seed as usize) % items.len();
        let (item_type, item_id) = items[idx].clone();
        let widget = DailyWidgetItem {
            date_key,
            item_type,
            item_id,
        };
        let progress = self
            .progress
            .lock()
            .map_err(|_| CoreError::LockPoisoned("progress".to_string()))?;
        progress.set_daily_widget(&widget)?;
        Ok(Some(widget))
    }
}

#[uniffi::export]
pub fn scramble_word(target: String, extra_letters: String, seed: u64) -> ScrambledWord {
    game::scramble::scramble_word(&target, &extra_letters, seed)
}

#[uniffi::export]
pub fn validate_answer(expected: String, attempt: String) -> bool {
    game::validator::validate_answer(&expected, &attempt)
}

#[uniffi::export]
pub fn validate_triad(
    expected_base: String,
    attempt_base: String,
    expected_past: String,
    attempt_past: String,
    expected_participle: String,
    attempt_participle: String,
) -> TriadValidation {
    game::validator::validate_triad(
        &expected_base,
        &attempt_base,
        &expected_past,
        &attempt_past,
        &expected_participle,
        &attempt_participle,
    )
}

#[uniffi::export]
pub fn plan_ota_update(
    local_catalog_version: u32,
    local_schema_version: u32,
    app_version_code: u32,
    manifest_json: String,
    local_images: Vec<LocalImageState>,
) -> CoreResult<OtaPlan> {
    let remote = ota::version::parse_manifest(&manifest_json)?;
    Ok(ota::version::evaluate_ota_update(
        local_catalog_version,
        local_schema_version,
        app_version_code,
        &remote,
        &local_images,
    ))
}

#[uniffi::export]
pub fn is_newer_app_version(current_version: String, remote_tag: String) -> bool {
    ota::version::is_newer_semver(&current_version, &remote_tag)
}
