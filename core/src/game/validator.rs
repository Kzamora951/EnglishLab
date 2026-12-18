use crate::models::TriadValidation;

pub fn normalize_answer(input: &str) -> String {
    input
        .split_whitespace()
        .collect::<Vec<_>>()
        .join(" ")
        .to_ascii_lowercase()
}

pub fn validate_answer(expected: &str, attempt: &str) -> bool {
    let norm_expected = normalize_answer(expected);
    if norm_expected.is_empty() {
        return false;
    }
    norm_expected == normalize_answer(attempt)
}

pub fn validate_triad(
    expected_base: &str,
    attempt_base: &str,
    expected_past: &str,
    attempt_past: &str,
    expected_participle: &str,
    attempt_participle: &str,
) -> TriadValidation {
    let base_correct = validate_answer(expected_base, attempt_base);
    let past_correct = validate_answer(expected_past, attempt_past);
    let participle_correct = validate_answer(expected_participle, attempt_participle);

    TriadValidation {
        base_correct,
        past_correct,
        participle_correct,
        all_correct: base_correct && past_correct && participle_correct,
    }
}
