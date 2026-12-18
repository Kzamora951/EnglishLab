use std::fs;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

use englishlab_core::db::schema::CATALOG_SCHEMA_SQL;
use englishlab_core::models::{CatalogAsset, ImageAsset, Manifest};
use rusqlite::{params, Connection};
use serde::Deserialize;
use sha2::{Digest, Sha256};

const BASE_OTA_URL: &str = "https://kzamora951.github.io/EnglishLab/data";
const SCHEMA_VERSION: u32 = 1;

#[derive(Debug, Deserialize)]
struct LevelInput {
    id: i32,
    module: String,
    title: String,
    description: String,
    min_mastery_ratio: f64,
}

#[derive(Debug, Deserialize)]
struct IrregularInput {
    id: String,
    level_id: i32,
    frequency_rank: i32,
    base_form: String,
    past_simple: String,
    past_participle: String,
    meaning_es: String,
    image_path: String,
    extra_letters: String,
    example_base: String,
    example_base_es: String,
    example_past: String,
    example_past_es: String,
    example_participle: String,
    example_part_es: String,
}

#[derive(Debug, Deserialize)]
struct PhrasalInput {
    id: String,
    level_id: i32,
    frequency_rank: i32,
    base_verb: String,
    particle: String,
    full_form: String,
    meaning_es: String,
    simple_equivalent: String,
    separability: String,
    formality: String,
    image_path: String,
    extra_letters: String,
    example_en: String,
    example_es: String,
}

struct CliArgs {
    source_dir: PathBuf,
    output_dir: PathBuf,
    catalog_version: u32,
    min_app_version_code: u32,
    notes: String,
}

fn parse_args() -> CliArgs {
    let mut source_dir = PathBuf::from("../tools/source");
    let mut output_dir = PathBuf::from("../data");
    let mut catalog_version: u32 = 1;
    let mut min_app_version_code: u32 = 1;
    let mut notes = "Catalogo inicial con niveles 1 y 2 de verbos irregulares y phrasal verbs.".to_string();

    let args: Vec<String> = std::env::args().skip(1).collect();
    let mut i = 0;
    while i < args.len() {
        match args[i].as_str() {
            "--source" if i + 1 < args.len() => {
                source_dir = PathBuf::from(&args[i + 1]);
                i += 2;
            }
            "--out" if i + 1 < args.len() => {
                output_dir = PathBuf::from(&args[i + 1]);
                i += 2;
            }
            "--version" if i + 1 < args.len() => {
                catalog_version = args[i + 1].parse().expect("invalid --version");
                i += 2;
            }
            "--min-app" if i + 1 < args.len() => {
                min_app_version_code = args[i + 1].parse().expect("invalid --min-app");
                i += 2;
            }
            "--notes" if i + 1 < args.len() => {
                notes = args[i + 1].clone();
                i += 2;
            }
            other => {
                panic!("Argumento no reconocido: {other}");
            }
        }
    }

    CliArgs {
        source_dir,
        output_dir,
        catalog_version,
        min_app_version_code,
        notes,
    }
}

fn sha256_file(path: &Path) -> (String, u64) {
    let bytes = fs::read(path).expect("failed to read file for hashing");
    let size = bytes.len() as u64;
    let digest = Sha256::digest(&bytes);
    let mut hex = String::with_capacity(digest.len() * 2);
    for byte in digest {
        use std::fmt::Write;
        write!(&mut hex, "{byte:02x}").unwrap();
    }
    (hex, size)
}

fn collect_webp_images(images_root: &Path) -> Vec<ImageAsset> {
    if !images_root.exists() {
        return Vec::new();
    }

    let mut files = Vec::new();
    visit_dir(images_root, images_root, &mut files);
    files.sort_by(|a, b| a.path.cmp(&b.path));
    files
}

fn visit_dir(root: &Path, current: &Path, out: &mut Vec<ImageAsset>) {
    let entries = fs::read_dir(current).expect("failed to read images dir");
    for entry in entries.flatten() {
        let path = entry.path();
        if path.is_dir() {
            visit_dir(root, &path, out);
        } else if path
            .extension()
            .and_then(|e| e.to_str())
            .is_some_and(|e| e.eq_ignore_ascii_case("webp"))
        {
            let rel = path
                .strip_prefix(root)
                .unwrap()
                .to_string_lossy()
                .replace('\\', "/");
            let (sha256, size_bytes) = sha256_file(&path);
            out.push(ImageAsset {
                url: format!("{BASE_OTA_URL}/images/{rel}"),
                path: rel,
                sha256,
                size_bytes,
            });
        }
    }
}

fn main() {
    let args = parse_args();
    fs::create_dir_all(&args.output_dir).expect("failed to create output dir");

    let levels_raw = fs::read_to_string(args.source_dir.join("levels.json"))
        .expect("missing levels.json");
    let irregular_raw = fs::read_to_string(args.source_dir.join("irregular_verbs.json"))
        .expect("missing irregular_verbs.json");
    let phrasal_raw = fs::read_to_string(args.source_dir.join("phrasal_verbs.json"))
        .expect("missing phrasal_verbs.json");

    let levels: Vec<LevelInput> = serde_json::from_str(&levels_raw).expect("invalid levels.json");
    let irregular: Vec<IrregularInput> =
        serde_json::from_str(&irregular_raw).expect("invalid irregular_verbs.json");
    let phrasal: Vec<PhrasalInput> =
        serde_json::from_str(&phrasal_raw).expect("invalid phrasal_verbs.json");

    let db_path = args.output_dir.join("catalog.db");
    if db_path.exists() {
        fs::remove_file(&db_path).expect("failed to remove previous catalog.db");
    }

    let now_secs = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap_or_default()
        .as_secs();
    let published_at = format!("{now_secs}");

    let mut conn = Connection::open(&db_path).expect("failed to create catalog.db");
    conn.execute_batch(CATALOG_SCHEMA_SQL)
        .expect("failed to initialize catalog schema");

    let tx = conn.transaction().expect("failed to open transaction");
    tx.execute(
        "INSERT INTO meta (key, value) VALUES ('schema_version', ?1)",
        params![SCHEMA_VERSION.to_string()],
    )
    .unwrap();
    tx.execute(
        "INSERT INTO meta (key, value) VALUES ('catalog_version', ?1)",
        params![args.catalog_version.to_string()],
    )
    .unwrap();
    tx.execute(
        "INSERT INTO meta (key, value) VALUES ('published_at', ?1)",
        params![published_at],
    )
    .unwrap();

    for level in &levels {
        tx.execute(
            "INSERT INTO levels (id, module, title, description, min_mastery_ratio)
             VALUES (?1, ?2, ?3, ?4, ?5)",
            params![
                level.id,
                level.module,
                level.title,
                level.description,
                level.min_mastery_ratio
            ],
        )
        .expect("failed to insert level");
    }

    for v in &irregular {
        tx.execute(
            "INSERT INTO irregular_verbs (
                id, level_id, frequency_rank, base_form, past_simple, past_participle,
                meaning_es, image_path, extra_letters, example_base, example_base_es,
                example_past, example_past_es, example_participle, example_part_es, is_active
            ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?12, ?13, ?14, ?15, 1)",
            params![
                v.id,
                v.level_id,
                v.frequency_rank,
                v.base_form,
                v.past_simple,
                v.past_participle,
                v.meaning_es,
                v.image_path,
                v.extra_letters,
                v.example_base,
                v.example_base_es,
                v.example_past,
                v.example_past_es,
                v.example_participle,
                v.example_part_es,
            ],
        )
        .expect("failed to insert irregular verb");
    }

    for pv in &phrasal {
        tx.execute(
            "INSERT INTO phrasal_verbs (
                id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
                simple_equivalent, separability, formality, image_path, extra_letters,
                example_en, example_es, is_active
            ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?12, ?13, ?14, 1)",
            params![
                pv.id,
                pv.level_id,
                pv.frequency_rank,
                pv.base_verb,
                pv.particle,
                pv.full_form,
                pv.meaning_es,
                pv.simple_equivalent,
                pv.separability,
                pv.formality,
                pv.image_path,
                pv.extra_letters,
                pv.example_en,
                pv.example_es,
            ],
        )
        .expect("failed to insert phrasal verb");
    }

    tx.commit().expect("failed to commit transaction");

    let integrity: String = conn
        .query_row("PRAGMA integrity_check;", [], |row| row.get(0))
        .expect("integrity check failed");
    assert!(
        integrity.eq_ignore_ascii_case("ok"),
        "catalog.db integrity error: {integrity}"
    );
    drop(conn);

    let (catalog_sha256, catalog_size) = sha256_file(&db_path);
    let images = collect_webp_images(&args.output_dir.join("images"));

    let manifest = Manifest {
        schema_version: SCHEMA_VERSION,
        catalog_version: args.catalog_version,
        min_app_version_code: args.min_app_version_code,
        published_at: format!("epoch:{published_at}"),
        notes: args.notes,
        catalog: CatalogAsset {
            url: format!("{BASE_OTA_URL}/catalog.db"),
            sha256: catalog_sha256,
            size_bytes: catalog_size,
        },
        images,
    };

    let manifest_path = args.output_dir.join("manifest.json");
    let manifest_json =
        serde_json::to_string_pretty(&manifest).expect("failed to serialize manifest.json");
    fs::write(&manifest_path, manifest_json).expect("failed to write manifest.json");

    println!(
        "OK: catalog.db (v{}, {} bytes), {} niveles, {} irregulares, {} phrasal verbs, {} imagenes webp",
        args.catalog_version,
        catalog_size,
        levels.len(),
        irregular.len(),
        phrasal.len(),
        manifest.images.len()
    );
}
