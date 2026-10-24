package com.osratube.core.util

import platform.Foundation.NSDate

internal actual fun nowMillis(): Long =
    (NSDate().timeIntervalSince1970 * 1000.0).toLong()
