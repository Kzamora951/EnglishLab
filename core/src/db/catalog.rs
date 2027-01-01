use rusqlite::{params, Connection, OpenFlags, OptionalExtension, Row};

use crate::db::schema::CATALOG_SCHEMA_SQL;
use crate::error::{CoreError, CoreResult};
use crate::models::{
    Formality, IrregularVerb, ItemType, LevelInfo, PhrasalVerb, SearchResult, Separability,
};

pub struct CatalogDb {
    conn: Connection,
}

impl CatalogDb {
    pub fn open_readonly(path: &str) -> CoreResult<Self> {
        let conn = Connection::open_with_flags(path, OpenFlags::SQLITE_OPEN_READ_ONLY)?;
        Ok(Self { conn })
    }

    pub fn open_in_memory() -> CoreResult<Self> {
        let conn = Connection::open_in_memory()?;
        conn.execute_batch(CATALOG_SCHEMA_SQL)?;
        Ok(Self { conn })
    }

    pub fn connection(&self) -> &Connection {
        &self.conn
    }

    pub fn verify_integrity(&self) -> CoreResult<bool> {
        let result: String = self
            .conn
            .query_row("PRAGMA integrity_check;", [], |row| row.get(0))?;
        Ok(result.eq_ignore_ascii_case("ok"))
    }

    pub fn get_meta_value(&self, key: &str) -> CoreResult<Option<String>> {
        let val = self
            .conn
            .query_row(
                "SELECT value FROM meta WHERE key = ?1",
                params![key],
                |row| row.get(0),
            )
            .optional()?;
        Ok(val)
    }

    pub fn get_catalog_version(&self) -> CoreResult<u32> {
        let raw = self
            .get_meta_value("catalog_version")?
            .unwrap_or_else(|| "0".to_string());
        raw.parse::<u32>()
            .map_err(|_| CoreError::Integrity(format!("Invalid catalog_version: {raw}")))
    }

    pub fn get_schema_version(&self) -> CoreResult<u32> {
        let raw = self
            .get_meta_value("schema_version")?
            .unwrap_or_else(|| "1".to_string());
        raw.parse::<u32>()
            .map_err(|_| CoreError::Integrity(format!("Invalid schema_version: {raw}")))
    }

    pub fn get_levels(&self, module: ItemType) -> CoreResult<Vec<LevelInfo>> {
        let mut stmt = self.conn.prepare(
            "SELECT id, module, title, description, min_mastery_ratio
             FROM levels
             WHERE module = ?1
             ORDER BY id ASC",
        )?;

        let rows = stmt.query_map(params![module.as_str()], |row| {
            let module_str: String = row.get(1)?;
            let parsed_module = ItemType::from_db(&module_str).ok_or_else(|| {
                rusqlite::Error::FromSqlConversionFailure(
                    1,
                    rusqlite::types::Type::Text,
                    Box::new(std::io::Error::new(
                        std::io::ErrorKind::InvalidData,
                        format!("Unknown module: {module_str}"),
                    )),
                )
            })?;
            Ok(LevelInfo {
                id: row.get(0)?,
                module: parsed_module,
                title: row.get(2)?,
                description: row.get(3)?,
                min_mastery_ratio: row.get(4)?,
            })
        })?;

        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn get_irregular_verbs_by_level(&self, level_id: i32) -> CoreResult<Vec<IrregularVerb>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT id, level_id, frequency_rank, base_form, past_simple, past_participle,
                    meaning_es, image_path, extra_letters, example_base, example_base_es,
                    example_past, example_past_es, example_participle, example_part_es, is_active
             FROM irregular_verbs
             WHERE level_id = ?1 AND is_active = 1
             ORDER BY frequency_rank ASC",
        )?;
        let rows = stmt.query_map(params![level_id], map_irregular_verb)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn get_irregular_verb(&self, id: &str) -> CoreResult<Option<IrregularVerb>> {
        let verb = self
            .conn
            .query_row(
                "SELECT id, level_id, frequency_rank, base_form, past_simple, past_participle,
                        meaning_es, image_path, extra_letters, example_base, example_base_es,
                        example_past, example_past_es, example_participle, example_part_es, is_active
                 FROM irregular_verbs
                 WHERE id = ?1",
                params![id],
                map_irregular_verb,
            )
            .optional()?;
        Ok(verb)
    }

    pub fn get_all_phrasal_verbs(&self) -> CoreResult<Vec<PhrasalVerb>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
                    simple_equivalent, separability, formality, image_path, extra_letters,
                    example_en, example_es, is_active
             FROM phrasal_verbs
             WHERE is_active = 1
             ORDER BY frequency_rank ASC",
        )?;
        let rows = stmt.query_map([], map_phrasal_verb)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn get_phrasal_verbs_by_level(&self, level_id: i32) -> CoreResult<Vec<PhrasalVerb>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
                    simple_equivalent, separability, formality, image_path, extra_letters,
                    example_en, example_es, is_active
             FROM phrasal_verbs
             WHERE level_id = ?1 AND is_active = 1
             ORDER BY frequency_rank ASC",
        )?;
        let rows = stmt.query_map(params![level_id], map_phrasal_verb)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn get_phrasal_verbs_by_base(&self, base_verb: &str) -> CoreResult<Vec<PhrasalVerb>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
                    simple_equivalent, separability, formality, image_path, extra_letters,
                    example_en, example_es, is_active
             FROM phrasal_verbs
             WHERE lower(base_verb) = lower(?1) AND is_active = 1
             ORDER BY frequency_rank ASC",
        )?;
        let rows = stmt.query_map(params![base_verb], map_phrasal_verb)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn get_phrasal_verbs_by_particle(&self, particle: &str) -> CoreResult<Vec<PhrasalVerb>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
                    simple_equivalent, separability, formality, image_path, extra_letters,
                    example_en, example_es, is_active
             FROM phrasal_verbs
             WHERE lower(particle) = lower(?1) AND is_active = 1
             ORDER BY frequency_rank ASC",
        )?;
        let rows = stmt.query_map(params![particle], map_phrasal_verb)?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn get_phrasal_verb(&self, id: &str) -> CoreResult<Option<PhrasalVerb>> {
        let verb = self
            .conn
            .query_row(
                "SELECT id, level_id, frequency_rank, base_verb, particle, full_form, meaning_es,
                        simple_equivalent, separability, formality, image_path, extra_letters,
                        example_en, example_es, is_active
                 FROM phrasal_verbs
                 WHERE id = ?1",
                params![id],
                map_phrasal_verb,
            )
            .optional()?;
        Ok(verb)
    }

    pub fn list_base_verbs(&self) -> CoreResult<Vec<String>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT DISTINCT base_verb
             FROM phrasal_verbs
             WHERE is_active = 1
             ORDER BY base_verb ASC",
        )?;
        let rows = stmt.query_map([], |row| row.get(0))?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn list_particles(&self) -> CoreResult<Vec<String>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT DISTINCT particle
             FROM phrasal_verbs
             WHERE is_active = 1
             ORDER BY particle ASC",
        )?;
        let rows = stmt.query_map([], |row| row.get(0))?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn list_item_ids_in_level(&self, module: ItemType, level_id: i32) -> CoreResult<Vec<String>> {
        let sql = match module {
            ItemType::Irregular => {
                "SELECT id FROM irregular_verbs WHERE level_id = ?1 AND is_active = 1 ORDER BY frequency_rank ASC"
            }
            ItemType::Phrasal => {
                "SELECT id FROM phrasal_verbs WHERE level_id = ?1 AND is_active = 1 ORDER BY frequency_rank ASC"
            }
        };
        let mut stmt = self.conn.prepare_cached(sql)?;
        let rows = stmt.query_map(params![level_id], |row| row.get(0))?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn search_dictionary(&self, query: &str, limit: u32) -> CoreResult<Vec<SearchResult>> {
        let trimmed = query.trim();
        let pattern = format!("%{trimmed}%");
        let max_rows = limit.max(1) as i64;
        let mut results = Vec::new();

        {
            let mut stmt = self.conn.prepare_cached(
                "SELECT id, base_form, past_simple, past_participle, meaning_es, image_path
                 FROM irregular_verbs
                 WHERE is_active = 1
                   AND (
                     ?1 = ''
                     OR base_form LIKE ?2
                     OR past_simple LIKE ?2
                     OR past_participle LIKE ?2
                     OR meaning_es LIKE ?2
                   )
                 ORDER BY frequency_rank ASC
                 LIMIT ?3",
            )?;
            let rows = stmt.query_map(params![trimmed, pattern, max_rows], |row| {
                let base: String = row.get(1)?;
                let past: String = row.get(2)?;
                let part: String = row.get(3)?;
                Ok(SearchResult {
                    item_type: ItemType::Irregular,
                    id: row.get(0)?,
                    title: base,
                    subtitle: format!("{past} / {part}"),
                    meaning_es: row.get(4)?,
                    image_path: row.get(5)?,
                })
            })?;
            for item in rows {
                results.push(item?);
            }
        }

        {
            let mut stmt = self.conn.prepare_cached(
                "SELECT id, full_form, simple_equivalent, meaning_es, image_path
                 FROM phrasal_verbs
                 WHERE is_active = 1
                   AND (
                     ?1 = ''
                     OR full_form LIKE ?2
                     OR base_verb LIKE ?2
                     OR particle LIKE ?2
                     OR simple_equivalent LIKE ?2
                     OR meaning_es LIKE ?2
                   )
                 ORDER BY frequency_rank ASC
                 LIMIT ?3",
            )?;
            let rows = stmt.query_map(params![trimmed, pattern, max_rows], |row| {
                let equivalent: String = row.get(2)?;
                Ok(SearchResult {
                    item_type: ItemType::Phrasal,
                    id: row.get(0)?,
                    title: row.get(1)?,
                    subtitle: format!("= {equivalent}"),
                    meaning_es: row.get(3)?,
                    image_path: row.get(4)?,
                })
            })?;
            for item in rows {
                results.push(item?);
            }
        }

        results.truncate(max_rows as usize);
        Ok(results)
    }

    pub fn list_all_active_items(&self) -> CoreResult<Vec<(ItemType, String)>> {
        let mut items = Vec::new();
        {
            let mut stmt = self
                .conn
                .prepare("SELECT id FROM irregular_verbs WHERE is_active = 1 ORDER BY frequency_rank ASC")?;
            let rows = stmt.query_map([], |row| row.get::<_, String>(0))?;
            for id in rows {
                items.push((ItemType::Irregular, id?));
            }
        }
        {
            let mut stmt = self
                .conn
                .prepare("SELECT id FROM phrasal_verbs WHERE is_active = 1 ORDER BY frequency_rank ASC")?;
            let rows = stmt.query_map([], |row| row.get::<_, String>(0))?;
            for id in rows {
                items.push((ItemType::Phrasal, id?));
            }
        }
        Ok(items)
    }
}

fn map_irregular_verb(row: &Row<'_>) -> rusqlite::Result<IrregularVerb> {
    Ok(IrregularVerb {
        id: row.get(0)?,
        level_id: row.get(1)?,
        frequency_rank: row.get(2)?,
        base_form: row.get(3)?,
        past_simple: row.get(4)?,
        past_participle: row.get(5)?,
        meaning_es: row.get(6)?,
        image_path: row.get(7)?,
        extra_letters: row.get(8)?,
        example_base: row.get(9)?,
        example_base_es: row.get(10)?,
        example_past: row.get(11)?,
        example_past_es: row.get(12)?,
        example_participle: row.get(13)?,
        example_part_es: row.get(14)?,
        is_active: row.get::<_, i32>(15)? != 0,
    })
}

fn map_phrasal_verb(row: &Row<'_>) -> rusqlite::Result<PhrasalVerb> {
    let sep_raw: String = row.get(8)?;
    let form_raw: String = row.get(9)?;
    let separability = Separability::from_db(&sep_raw).ok_or_else(|| {
        rusqlite::Error::FromSqlConversionFailure(
            8,
            rusqlite::types::Type::Text,
            Box::new(std::io::Error::new(
                std::io::ErrorKind::InvalidData,
                format!("Invalid separability: {sep_raw}"),
            )),
        )
    })?;
    let formality = Formality::from_db(&form_raw).ok_or_else(|| {
        rusqlite::Error::FromSqlConversionFailure(
            9,
            rusqlite::types::Type::Text,
            Box::new(std::io::Error::new(
                std::io::ErrorKind::InvalidData,
                format!("Invalid formality: {form_raw}"),
            )),
        )
    })?;

    Ok(PhrasalVerb {
        id: row.get(0)?,
        level_id: row.get(1)?,
        frequency_rank: row.get(2)?,
        base_verb: row.get(3)?,
        particle: row.get(4)?,
        full_form: row.get(5)?,
        meaning_es: row.get(6)?,
        simple_equivalent: row.get(7)?,
        separability,
        formality,
        image_path: row.get(10)?,
        extra_letters: row.get(11)?,
        example_en: row.get(12)?,
        example_es: row.get(13)?,
        is_active: row.get::<_, i32>(14)? != 0,
    })
}
