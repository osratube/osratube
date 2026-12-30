package com.osratube.core.extractor

/**
 * Common base for network/IO-related indexing exceptions.
 * On JVM/Android this actual type extends java.io.IOException so existing IOException/Exception
 * handlers in platform code catch it; on other targets it extends Exception.
 */
expect open class PlatformIoException : Exception {
    constructor(message: String? = null, cause: Throwable? = null)
}
