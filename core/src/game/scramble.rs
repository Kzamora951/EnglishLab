use rand::rngs::StdRng;
use rand::seq::SliceRandom;
use rand::SeedableRng;

use crate::models::{LetterTile, ScrambledWord};

/// Builds a scrambled set of letter tiles for a single word or multi-word phrasal verb.
///
/// Spaces split `word_lengths` so the UI renders word boundaries without emitting space tiles.
/// Extra distractor letters are appended only if provided and marked with `is_distractor = true`.
pub fn scramble_word(target: &str, extra_letters: &str, seed: u64) -> ScrambledWord {
    let mut word_lengths = Vec::new();
    let mut tiles = Vec::new();
    let mut index: u32 = 0;

    for word in target.split_whitespace() {
        let letters: Vec<char> = word
            .chars()
            .filter(|c| c.is_alphabetic())
            .map(|c| c.to_ascii_lowercase())
            .collect();

        if !letters.is_empty() {
            word_lengths.push(letters.len() as u32);
            for ch in letters {
                tiles.push(LetterTile {
                    index,
                    ch: ch.to_string(),
                    is_distractor: false,
                });
                index += 1;
            }
        }
    }

    for ch in extra_letters
        .chars()
        .filter(|c| c.is_alphabetic())
        .map(|c| c.to_ascii_lowercase())
    {
        tiles.push(LetterTile {
            index,
            ch: ch.to_string(),
            is_distractor: true,
        });
        index += 1;
    }

    let mut rng = StdRng::seed_from_u64(seed);
    tiles.shuffle(&mut rng);

    // Avoid returning tiles in exact solution order when shuffling can change it.
    if tiles.len() > 1 {
        let expected: String = target
            .chars()
            .filter(|c| c.is_alphabetic())
            .map(|c| c.to_ascii_lowercase())
            .collect();
        let current: String = tiles.iter().map(|t| t.ch.as_str()).collect();
        if current.starts_with(&expected) && tiles.iter().any(|t| t.ch != tiles[0].ch) {
            tiles.rotate_left(1);
        }
    }

    for (pos, tile) in tiles.iter_mut().enumerate() {
        tile.index = pos as u32;
    }

    ScrambledWord {
        word_lengths,
        tiles,
    }
}
