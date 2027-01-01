use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, uniffi::Enum)]
pub enum ItemType {
    Irregular,
    Phrasal,
}

impl ItemType {
    pub fn as_str(&self) -> &'static str {
        match self {
            Self::Irregular => "irregular",
            Self::Phrasal => "phrasal",
        }
    }

    pub fn from_db(value: &str) -> Option<Self> {
        match value {
            "irregular" => Some(Self::Irregular),
            "phrasal" => Some(Self::Phrasal),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, uniffi::Enum)]
pub enum Separability {
    Separable,
    Inseparable,
    Both,
}

impl Separability {
    pub fn from_db(value: &str) -> Option<Self> {
        match value {
            "separable" => Some(Self::Separable),
            "inseparable" => Some(Self::Inseparable),
            "both" => Some(Self::Both),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, uniffi::Enum)]
pub enum Formality {
    Informal,
    Neutral,
    Formal,
}

impl Formality {
    pub fn from_db(value: &str) -> Option<Self> {
        match value {
            "informal" => Some(Self::Informal),
            "neutral" => Some(Self::Neutral),
            "formal" => Some(Self::Formal),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct LevelInfo {
    pub id: i32,
    pub module: ItemType,
    pub title: String,
    pub description: String,
    pub min_mastery_ratio: f64,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct LevelStatus {
    pub level: LevelInfo,
    pub total_items: u32,
    pub mastered_items: u32,
    pub mastery_ratio: f64,
    pub is_unlocked: bool,
    pub is_completed: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct IrregularVerb {
    pub id: String,
    pub level_id: i32,
    pub frequency_rank: i32,
    pub base_form: String,
    pub past_simple: String,
    pub past_participle: String,
    pub meaning_es: String,
    pub image_path: String,
    pub extra_letters: String,
    pub example_base: String,
    pub example_base_es: String,
    pub example_past: String,
    pub example_past_es: String,
    pub example_participle: String,
    pub example_part_es: String,
    pub is_active: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct PhrasalVerb {
    pub id: String,
    pub level_id: i32,
    pub frequency_rank: i32,
    pub base_verb: String,
    pub particle: String,
    pub full_form: String,
    pub meaning_es: String,
    pub simple_equivalent: String,
    pub separability: Separability,
    pub formality: Formality,
    pub image_path: String,
    pub extra_letters: String,
    pub example_en: String,
    pub example_es: String,
    pub is_active: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct SearchResult {
    pub item_type: ItemType,
    pub id: String,
    pub title: String,
    pub subtitle: String,
    pub meaning_es: String,
    pub image_path: String,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct ItemProgress {
    pub item_type: ItemType,
    pub item_id: String,
    pub repetitions: i32,
    pub interval_days: i32,
    pub ease_factor: f64,
    pub next_review_at: i64,
    pub last_reviewed_at: Option<i64>,
    pub correct_count: i32,
    pub wrong_count: i32,
    pub is_favorite: bool,
    pub is_mastered: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct UserProfile {
    pub daily_goal_minutes: i32,
    pub current_irregular_level: i32,
    pub current_phrasal_level: i32,
    pub streak_days: i32,
    pub last_study_date: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct DailyWidgetItem {
    pub date_key: String,
    pub item_type: ItemType,
    pub item_id: String,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct HomeCounts {
    pub due_count: u32,
    pub favorites_count: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct LetterTile {
    pub index: u32,
    pub ch: String,
    pub is_distractor: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ScrambledWord {
    pub word_lengths: Vec<u32>,
    pub tiles: Vec<LetterTile>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TriadValidation {
    pub base_correct: bool,
    pub past_correct: bool,
    pub participle_correct: bool,
    pub all_correct: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, uniffi::Record)]
pub struct CatalogAsset {
    pub url: String,
    pub sha256: String,
    pub size_bytes: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, uniffi::Record)]
pub struct ImageAsset {
    pub path: String,
    pub url: String,
    pub sha256: String,
    pub size_bytes: u64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize, uniffi::Record)]
pub struct Manifest {
    pub schema_version: u32,
    pub catalog_version: u32,
    pub min_app_version_code: u32,
    pub published_at: String,
    pub notes: String,
    pub catalog: CatalogAsset,
    pub images: Vec<ImageAsset>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct LocalImageState {
    pub path: String,
    pub sha256: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum OtaDecision {
    UpToDate,
    UpdateAvailable,
    RequiresAppUpdate,
    IncompatibleSchema,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct OtaPlan {
    pub decision: OtaDecision,
    pub download_catalog: bool,
    pub images_to_download: Vec<ImageAsset>,
    pub reason: String,
}
