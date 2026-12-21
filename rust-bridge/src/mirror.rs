//! JSON results for RCL check/load/reload/status, product search, reports,
//! foundation search and exports. The shapes are the contract with the
//! Kotlin parsers (`EngineJson`, `CatalogFetch`, `ReportModels`,
//! `FoundationFetch`): change both sides together.

use chrono::{Duration, Local};
use recomplog_core::commands::body::{compute_median_rows, daily_last_measurements};
use recomplog_core::commands::export;
use recomplog_core::commands::report::{
    build_nutrition_daily_extended_report, build_nutrition_daily_micro_report,
    build_nutrition_daily_report,
};
use recomplog_core::commands::report_export;
use recomplog_core::config::{EmbeddingsConfig, LoadConfig};
use recomplog_core::params::{
    ExportFormat, ExportLogType, NutritionPeriodArgs, NutritionReportValue, ReportExportType,
};
use recomplog_core::rcl::{
    self, compute_document_status, mutable_until_for, parse_source, DocumentStatus, LineStatus,
    LineWriteStatus, LoadOutcome, ReloadOutcome, UuidState,
};
use recomplog_core::repository::BodyRepository;
use recomplog_core::stats::build_regression_series;
use rusqlite::Connection;
use serde_json::{json, Value};

fn load_config() -> LoadConfig {
    LoadConfig::default()
}

pub fn check_json(conn: &Connection, source: &str) -> (u16, Value) {
    let window_hours = load_config().mutable_window_hours;
    let file = match parse_source(source) {
        Ok(f) => f,
        Err(diags) => return (422, json!({ "success": false, "diagnostics": diags })),
    };
    let checked = rcl::check_file(conn, &file);
    let status = compute_document_status(conn, &file, window_hours);
    let code = if checked.has_errors() { 422 } else { 200 };
    (
        code,
        json!({
            "success": !checked.has_errors(),
            "mode": "check",
            "uuid": file.uuid,
            "tz": file.tz_raw,
            "diagnostics": checked.diagnostics,
            "status": document_status_json(&status),
        }),
    )
}

pub fn load_json(conn: &mut Connection, source: &str, dry_run: bool) -> (u16, Value) {
    let load_cfg = load_config();
    match rcl::run_load_from_source(conn, source, &load_cfg, dry_run, false) {
        Ok(outcome) => load_outcome_json(outcome),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

pub fn reload_json(
    conn: &mut Connection,
    source: &str,
    dry_run: bool,
    prune_missing_times: bool,
) -> (u16, Value) {
    let load_cfg = load_config();
    match rcl::run_reload_from_source(conn, source, &load_cfg, dry_run, false, prune_missing_times)
    {
        Ok(outcome) => reload_outcome_json(outcome),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

pub fn uuid_status_json(conn: &Connection, uuid: &str) -> (u16, Value) {
    let window_hours = load_config().mutable_window_hours;
    match rcl::get_origin_doc(conn, uuid) {
        Ok(None) => (
            404,
            json!({
                "success": false,
                "uuid": uuid,
                "state": "not_loaded",
                "error": format!("UUID {uuid} unknown"),
            }),
        ),
        Ok(Some(doc)) => {
            let until = mutable_until_for(&doc.first_loaded_at, window_hours);
            let open = rcl::ensure_window_open(&doc.first_loaded_at, window_hours).is_ok();
            let state = if open { "mutable" } else { "stale" };
            (
                200,
                json!({
                    "success": true,
                    "uuid": doc.file_uuid,
                    "state": state,
                    "first_loaded_at": doc.first_loaded_at,
                    "mutable_until": until,
                    "mutable_window_hours": window_hours,
                }),
            )
        }
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

// ---------------------------------------------------------------------------
// Product search + reports
// ---------------------------------------------------------------------------

struct ProductRow {
    id: i64,
    name: String,
    kind: String,
    reference_quantity: Option<f64>,
    reference_unit: Option<String>,
}

/// Product search. Always lexical (`fuzzy_rank` via `rank_with_fallback`
/// with an unconfigured [`EmbeddingsConfig`]): the app is offline.
pub fn list_products_json(conn: &Connection, query: Option<&str>) -> (u16, Value) {
    let q = query.map(str::trim).filter(|s| !s.is_empty());

    let mut stmt = match conn.prepare(
        "SELECT p.id, p.name, p.kind,
                (SELECT r.reference_quantity FROM product_nutrition_revisions r
                 WHERE r.product_id = p.id ORDER BY r.id DESC LIMIT 1),
                (SELECT r.reference_unit FROM product_nutrition_revisions r
                 WHERE r.product_id = p.id ORDER BY r.id DESC LIMIT 1)
         FROM products p
         WHERE p.retired_at IS NULL
         ORDER BY p.name COLLATE NOCASE",
    ) {
        Ok(s) => s,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let queried = stmt.query_map([], |r| {
        Ok(ProductRow {
            id: r.get(0)?,
            name: r.get(1)?,
            kind: r.get(2)?,
            reference_quantity: r.get(3)?,
            reference_unit: r.get(4)?,
        })
    });
    let rows: Vec<ProductRow> = match queried {
        Ok(mapped) => mapped.filter_map(|r| r.ok()).collect(),
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };

    let (ranked, match_kind): (Vec<(i64, String, f64)>, &'static str) = match q {
        Some(query) => {
            let (ranked, kind) = recomplog_core::embeddings::rank_with_fallback(
                conn,
                rows.iter().map(|r| (r.id, r.name.clone())).collect(),
                query,
                &EmbeddingsConfig::default(),
            );
            (ranked, kind.as_str())
        }
        None => (
            rows.iter()
                .take(200)
                .map(|r| (r.id, r.name.clone(), 1.0))
                .collect(),
            "lexical",
        ),
    };

    let by_id: std::collections::HashMap<i64, &ProductRow> =
        rows.iter().map(|r| (r.id, r)).collect();

    let products: Vec<Value> = ranked
        .into_iter()
        .filter_map(|(id, name, score)| {
            let row = by_id.get(&id)?;
            let unit = row.reference_unit.clone();
            let unit_kind = unit
                .as_deref()
                .and_then(|u| recomplog_core::nutrition_units::parse_unit(u).ok())
                .map(|p| p.kind.as_str());
            Some(json!({
                "id": id,
                "name": name,
                "kind": row.kind,
                "reference_quantity": row.reference_quantity,
                "reference_unit": unit,
                "unit_kind": unit_kind,
                "score": score,
                "match_kind": match_kind,
            }))
        })
        .collect();

    (200, json!({ "success": true, "products": products }))
}

// ---------------------------------------------------------------------------
// Foundation reference search
// ---------------------------------------------------------------------------

/// Foundation reference search, built directly on
/// `foundation::search_foods_localized` (already scores/ranks/truncates;
/// matches/displays `lang` when it's a registered translation, English
/// otherwise). `lang` is `""`/unregistered for plain English.
pub fn search_foundation_json(
    conn: &Connection,
    query: &str,
    limit: i64,
    lang: &str,
) -> (u16, Value) {
    let lang = Some(lang).filter(|s| !s.is_empty());
    match recomplog_core::foundation::search_foods_localized(conn, query, limit, lang) {
        Ok(hits) => {
            let foods: Vec<Value> = hits
                .into_iter()
                .map(|(food, score)| {
                    json!({
                        "fdc_id": food.fdc_id,
                        "description": food.description,
                        "category": food.category,
                        "score": score,
                    })
                })
                .collect();
            (200, json!({ "success": true, "foods": foods }))
        }
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

/// `--days` clamp shared by every `/report/*` mirror below (last N calendar
/// days inclusive of today, default 7, max 90).
fn clamp_days(days: u32) -> u32 {
    if days == 0 {
        7
    } else {
        days.min(90)
    }
}

fn nutrition_period(days: u32) -> NutritionPeriodArgs {
    NutritionPeriodArgs {
        since: None,
        until: None,
        days: Some(clamp_days(days)),
    }
}

/// Mirrors `GET /report/nutrition-daily/macros`.
pub fn nutrition_daily_macros_json(conn: &Connection, days: u32) -> (u16, Value) {
    let period = nutrition_period(days);
    match build_nutrition_daily_report(conn, &period, NutritionReportValue::Macronutrients) {
        Ok(report) => (200, json!({ "success": true, "report": report })),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

/// Mirrors `GET /report/nutrition-daily/extended`.
pub fn nutrition_daily_extended_json(conn: &Connection, days: u32) -> (u16, Value) {
    let period = nutrition_period(days);
    match build_nutrition_daily_extended_report(conn, &period) {
        Ok(report) => (200, json!({ "success": true, "report": report })),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

/// Mirrors `GET /report/nutrition-daily/micros`. No column filter, same as
/// the micronutrient report: every micronutrient with data in the window.
pub fn nutrition_daily_micros_json(conn: &Connection, days: u32) -> (u16, Value) {
    let period = nutrition_period(days);
    match build_nutrition_daily_micro_report(conn, &period, None) {
        Ok(report) => (200, json!({ "success": true, "report": report })),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

/// Mirrors `GET /report/measurements`. Takes an owned `Connection` — like
/// the measurement report, [`BodyRepository`] needs to own it — so callers open
/// a fresh connection to the same DB file rather than sharing the mutex-held
/// one used by check/load/reload/status/products/nutrition-daily.
pub fn report_measurements_json(conn: Connection, days: u32) -> (u16, Value) {
    let days = clamp_days(days);
    let anchor = Local::now().date_naive();
    let since_s = (anchor - Duration::days(i64::from(days) - 1))
        .format("%Y-%m-%d")
        .to_string();
    let until_s = anchor.format("%Y-%m-%d").to_string();

    let repo = BodyRepository::new(conn);
    match repo.list_measurements(Some(&since_s), Some(&until_s)) {
        Ok(measurements) => (
            200,
            json!({ "success": true, "measurements": measurements }),
        ),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

/// Mirrors `GET /report/measurements/medians`. Owned `Connection` — see
/// [`report_measurements_json`].
pub fn report_measurement_medians_json(conn: Connection, days: u32, window: i64) -> (u16, Value) {
    let days = clamp_days(days);
    let window = if window < 1 { 7 } else { window };
    let anchor = Local::now().date_naive();
    let since_s = (anchor - Duration::days(i64::from(days) - 1))
        .format("%Y-%m-%d")
        .to_string();
    let until_s = anchor.format("%Y-%m-%d").to_string();

    let repo = BodyRepository::new(conn);
    match compute_median_rows(&repo, Some(&since_s), Some(&until_s), window) {
        Ok(medians) => (200, json!({ "success": true, "medians": medians })),
        Err(e) => (500, json!({ "success": false, "error": e.to_string() })),
    }
}

/// Mirrors `GET /report/measurements/regression`. Owned `Connection` — see
/// [`report_measurements_json`].
pub fn report_measurement_regression_json(conn: Connection, days: u32) -> (u16, Value) {
    let days = clamp_days(days);
    let anchor = Local::now().date_naive();
    let since = anchor - Duration::days(i64::from(days) - 1);
    let since_s = since.format("%Y-%m-%d").to_string();
    let until_s = anchor.format("%Y-%m-%d").to_string();

    let repo = BodyRepository::new(conn);
    let all = match repo.list_measurements(Some(&since_s), Some(&until_s)) {
        Ok(all) => all,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let mut daily = daily_last_measurements(&all);
    daily.reverse();

    let dates: Vec<String> = daily.iter().map(|m| m.date.clone()).collect();
    let regression_field = |values: Vec<Option<f64>>| -> Value {
        let series = build_regression_series(&dates, &values, since);
        json!({
            "dates": series.dates,
            "values": series.values,
            "reg": series.reg,
            "ci_lo": series.ci_lo,
            "ci_hi": series.ci_hi,
            "r_squared": series.r_squared,
        })
    };

    let metrics = json!({
        "weight_kg": regression_field(daily.iter().map(|m| m.weight_kg).collect()),
        "body_fat_pct": regression_field(daily.iter().map(|m| m.body_fat_pct).collect()),
        "skeletal_muscle_pct": regression_field(daily.iter().map(|m| m.skeletal_muscle_pct).collect()),
        "visceral_fat_level": regression_field(
            daily.iter().map(|m| m.visceral_fat_level.map(|v| v as f64)).collect(),
        ),
        "resting_metabolism_kcal": regression_field(
            daily
                .iter()
                .map(|m| m.resting_metabolism_kcal.map(|v| v as f64))
                .collect(),
        ),
    });

    (
        200,
        json!({ "success": true, "since": since_s, "metrics": metrics }),
    )
}

// ---------------------------------------------------------------------------
// Export — fire-and-forget CSV/TSV/text, no
// restore path. Returns rendered text in `content`; Kotlin writes it to a
// cache file and hands that to the share sheet.
// ---------------------------------------------------------------------------

fn clamp_export_days(days: u32) -> u32 {
    days.clamp(1, 3650)
}

fn parse_export_format(format: &str) -> Option<ExportFormat> {
    match format {
        "csv" => Some(ExportFormat::Csv),
        "tsv" => Some(ExportFormat::Tsv),
        "text" => Some(ExportFormat::Text),
        _ => None,
    }
}

/// Borrowed `Connection` — food log reads never need `BodyRepository`'s
/// owned-connection shape, same as [`list_products_json`].
pub fn export_food_log_json(conn: &Connection, format: &str, days: u32) -> (u16, Value) {
    let Some(format) = parse_export_format(format) else {
        return (400, json!({ "success": false, "error": "unknown format" }));
    };
    let (since, until) = match export::resolve_days_range(clamp_export_days(days)) {
        Ok(range) => range,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let entries = match export::fetch_food_log(conn, Some(&since), Some(&until)) {
        Ok(entries) => entries,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let count = entries.len();
    let content = export::render_food_export(&entries, format, Some(&since), Some(&until));
    let filename =
        export::default_export_filename(ExportLogType::Food, format, Some(&since), Some(&until));
    (
        200,
        json!({
            "success": true,
            "log_type": export::log_type_str(ExportLogType::Food),
            "format": export::format_str(format),
            "since": since,
            "until": until,
            "count": count,
            "filename": filename,
            "content": content,
        }),
    )
}

/// Owned `Connection` — `BodyRepository`'s shape, see
/// [`report_measurements_json`]'s doc comment.
pub fn export_body_log_json(conn: Connection, format: &str, days: u32) -> (u16, Value) {
    let Some(format) = parse_export_format(format) else {
        return (400, json!({ "success": false, "error": "unknown format" }));
    };
    let (since, until) = match export::resolve_days_range(clamp_export_days(days)) {
        Ok(range) => range,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let entries = match export::fetch_body_log(conn, Some(&since), Some(&until)) {
        Ok(entries) => entries,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let count = entries.len();
    let content = export::render_body_export(&entries, format, Some(&since), Some(&until));
    let filename =
        export::default_export_filename(ExportLogType::Body, format, Some(&since), Some(&until));
    (
        200,
        json!({
            "success": true,
            "log_type": export::log_type_str(ExportLogType::Body),
            "format": export::format_str(format),
            "since": since,
            "until": until,
            "count": count,
            "filename": filename,
            "content": content,
        }),
    )
}

// ---------------------------------------------------------------------------
// Report export — same fire-and-forget shape
// as the log export above, but for the computed macros/extended/micros/
// measurements reports the Reports hub shows.
// ---------------------------------------------------------------------------

fn parse_report_export_type(report_type: &str) -> Option<ReportExportType> {
    match report_type {
        "macros" => Some(ReportExportType::Macros),
        "extended" => Some(ReportExportType::Extended),
        "micros" => Some(ReportExportType::Micros),
        "measurements" => Some(ReportExportType::Measurements),
        _ => None,
    }
}

/// Macros/extended/micros only — borrowed `Connection`, same as
/// [`nutrition_daily_macros_json`] etc. Use
/// [`export_measurements_report_json`] for measurements.
pub fn export_nutrition_report_json(
    conn: &Connection,
    report_type: &str,
    format: &str,
    days: u32,
) -> (u16, Value) {
    let Some(format) = parse_export_format(format) else {
        return (400, json!({ "success": false, "error": "unknown format" }));
    };
    let Some(report_type) = parse_report_export_type(report_type) else {
        return (
            400,
            json!({ "success": false, "error": "unknown report type" }),
        );
    };
    if report_type == ReportExportType::Measurements {
        return (
            400,
            json!({ "success": false, "error": "measurements must use export_measurements_report_json" }),
        );
    }
    let (since, until) = match export::resolve_days_range(clamp_export_days(days)) {
        Ok(range) => range,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let (content, count) = match report_export::render_nutrition_export(
        conn,
        report_type,
        format,
        Some(&since),
        Some(&until),
    ) {
        Ok(result) => result,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let filename = report_export::default_report_export_filename(
        report_type,
        format,
        Some(&since),
        Some(&until),
    );
    (
        200,
        json!({
            "success": true,
            "report_type": report_export::report_type_str(report_type),
            "format": export::format_str(format),
            "since": since,
            "until": until,
            "count": count,
            "filename": filename,
            "content": content,
        }),
    )
}

/// Owned `Connection` — `BodyRepository`'s shape, see
/// [`report_measurements_json`]'s doc comment.
pub fn export_measurements_report_json(conn: Connection, format: &str, days: u32) -> (u16, Value) {
    let Some(format) = parse_export_format(format) else {
        return (400, json!({ "success": false, "error": "unknown format" }));
    };
    let (since, until) = match export::resolve_days_range(clamp_export_days(days)) {
        Ok(range) => range,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let entries = match export::fetch_body_log(conn, Some(&since), Some(&until)) {
        Ok(entries) => entries,
        Err(e) => return (500, json!({ "success": false, "error": e.to_string() })),
    };
    let count = entries.len();
    let content = export::render_body_export(&entries, format, Some(&since), Some(&until));
    let filename = report_export::default_report_export_filename(
        ReportExportType::Measurements,
        format,
        Some(&since),
        Some(&until),
    );
    (
        200,
        json!({
            "success": true,
            "report_type": report_export::report_type_str(ReportExportType::Measurements),
            "format": export::format_str(format),
            "since": since,
            "until": until,
            "count": count,
            "filename": filename,
            "content": content,
        }),
    )
}

fn load_outcome_json(outcome: LoadOutcome) -> (u16, Value) {
    match outcome {
        LoadOutcome::Failed { diagnostics } => (
            failed_status(&diagnostics),
            json!({ "success": false, "diagnostics": diagnostics }),
        ),
        LoadOutcome::CheckOnly(_) => (
            500,
            json!({ "success": false, "error": "unexpected check_only" }),
        ),
        LoadOutcome::Load(payload) => {
            let report = &payload.report;
            let until = mutable_until_for(&report.first_loaded_at, payload.window_hours);
            (
                200,
                json!({
                    "success": true,
                    "mode": "load",
                    "uuid": report.uuid,
                    "dry_run": report.dry_run,
                    "first_loaded_at": report.first_loaded_at,
                    "mutable_until": until,
                    "mutable_window_hours": payload.window_hours,
                    "inserted": report.inserted,
                    "ids": report.ids,
                    "scale_inserted": report.scale_inserted,
                    "scale_ids": report.scale_ids,
                    "sleep_inserted": report.sleep_inserted,
                    "sleep_ids": report.sleep_ids,
                    "items": payload.items,
                    "products": report.products,
                    "diagnostics": payload.diagnostics,
                }),
            )
        }
    }
}

fn reload_outcome_json(outcome: ReloadOutcome) -> (u16, Value) {
    match outcome {
        ReloadOutcome::Failed { diagnostics } => (
            failed_status(&diagnostics),
            json!({ "success": false, "diagnostics": diagnostics }),
        ),
        ReloadOutcome::CheckOnly(_) => (
            500,
            json!({ "success": false, "error": "unexpected check_only" }),
        ),
        ReloadOutcome::Reload(payload) => {
            let report = &payload.report;
            let until = mutable_until_for(&report.first_loaded_at, payload.window_hours);
            (
                200,
                json!({
                    "success": true,
                    "mode": "reload",
                    "uuid": report.uuid,
                    "dry_run": report.dry_run,
                    "first_loaded_at": report.first_loaded_at,
                    "mutable_until": until,
                    "mutable_window_hours": payload.window_hours,
                    "totals": {
                        "inserted": report.totals.inserted,
                        "soft_deleted": report.totals.soft_deleted,
                        "unchanged": report.totals.unchanged,
                    },
                    "scale_totals": {
                        "inserted": report.scale_totals.inserted,
                        "soft_deleted": report.scale_totals.soft_deleted,
                        "unchanged": report.scale_totals.unchanged,
                    },
                    "sleep_totals": {
                        "inserted": report.sleep_totals.inserted,
                        "soft_deleted": report.sleep_totals.soft_deleted,
                        "unchanged": report.sleep_totals.unchanged,
                    },
                    "pruned_buckets": report.pruned_buckets,
                    "actions": report.actions,
                    "products": report.products,
                    "diagnostics": payload.diagnostics,
                }),
            )
        }
    }
}

fn failed_status(diags: &[rcl::Diagnostic]) -> u16 {
    let code = diags
        .iter()
        .find(|d| d.is_error())
        .map(|d| d.code.as_str())
        .unwrap_or("");
    match code {
        "uuid_unknown" => 404,
        "uuid_already_loaded" | "uuid_window_expired" => 409,
        _ => 422,
    }
}

fn document_status_json(status: &DocumentStatus) -> Value {
    json!({
        "uuid_state": uuid_state_json(&status.uuid_state),
        "summary": {
            "would_insert": status.summary.would_insert,
            "in_sync": status.summary.in_sync,
            "invalid": status.summary.invalid,
            "would_soft_delete": status.summary.would_soft_delete,
        },
        "lines": status.lines.iter().map(line_status_json).collect::<Vec<_>>(),
        "origin_diagnostics": status.origin_diagnostics,
        "check_diagnostics": status.check_diagnostics,
    })
}

fn uuid_state_json(state: &UuidState) -> Value {
    match state {
        UuidState::Unknown => json!({ "state": "unknown" }),
        UuidState::NotLoaded => json!({ "state": "not_loaded" }),
        UuidState::Mutable {
            first_loaded_at,
            mutable_until,
            live_count,
        } => json!({
            "state": "mutable",
            "first_loaded_at": first_loaded_at,
            "mutable_until": mutable_until,
            "live_count": live_count,
        }),
        UuidState::Stale {
            first_loaded_at,
            mutable_until,
            live_count,
        } => json!({
            "state": "stale",
            "first_loaded_at": first_loaded_at,
            "mutable_until": mutable_until,
            "live_count": live_count,
        }),
    }
}

fn line_status_json(line: &LineStatus) -> Value {
    let write = match &line.status {
        LineWriteStatus::Invalid => "invalid",
        LineWriteStatus::NotLoaded => "not_loaded",
        LineWriteStatus::WouldInsert => "would_insert",
        LineWriteStatus::InSync { .. } => "in_sync",
        LineWriteStatus::WindowClosed => "window_closed",
    };
    let entity_id = match line.status {
        LineWriteStatus::InSync { entity_id } => Some(entity_id),
        _ => None,
    };
    json!({
        "write": write,
        "label": line.status.label_with_id(),
        "entity_id": entity_id,
        "product_id": line.product_id,
        "bucket": line.bucket,
        "consumed_at": line.consumed_at,
        "span": {
            "line": line.span.line,
            "column": line.span.column,
            "end_line": line.span.end_line,
            "end_column": line.span.end_column,
        },
    })
}
