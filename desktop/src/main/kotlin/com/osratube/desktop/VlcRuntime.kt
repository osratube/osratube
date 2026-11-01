package com.osratube.desktop

import java.io.File
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery

data class VlcRuntimeStatus(
    val factory: MediaPlayerFactory?
)

object VlcRuntime {

    @Volatile
    private var cached: VlcRuntimeStatus? = null

    @Synchronized
    fun status(): VlcRuntimeStatus {
        cached?.let { return it }
        val result = initialize()
        if (result.factory != null) {
            cached = result
        }
        return result
    }

    private fun initialize(): VlcRuntimeStatus {
        val bundled = findBundledRuntime()
        if (bundled != null) {
            prependJnaLibraryPath(bundled)
        }

        val discovery = NativeDiscovery()
        if (!runCatching { discovery.discover() }.getOrDefault(false)) {
            return VlcRuntimeStatus(factory = null)
        }

        val args = mutableListOf("--no-video-title-show")
        val plugins = bundled?.let { File(it, "plugins") }
        if (plugins != null && plugins.isDirectory) {
            args += "--plugin-path=${plugins.absolutePath}"
        }

        val factory = runCatching {
            MediaPlayerFactory(discovery, *args.toTypedArray())
        }.getOrNull()

        return VlcRuntimeStatus(factory = factory)
    }

    private fun findBundledRuntime(): File? {
        val candidates = buildList {
            resourcesDir()?.let { dir ->
                add(File(dir, "vlc"))
                add(dir)
            }
            appDir()?.let { dir ->
                add(File(dir, "vlc"))
                add(dir)
            }
            val userDir = System.getProperty("user.dir")?.let(::File)
            if (userDir != null) {
                add(File(userDir, "vlc"))
                add(userDir)
            }
        }.distinct()

        return candidates.firstOrNull { dir ->
            if (isWindows()) {
                File(dir, "libvlc.dll").isFile && File(dir, "libvlccore.dll").isFile
            } else {
                hasLinuxLibrary(dir, "libvlc") && hasLinuxLibrary(dir, "libvlccore")
            }
        }
    }

    private fun resourcesDir(): File? {
        return System.getProperty("compose.application.resources.dir")
            ?.takeIf { it.isNotBlank() }
            ?.let(::File)
    }

    private fun appDir(): File? {
        return runCatching {
            val location = VlcRuntime::class.java.protectionDomain.codeSource.location
            val file = File(location.toURI())
            if (file.isDirectory) file else file.parentFile
        }.getOrNull()
    }

    private fun hasLinuxLibrary(dir: File, name: String): Boolean {
        val files = dir.listFiles() ?: return false
        val pattern = Regex("^${Regex.escape(name)}\\.so(\\..*)?$")
        return files.any { it.isFile && pattern.matches(it.name) }
    }

    private fun prependJnaLibraryPath(dir: File) {
        val existing = System.getProperty("jna.library.path")
        val updated = if (existing.isNullOrBlank()) {
            dir.absolutePath
        } else {
            dir.absolutePath + File.pathSeparator + existing
        }
        System.setProperty("jna.library.path", updated)
    }

    private fun isWindows(): Boolean {
        return System.getProperty("os.name").orEmpty().startsWith("Win", ignoreCase = true)
    }
}
