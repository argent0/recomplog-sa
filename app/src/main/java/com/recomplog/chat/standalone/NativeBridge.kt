package com.recomplog.chat.standalone

/**
 * Minimal JNI entry point (`ping`) used by a device test to prove the
 * cargo-ndk-built library loads.
 */
object NativeBridge {
    init {
        System.loadLibrary("recomplog_android_bridge")
    }

    external fun ping(): String
}
