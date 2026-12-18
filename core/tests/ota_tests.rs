use englishlab_core::models::{LocalImageState, OtaDecision};
use englishlab_core::ota::version::{evaluate_ota_update, is_newer_semver, parse_manifest};

fn sample_manifest_json() -> &'static str {
    r#"{
      "schema_version": 1,
      "catalog_version": 3,
      "min_app_version_code": 2,
      "published_at": "2026-12-18T18:00:00Z",
      "notes": "Add level 2 verbs",
      "catalog": {
        "url": "https://kzamora951.github.io/EnglishLab/data/catalog.db",
        "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
        "size_bytes": 120000
      },
      "images": [
        {
          "path": "irregular/go.webp",
          "url": "https://kzamora951.github.io/EnglishLab/data/images/irregular/go.webp",
          "sha256": "1111111111111111111111111111111111111111111111111111111111111111",
          "size_bytes": 1024
        },
        {
          "path": "phrasal/give_up.webp",
          "url": "https://kzamora951.github.io/EnglishLab/data/images/phrasal/give_up.webp",
          "sha256": "2222222222222222222222222222222222222222222222222222222222222222",
          "size_bytes": 2048
        }
      ]
    }"#
}

#[test]
fn ota_downloads_only_missing_or_changed_images() {
    let manifest = parse_manifest(sample_manifest_json()).expect("valid manifest");
    let local_images = vec![LocalImageState {
        path: "irregular/go.webp".to_string(),
        sha256: "1111111111111111111111111111111111111111111111111111111111111111".to_string(),
    }];

    let plan = evaluate_ota_update(2, 1, 2, &manifest, &local_images);
    assert_eq!(plan.decision, OtaDecision::UpdateAvailable);
    assert!(plan.download_catalog);
    assert_eq!(plan.images_to_download.len(), 1);
    assert_eq!(plan.images_to_download[0].path, "phrasal/give_up.webp");
}

#[test]
fn ota_returns_up_to_date_when_version_matches() {
    let manifest = parse_manifest(sample_manifest_json()).expect("valid manifest");
    let plan = evaluate_ota_update(3, 1, 2, &manifest, &[]);
    assert_eq!(plan.decision, OtaDecision::UpToDate);
    assert!(!plan.download_catalog);
    assert!(plan.images_to_download.is_empty());
}

#[test]
fn ota_requires_app_update_when_min_version_not_met() {
    let manifest = parse_manifest(sample_manifest_json()).expect("valid manifest");
    let plan = evaluate_ota_update(1, 1, 1, &manifest, &[]);
    assert_eq!(plan.decision, OtaDecision::RequiresAppUpdate);
    assert!(!plan.download_catalog);
}

#[test]
fn ota_requires_app_update_when_schema_is_newer() {
    let manifest = parse_manifest(sample_manifest_json()).expect("valid manifest");
    let plan = evaluate_ota_update(1, 0, 2, &manifest, &[]);
    assert_eq!(plan.decision, OtaDecision::RequiresAppUpdate);
}

#[test]
fn semver_comparison_handles_v_prefix() {
    assert!(is_newer_semver("1.0.0", "v1.0.1"));
    assert!(is_newer_semver("1.2.9", "v1.3.0"));
    assert!(!is_newer_semver("1.3.0", "v1.3.0"));
    assert!(!is_newer_semver("2.0.0", "v1.9.9"));
}
