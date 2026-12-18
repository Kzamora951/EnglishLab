use englishlab_core::game::levels::{is_level_completed, mastery_ratio};
use englishlab_core::game::scramble::scramble_word;
use englishlab_core::game::validator::{validate_answer, validate_triad};

#[test]
fn scramble_phrasal_verb_preserves_word_lengths_and_removes_spaces() {
    let scrambled = scramble_word("give up", "x", 42);
    assert_eq!(scrambled.word_lengths, vec![4, 2]);
    assert_eq!(scrambled.tiles.len(), 7);
    assert_eq!(scrambled.tiles.iter().filter(|t| t.is_distractor).count(), 1);
    assert!(scrambled.tiles.iter().all(|t| t.ch != " "));

    let mut indices: Vec<u32> = scrambled.tiles.iter().map(|t| t.index).collect();
    indices.sort();
    assert_eq!(indices, vec![0, 1, 2, 3, 4, 5, 6]);
}

#[test]
fn scramble_is_deterministic_for_same_seed() {
    let a = scramble_word("written", "ab", 99);
    let b = scramble_word("written", "ab", 99);
    assert_eq!(a, b);
}

#[test]
fn validate_answer_ignores_case_and_extra_whitespace() {
    assert!(validate_answer("give up", "  GIVE   up "));
    assert!(!validate_answer("give up", "give out"));
    assert!(!validate_answer("", ""));
}

#[test]
fn validate_triad_reports_each_form_independently() {
    let res = validate_triad("go", "go", "went", "wented", "gone", "GONE");
    assert!(res.base_correct);
    assert!(!res.past_correct);
    assert!(res.participle_correct);
    assert!(!res.all_correct);
}

#[test]
fn level_completion_respects_threshold() {
    assert!((mastery_ratio(10, 8) - 0.8).abs() < f64::EPSILON);
    assert!(is_level_completed(10, 8, 0.8));
    assert!(!is_level_completed(10, 7, 0.8));
    assert!(!is_level_completed(0, 0, 0.8));
}
