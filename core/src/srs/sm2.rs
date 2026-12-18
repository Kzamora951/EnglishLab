use crate::models::{ItemProgress, ItemType};

pub const MIN_EASE_FACTOR: f64 = 1.3;
pub const DEFAULT_EASE_FACTOR: f64 = 2.5;
pub const SECONDS_PER_DAY: i64 = 86_400;
pub const MASTERED_MIN_REPETITIONS: i32 = 2;
pub const MASTERED_MIN_INTERVAL_DAYS: i32 = 6;

impl ItemProgress {
    pub fn new(item_type: ItemType, item_id: String) -> Self {
        Self {
            item_type,
            item_id,
            repetitions: 0,
            interval_days: 0,
            ease_factor: DEFAULT_EASE_FACTOR,
            next_review_at: 0,
            last_reviewed_at: None,
            correct_count: 0,
            wrong_count: 0,
            is_favorite: false,
            is_mastered: false,
        }
    }
}

/// Applies a lightweight SM-2 update to an item's spaced repetition state.
///
/// Quality scale (0..=5):
/// - 0..=2: failed recall (resets repetitions and schedules short retry).
/// - 3..=5: successful recall (advances interval and updates ease factor).
pub fn apply_sm2(current: &ItemProgress, quality: u8, now_epoch: i64) -> ItemProgress {
    let q = quality.min(5) as i32;
    let mut next = current.clone();

    if q < 3 {
        next.repetitions = 0;
        next.interval_days = 1;
        next.wrong_count += 1;
        next.is_mastered = false;
    } else {
        next.interval_days = match next.repetitions {
            0 => 1,
            1 => 6,
            _ => ((next.interval_days as f64) * next.ease_factor).round().max(1.0) as i32,
        };
        next.repetitions += 1;
        next.correct_count += 1;
        next.is_mastered = is_mastered_state(next.repetitions, next.interval_days);
    }

    let delta = 0.1 - (5 - q) as f64 * (0.08 + (5 - q) as f64 * 0.02);
    next.ease_factor = (next.ease_factor + delta).max(MIN_EASE_FACTOR);
    next.last_reviewed_at = Some(now_epoch);
    next.next_review_at = now_epoch + (next.interval_days as i64) * SECONDS_PER_DAY;

    next
}

pub fn is_mastered_state(repetitions: i32, interval_days: i32) -> bool {
    repetitions >= MASTERED_MIN_REPETITIONS && interval_days >= MASTERED_MIN_INTERVAL_DAYS
}

pub fn is_due(progress: &ItemProgress, now_epoch: i64) -> bool {
    progress.next_review_at <= now_epoch
}
