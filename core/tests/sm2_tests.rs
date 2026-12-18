use englishlab_core::models::{ItemProgress, ItemType};
use englishlab_core::srs::sm2::{apply_sm2, is_due, DEFAULT_EASE_FACTOR, MIN_EASE_FACTOR, SECONDS_PER_DAY};

#[test]
fn first_correct_review_schedules_one_day_and_is_not_yet_mastered() {
    let base = ItemProgress::new(ItemType::Irregular, "irr_go".to_string());
    let now = 1_700_000_000;

    let next = apply_sm2(&base, 4, now);
    assert_eq!(next.repetitions, 1);
    assert_eq!(next.interval_days, 1);
    assert_eq!(next.correct_count, 1);
    assert_eq!(next.wrong_count, 0);
    assert!(!next.is_mastered);
    assert_eq!(next.next_review_at, now + SECONDS_PER_DAY);
    assert_eq!(next.last_reviewed_at, Some(now));
}

#[test]
fn second_correct_review_schedules_six_days_and_marks_mastered() {
    let base = ItemProgress::new(ItemType::Irregular, "irr_eat".to_string());
    let now = 1_700_000_000;

    let first = apply_sm2(&base, 5, now);
    let second = apply_sm2(&first, 4, now + SECONDS_PER_DAY);

    assert_eq!(second.repetitions, 2);
    assert_eq!(second.interval_days, 6);
    assert_eq!(second.correct_count, 2);
    assert!(second.is_mastered);
    assert!(second.ease_factor >= DEFAULT_EASE_FACTOR);
}

#[test]
fn failed_review_resets_repetitions_and_clears_mastery() {
    let mut item = ItemProgress::new(ItemType::Phrasal, "pv_give_up".to_string());
    item.repetitions = 3;
    item.interval_days = 15;
    item.is_mastered = true;
    let now = 1_700_000_000;

    let next = apply_sm2(&item, 1, now);
    assert_eq!(next.repetitions, 0);
    assert_eq!(next.interval_days, 1);
    assert_eq!(next.wrong_count, 1);
    assert!(!next.is_mastered);
    assert!(next.ease_factor >= MIN_EASE_FACTOR);
    assert!(!is_due(&next, now));
    assert!(is_due(&next, now + SECONDS_PER_DAY));
}

#[test]
fn ease_factor_never_drops_below_minimum() {
    let mut item = ItemProgress::new(ItemType::Irregular, "irr_write".to_string());
    let now = 1_700_000_000;
    for _ in 0..10 {
        item = apply_sm2(&item, 0, now);
    }
    assert!((item.ease_factor - MIN_EASE_FACTOR).abs() < f64::EPSILON);
}
