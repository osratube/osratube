package com.osratube.desktop

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

class ComposeVideoRenderer : RenderCallbackAdapter(), BufferFormatCallback {

    private val frameInProgress = AtomicBoolean(false)
    private val frameState = MutableStateFlow<ImageBitmap?>(null)
    private var pixels = IntArray(0)

    @Volatile
    private var frameWidth: Int = 0

    @Volatile
    private var frameHeight: Int = 0

    val frames: StateFlow<ImageBitmap?> = frameState.asStateFlow()

    override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
        allocate(sourceWidth, sourceHeight, sourceWidth, sourceHeight)
        return RV32BufferFormat(sourceWidth, sourceHeight)
    }

    override fun newFormatSize(
        bufferWidth: Int,
        bufferHeight: Int,
        displayWidth: Int,
        displayHeight: Int
    ) {
        allocate(bufferWidth, bufferHeight, displayWidth, displayHeight)
    }

    override fun allocatedBuffers(buffers: Array<ByteBuffer>) = Unit

    override fun onDisplay(mediaPlayer: MediaPlayer, buffer: IntArray) {
        if (!frameInProgress.compareAndSet(false, true)) {
            return
        }
        try {
            val width = frameWidth
            val height = frameHeight
            if (width <= 0 || height <= 0 || buffer.size < width * height) {
                return
            }
            val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
            image.setRGB(0, 0, width, height, buffer, 0, width)
            frameState.value = image.toComposeImageBitmap()
        } finally {
            frameInProgress.set(false)
        }
    }

    @Synchronized
    private fun allocate(
        bufferWidth: Int,
        bufferHeight: Int,
        displayWidth: Int,
        displayHeight: Int
    ) {
        frameWidth = displayWidth
        frameHeight = displayHeight
        val required = maxOf(
            bufferWidth * bufferHeight,
            displayWidth * displayHeight
        )
        if (pixels.size < required) {
            pixels = IntArray(required)
            setBuffer(pixels)
        }
    }
}
