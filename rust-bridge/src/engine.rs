//! JNI glue for `com.recomplog.chat.standalone.NativeEngine`: open a local
//! SQLite DB via `recomplog_core::db::open_db` and run check/load/reload/status,
//! search, reports and exports through it, returning JSON (see `mirror.rs`)
//! with an extra `http_code` field that the Kotlin parsers read.
//!
//! Kotlin holds the returned handle (a boxed `EngineHandle` pointer) and
//! passes it back on every call; a `Mutex` serializes access to the
//! connection (single in-process writer).

use std::sync::Mutex;

use jni::objects::{JClass, JString};
use jni::sys::{jboolean, jlong, jstring};
use jni::JNIEnv;
use rusqlite::Connection;
use serde_json::Value;

use crate::mirror;

struct EngineHandle {
    conn: Mutex<Connection>,
    /// Re-opened (fresh `recomplog_core::db::open_db`) by the measurement
    /// reports, which need an owned `Connection` for `BodyRepository`.
    db_path: String,
}

fn respond(env: &mut JNIEnv, http_code: u16, body: Value) -> jstring {
    let mut body = body;
    if let Value::Object(map) = &mut body {
        map.insert("http_code".to_string(), Value::from(http_code));
    }
    let text = serde_json::to_string(&body).unwrap_or_else(|_| "{}".to_string());
    match env.new_string(text) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn error_response(env: &mut JNIEnv, http_code: u16, message: impl Into<String>) -> jstring {
    respond(
        env,
        http_code,
        serde_json::json!({ "success": false, "error": message.into() }),
    )
}

fn get_string(env: &mut JNIEnv, s: &JString) -> Option<String> {
    env.get_string(s).ok().map(|s| s.into())
}

/// # Safety
/// `handle` must be `0` or a value previously returned by `openDb` that has
/// not yet been passed to `closeDb`.
unsafe fn handle_ref<'a>(handle: jlong) -> Option<&'a EngineHandle> {
    if handle == 0 {
        None
    } else {
        Some(&*(handle as *const EngineHandle))
    }
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_openDb(
    mut env: JNIEnv,
    _class: JClass,
    path: JString,
) -> jlong {
    let Some(path) = get_string(&mut env, &path) else {
        let _ = env.throw_new("java/lang/IllegalArgumentException", "invalid path string");
        return 0;
    };
    match recomplog_core::db::open_db(Some(&path)) {
        Ok(conn) => {
            let handle = Box::new(EngineHandle {
                conn: Mutex::new(conn),
                db_path: path,
            });
            Box::into_raw(handle) as jlong
        }
        Err(e) => {
            let _ = env.throw_new("java/lang/RuntimeException", e.to_string());
            0
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_closeDb(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle == 0 {
        return;
    }
    // Safety: `handle` came from `openDb` and Kotlin promises to call this
    // at most once per handle (NativeEngine.close()).
    unsafe {
        drop(Box::from_raw(handle as *mut EngineHandle));
    }
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_check(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    source: JString,
) -> jstring {
    // Safety: see `handle_ref`; Kotlin only ever passes handles from `openDb`.
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(source) = get_string(&mut env, &source) else {
        return error_response(&mut env, 0, "invalid source string");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::check_json(&conn, &source);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_load(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    source: JString,
    dry_run: jboolean,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(source) = get_string(&mut env, &source) else {
        return error_response(&mut env, 0, "invalid source string");
    };
    let mut conn = h.conn.lock().unwrap();
    let (code, body) = mirror::load_json(&mut conn, &source, dry_run != 0);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_reload(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    source: JString,
    dry_run: jboolean,
    prune_missing_times: jboolean,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(source) = get_string(&mut env, &source) else {
        return error_response(&mut env, 0, "invalid source string");
    };
    let mut conn = h.conn.lock().unwrap();
    let (code, body) =
        mirror::reload_json(&mut conn, &source, dry_run != 0, prune_missing_times != 0);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_uuidStatus(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    uuid: JString,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(uuid) = get_string(&mut env, &uuid) else {
        return error_response(&mut env, 0, "invalid uuid string");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::uuid_status_json(&conn, &uuid);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_searchProducts(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    query: JString,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(query) = get_string(&mut env, &query) else {
        return error_response(&mut env, 0, "invalid query string");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::list_products_json(&conn, Some(&query));
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_searchFoundation(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    query: JString,
    limit: jni::sys::jint,
    lang: JString,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(query) = get_string(&mut env, &query) else {
        return error_response(&mut env, 0, "invalid query string");
    };
    let lang = get_string(&mut env, &lang).unwrap_or_default();
    let conn = h.conn.lock().unwrap();
    let (code, body) =
        mirror::search_foundation_json(&conn, &query, i64::from(limit.max(0)), &lang);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_nutritionDailyMacros(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::nutrition_daily_macros_json(&conn, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_nutritionDailyExtended(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::nutrition_daily_extended_json(&conn, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_nutritionDailyMicros(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::nutrition_daily_micros_json(&conn, days.max(0) as u32);
    respond(&mut env, code, body)
}

/// Opens a second, independent connection to the same DB file — see
/// [`mirror::report_measurements_json`]'s doc comment.
fn reopen_for_report(h: &EngineHandle) -> Result<Connection, String> {
    recomplog_core::db::open_db(Some(&h.db_path)).map_err(|e| e.to_string())
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_reportMeasurements(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let conn = match reopen_for_report(h) {
        Ok(c) => c,
        Err(e) => return error_response(&mut env, 500, e),
    };
    let (code, body) = mirror::report_measurements_json(conn, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_reportMeasurementMedians(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    days: jni::sys::jint,
    window: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let conn = match reopen_for_report(h) {
        Ok(c) => c,
        Err(e) => return error_response(&mut env, 500, e),
    };
    let (code, body) =
        mirror::report_measurement_medians_json(conn, days.max(0) as u32, i64::from(window));
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_exportFoodLog(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    format: JString,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(format) = get_string(&mut env, &format) else {
        return error_response(&mut env, 0, "invalid format string");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) = mirror::export_food_log_json(&conn, &format, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_exportBodyLog(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    format: JString,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(format) = get_string(&mut env, &format) else {
        return error_response(&mut env, 0, "invalid format string");
    };
    let conn = match reopen_for_report(h) {
        Ok(c) => c,
        Err(e) => return error_response(&mut env, 500, e),
    };
    let (code, body) = mirror::export_body_log_json(conn, &format, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_exportNutritionReport(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    report_type: JString,
    format: JString,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(report_type) = get_string(&mut env, &report_type) else {
        return error_response(&mut env, 0, "invalid report type string");
    };
    let Some(format) = get_string(&mut env, &format) else {
        return error_response(&mut env, 0, "invalid format string");
    };
    let conn = h.conn.lock().unwrap();
    let (code, body) =
        mirror::export_nutrition_report_json(&conn, &report_type, &format, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_exportMeasurementsReport(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    format: JString,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let Some(format) = get_string(&mut env, &format) else {
        return error_response(&mut env, 0, "invalid format string");
    };
    let conn = match reopen_for_report(h) {
        Ok(c) => c,
        Err(e) => return error_response(&mut env, 500, e),
    };
    let (code, body) = mirror::export_measurements_report_json(conn, &format, days.max(0) as u32);
    respond(&mut env, code, body)
}

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeEngine_reportMeasurementRegression(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    days: jni::sys::jint,
) -> jstring {
    let Some(h) = (unsafe { handle_ref(handle) }) else {
        return error_response(&mut env, 0, "invalid engine handle");
    };
    let conn = match reopen_for_report(h) {
        Ok(c) => c,
        Err(e) => return error_response(&mut env, 500, e),
    };
    let (code, body) = mirror::report_measurement_regression_json(conn, days.max(0) as u32);
    respond(&mut env, code, body)
}
