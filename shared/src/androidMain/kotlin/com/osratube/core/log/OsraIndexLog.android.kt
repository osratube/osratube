package com.osratube.core.log

actual fun osraIndexLog(message: String) {
    android.util.Log.d("OsraIndex", message)
}
