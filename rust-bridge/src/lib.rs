//! Android native bridge: a `ping` smoke-test entry point plus the
//! embedded-engine bindings (`engine`, `mirror`) over recomplog-core.

mod engine;
mod mirror;

use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;

#[no_mangle]
pub extern "system" fn Java_com_recomplog_chat_standalone_NativeBridge_ping(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    match env.new_string("pong from rust") {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}
