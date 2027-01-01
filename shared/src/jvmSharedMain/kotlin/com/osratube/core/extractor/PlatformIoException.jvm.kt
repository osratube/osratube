package com.osratube.core.extractor

actual open class PlatformIoException actual constructor(
    message: String?,
    cause: Throwable?
) : java.io.IOException(message, cause)
