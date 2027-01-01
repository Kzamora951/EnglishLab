use rusqlite::{params, Connection, OptionalExtension, Row};

use crate::db::schema::PROGRESS_SCHEMA_SQL;
use crate::error::{CoreError, CoreResult};
use crate::models::{DailyWidgetItem, HomeCounts, ItemProgress, ItemType, UserProfile};
use crate::srs::sm2::apply_sm2;

pub struct ProgressDb {
    conn: Connection,
}

impl ProgressDb {
    pub fn open(path: &str) -> CoreResult<Self> {
        let conn = Connection::open(path)?;
        conn.execute_batch(
            "PRAGMA journal_mode = WAL; PRAGMA synchronous = NORMAL; PRAGMA temp_store = MEMORY;",
        )?;
        conn.execute_batch(PROGRESS_SCHEMA_SQL)?;
        Ok(Self { conn })
    }

    pub fn open_in_memory() -> CoreResult<Self> {
        let conn = Connection::open_in_memory()?;
        conn.execute_batch(PROGRESS_SCHEMA_SQL)?;
        Ok(Self { conn })
    }

    pub fn get_profile(&self) -> CoreResult<UserProfile> {
        let profile = self.conn.query_row(
            "SELECT daily_goal_minutes, current_irregular_level, current_phrasal_level,
                    streak_days, last_study_date
             FROM user_profile
             WHERE id = 1",
            [],
            |row| {
                Ok(UserProfile {
                    daily_goal_minutes: row.get(0)?,
                    current_irregular_level: row.get(1)?,
                    current_phrasal_level: row.get(2)?,
                    streak_days: row.get(3)?,
                    last_study_date: row.get(4)?,
                })
            },
        )?;
        Ok(profile)
    }

    pub fn set_daily_goal(&self, minutes: i32) -> CoreResult<()> {
        let clamped = minutes.clamp(5, 120);
        self.conn.execute(
            "UPDATE user_profile SET daily_goal_minutes = ?1 WHERE id = 1",
            params![clamped],
        )?;
        Ok(())
    }

    pub fn set_current_level(&self, module: ItemType, level_id: i32) -> CoreResult<()> {
        let sql = match module {
            ItemType::Irregular => {
                "UPDATE user_profile SET current_irregular_level = ?1 WHERE id = 1"
            }
            ItemType::Phrasal => {
                "UPDATE user_profile SET current_phrasal_level = ?1 WHERE id = 1"
            }
        };
        self.conn.execute(sql, params![level_id.max(1)])?;
        Ok(())
    }

    pub fn get_item_progress(
        &self,
        item_type: ItemType,
        item_id: &str,
    ) -> CoreResult<Option<ItemProgress>> {
        let progress = self
            .conn
            .query_row(
                "SELECT item_type, item_id, repetitions, interval_days, ease_factor,
                        next_review_at, last_reviewed_at, correct_count, wrong_count,
                        is_favorite, is_mastered
                 FROM item_progress
                 WHERE item_type = ?1 AND item_id = ?2",
                params![item_type.as_str(), item_id],
                map_progress,
            )
            .optional()?;
        Ok(progress)
    }

    pub fn record_review(
        &self,
        item_type: ItemType,
        item_id: &str,
        quality: u8,
        duration_ms: i64,
        now_epoch: i64,
    ) -> CoreResult<ItemProgress> {
        let current = self
            .get_item_progress(item_type, item_id)?
            .unwrap_or_else(|| ItemProgress::new(item_type, item_id.to_string()));
        let updated = apply_sm2(&current, quality, now_epoch);

        let tx = self.conn.unchecked_transaction()?;
        tx.execute(
            "INSERT INTO item_progress (
                item_type, item_id, repetitions, interval_days, ease_factor,
                next_review_at, last_reviewed_at, correct_count, wrong_count,
                is_favorite, is_mastered
            ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11)
            ON CONFLICT(item_type, item_id) DO UPDATE SET
                repetitions      = excluded.repetitions,
                interval_days    = excluded.interval_days,
                ease_factor      = excluded.ease_factor,
                next_review_at   = excluded.next_review_at,
                last_reviewed_at = excluded.last_reviewed_at,
                correct_count    = excluded.correct_count,
                wrong_count      = excluded.wrong_count,
                is_favorite      = excluded.is_favorite,
                is_mastered      = excluded.is_mastered",
            params![
                updated.item_type.as_str(),
                updated.item_id,
                updated.repetitions,
                updated.interval_days,
                updated.ease_factor,
                updated.next_review_at,
                updated.last_reviewed_at,
                updated.correct_count,
                updated.wrong_count,
                updated.is_favorite as i32,
                updated.is_mastered as i32,
            ],
        )?;

        tx.execute(
            "INSERT INTO review_logs (item_type, item_id, quality, duration_ms, reviewed_at)
             VALUES (?1, ?2, ?3, ?4, ?5)",
            params![
                item_type.as_str(),
                item_id,
                quality.min(5) as i32,
                duration_ms.max(0),
                now_epoch,
            ],
        )?;
        tx.commit()?;

        Ok(updated)
    }

    pub fn toggle_favorite(&self, item_type: ItemType, item_id: &str) -> CoreResult<bool> {
        let current = self.get_item_progress(item_type, item_id)?;
        let next_fav = !current.as_ref().is_some_and(|p| p.is_favorite);

        if current.is_some() {
            self.conn.execute(
                "UPDATE item_progress SET is_favorite = ?1 WHERE item_type = ?2 AND item_id = ?3",
                params![next_fav as i32, item_type.as_str(), item_id],
            )?;
        } else {
            self.conn.execute(
                "INSERT INTO item_progress (item_type, item_id, is_favorite)
                 VALUES (?1, ?2, ?3)",
                params![item_type.as_str(), item_id, next_fav as i32],
            )?;
        }
        Ok(next_fav)
    }

    pub fn get_favorites(&self, item_type: Option<ItemType>) -> CoreResult<Vec<ItemProgress>> {
        let mut results = Vec::new();
        match item_type {
            Some(t) => {
                let mut stmt = self.conn.prepare_cached(
                    "SELECT item_type, item_id, repetitions, interval_days, ease_factor,
                            next_review_at, last_reviewed_at, correct_count, wrong_count,
                            is_favorite, is_mastered
                     FROM item_progress
                     WHERE is_favorite = 1 AND item_type = ?1
                     ORDER BY item_id ASC",
                )?;
                let rows = stmt.query_map(params![t.as_str()], map_progress)?;
                for row in rows {
                    results.push(row?);
                }
            }
            None => {
                let mut stmt = self.conn.prepare_cached(
                    "SELECT item_type, item_id, repetitions, interval_days, ease_factor,
                            next_review_at, last_reviewed_at, correct_count, wrong_count,
                            is_favorite, is_mastered
                     FROM item_progress
                     WHERE is_favorite = 1
                     ORDER BY item_type ASC, item_id ASC",
                )?;
                let rows = stmt.query_map([], map_progress)?;
                for row in rows {
                    results.push(row?);
                }
            }
        }
        Ok(results)
    }

    pub fn get_due_items(
        &self,
        item_type: ItemType,
        now_epoch: i64,
        limit: u32,
    ) -> CoreResult<Vec<ItemProgress>> {
        let mut stmt = self.conn.prepare_cached(
            "SELECT item_type, item_id, repetitions, interval_days, ease_factor,
                    next_review_at, last_reviewed_at, correct_count, wrong_count,
                    is_favorite, is_mastered
             FROM item_progress
             WHERE item_type = ?1 AND next_review_at <= ?2 AND last_reviewed_at IS NOT NULL
             ORDER BY next_review_at ASC, wrong_count DESC
             LIMIT ?3",
        )?;
        let rows = stmt.query_map(
            params![item_type.as_str(), now_epoch, limit.max(1) as i64],
            map_progress,
        )?;
        rows.collect::<Result<Vec<_>, _>>().map_err(CoreError::from)
    }

    pub fn count_mastered_in_ids(&self, item_type: ItemType, ids: &[String]) -> CoreResult<u32> {
        let mut mastered = 0u32;
        let mut stmt = self.conn.prepare_cached(
            "SELECT is_mastered FROM item_progress WHERE item_type = ?1 AND item_id = ?2",
        )?;
        for id in ids {
            let val: Option<i32> = stmt
                .query_row(params![item_type.as_str(), id], |row| row.get(0))
                .optional()?;
            if val == Some(1) {
                mastered += 1;
            }
        }
        Ok(mastered)
    }

    pub fn count_home_stats(&self, now_epoch: i64) -> CoreResult<HomeCounts> {
        let mut due_stmt = self.conn.prepare_cached(
            "SELECT COUNT(*) FROM item_progress WHERE next_review_at <= ?1 AND last_reviewed_at IS NOT NULL",
        )?;
        let due_count: u32 = due_stmt.query_row(params![now_epoch], |row| row.get(0))?;
        let mut fav_stmt = self
            .conn
            .prepare_cached("SELECT COUNT(*) FROM item_progress WHERE is_favorite = 1")?;
        let favorites_count: u32 = fav_stmt.query_row([], |row| row.get(0))?;
        Ok(HomeCounts {
            due_count,
            favorites_count,
        })
    }

    pub fn get_daily_widget(&self, date_key: &str) -> CoreResult<Option<DailyWidgetItem>> {
        let item = self
            .conn
            .query_row(
                "SELECT date_key, item_type, item_id FROM daily_widget WHERE date_key = ?1",
                params![date_key],
                |row| {
                    let type_str: String = row.get(1)?;
                    let item_type = ItemType::from_db(&type_str).ok_or_else(|| {
                        rusqlite::Error::FromSqlConversionFailure(
                            1,
                            rusqlite::types::Type::Text,
                            Box::new(std::io::Error::new(
                                std::io::ErrorKind::InvalidData,
                                format!("Invalid item_type: {type_str}"),
                            )),
                        )
                    })?;
                    Ok(DailyWidgetItem {
                        date_key: row.get(0)?,
                        item_type,
                        item_id: row.get(2)?,
                    })
                },
            )
            .optional()?;
        Ok(item)
    }

    pub fn set_daily_widget(&self, item: &DailyWidgetItem) -> CoreResult<()> {
        self.conn.execute(
            "INSERT INTO daily_widget (date_key, item_type, item_id)
             VALUES (?1, ?2, ?3)
             ON CONFLICT(date_key) DO UPDATE SET
                 item_type = excluded.item_type,
                 item_id   = excluded.item_id",
            params![item.date_key, item.item_type.as_str(), item.item_id],
        )?;
        Ok(())
    }
}

fn map_progress(row: &Row<'_>) -> rusqlite::Result<ItemProgress> {
    let type_str: String = row.get(0)?;
    let item_type = ItemType::from_db(&type_str).ok_or_else(|| {
        rusqlite::Error::FromSqlConversionFailure(
            0,
            rusqlite::types::Type::Text,
            Box::new(std::io::Error::new(
                std::io::ErrorKind::InvalidData,
                format!("Invalid item_type: {type_str}"),
            )),
        )
    })?;
    Ok(ItemProgress {
        item_type,
        item_id: row.get(1)?,
        repetitions: row.get(2)?,
        interval_days: row.get(3)?,
        ease_factor: row.get(4)?,
        next_review_at: row.get(5)?,
        last_reviewed_at: row.get(6)?,
        correct_count: row.get(7)?,
        wrong_count: row.get(8)?,
        is_favorite: row.get::<_, i32>(9)? != 0,
        is_mastered: row.get::<_, i32>(10)? != 0,
    })
}
