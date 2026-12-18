use std::collections::HashMap;

use crate::error::{CoreError, CoreResult};
use crate::models::{LocalImageState, Manifest, OtaDecision, OtaPlan};

pub fn parse_manifest(json: &str) -> CoreResult<Manifest> {
    serde_json::from_str::<Manifest>(json).map_err(CoreError::from)
}

/// Compares local catalog and schema state against a remote manifest and computes the minimal OTA plan.
pub fn evaluate_ota_update(
    local_catalog_version: u32,
    local_schema_version: u32,
    app_version_code: u32,
    remote: &Manifest,
    local_images: &[LocalImageState],
) -> OtaPlan {
    if app_version_code < remote.min_app_version_code {
        return OtaPlan {
            decision: OtaDecision::RequiresAppUpdate,
            download_catalog: false,
            images_to_download: Vec::new(),
            reason: format!(
                "App version {} is below required {}",
                app_version_code, remote.min_app_version_code
            ),
        };
    }

    if remote.schema_version > local_schema_version {
        return OtaPlan {
            decision: OtaDecision::RequiresAppUpdate,
            download_catalog: false,
            images_to_download: Vec::new(),
            reason: format!(
                "Remote schema {} is newer than supported schema {}",
                remote.schema_version, local_schema_version
            ),
        };
    }

    if remote.schema_version < local_schema_version {
        return OtaPlan {
            decision: OtaDecision::IncompatibleSchema,
            download_catalog: false,
            images_to_download: Vec::new(),
            reason: format!(
                "Remote schema {} is older than local schema {}",
                remote.schema_version, local_schema_version
            ),
        };
    }

    if remote.catalog_version <= local_catalog_version {
        return OtaPlan {
            decision: OtaDecision::UpToDate,
            download_catalog: false,
            images_to_download: Vec::new(),
            reason: format!(
                "Catalog is up to date at version {}",
                local_catalog_version
            ),
        };
    }

    let local_hashes: HashMap<&str, String> = local_images
        .iter()
        .map(|img| (img.path.as_str(), img.sha256.to_ascii_lowercase()))
        .collect();

    let images_to_download = remote
        .images
        .iter()
        .filter(|asset| match local_hashes.get(asset.path.as_str()) {
            Some(local_hash) => local_hash != &asset.sha256.to_ascii_lowercase(),
            None => true,
        })
        .cloned()
        .collect();

    OtaPlan {
        decision: OtaDecision::UpdateAvailable,
        download_catalog: true,
        images_to_download,
        reason: format!(
            "Catalog update available: {} -> {}",
            local_catalog_version, remote.catalog_version
        ),
    }
}

/// Compares semantic versions like "1.2.0" and "v1.3.0" for GitHub Releases APK checks.
pub fn is_newer_semver(current: &str, remote_tag: &str) -> bool {
    let Some(curr) = parse_semver(current) else {
        return false;
    };
    let Some(rem) = parse_semver(remote_tag) else {
        return false;
    };
    rem > curr
}

fn parse_semver(raw: &str) -> Option<(u32, u32, u32)> {
    let cleaned = raw.trim().trim_start_matches(['v', 'V']);
    let mut parts = cleaned.split('.').map(|p| {
        let digits: String = p.chars().take_while(|c| c.is_ascii_digit()).collect();
        digits.parse::<u32>().ok()
    });
    let major = parts.next()??;
    let minor = parts.next().flatten().unwrap_or(0);
    let patch = parts.next().flatten().unwrap_or(0);
    Some((major, minor, patch))
}
