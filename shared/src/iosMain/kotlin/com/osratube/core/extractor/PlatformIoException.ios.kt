package com.osratube.core.extractor

actual open class PlatformIoException actual constructor(
    message: String?,
    cause: Throwable?
) : Exception(message, cause)
