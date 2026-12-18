/// Returns the mastery ratio (0.0..=1.0) for a level.
pub fn mastery_ratio(total_items: u32, mastered_items: u32) -> f64 {
    if total_items == 0 {
        return 0.0;
    }
    (mastered_items.min(total_items) as f64) / (total_items as f64)
}

/// Returns true when mastered items meet or exceed the level's required threshold.
pub fn is_level_completed(total_items: u32, mastered_items: u32, min_mastery_ratio: f64) -> bool {
    if total_items == 0 {
        return false;
    }
    let threshold = min_mastery_ratio.clamp(0.0, 1.0);
    mastery_ratio(total_items, mastered_items) + f64::EPSILON >= threshold
}
