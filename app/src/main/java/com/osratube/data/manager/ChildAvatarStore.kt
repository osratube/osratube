package com.osratube.data.manager

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream

object ChildAvatarStore {
    private const val AVATAR_DIR = "child_avatars"
    private const val TARGET_SIZE = 512

    fun saveAvatar(
        context: Context,
        profileId: String,
        uri: Uri,
        previousPath: String? = null
    ): String? {
        return runCatching {
            val directory = File(context.filesDir, AVATAR_DIR).apply { mkdirs() }
            val target = File(directory, "${profileId}_${System.currentTimeMillis()}.jpg")
            val bitmap = decodeBitmap(context, uri) ?: return null
            FileOutputStream(target).use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
            }
            bitmap.recycle()
            if (target.length() > 0L) {
                deleteAvatar(context, previousPath)
                target.absolutePath
            } else {
                target.delete()
                null
            }
        }.getOrNull()
    }

    fun deleteAvatar(context: Context, avatarPath: String?) {
        if (avatarPath.isNullOrBlank()) return
        val directory = File(context.filesDir, AVATAR_DIR)
        val file = File(avatarPath)
        if (file.parentFile == directory) {
            file.delete()
        }
    }

    private fun decodeBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val longest = maxOf(width, height)
                if (longest > TARGET_SIZE) {
                    val scale = TARGET_SIZE.toFloat() / longest
                    decoder.setTargetSize(
                        (width * scale).toInt().coerceAtLeast(1),
                        (height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sampleSize > TARGET_SIZE * 2) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val rotation = context.contentResolver.openInputStream(uri)?.use { input ->
            when (ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
        val rotated = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }

        val longest = maxOf(rotated.width, rotated.height)
        if (longest <= TARGET_SIZE) return rotated

        val scale = TARGET_SIZE.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            rotated,
            (rotated.width * scale).toInt().coerceAtLeast(1),
            (rotated.height * scale).toInt().coerceAtLeast(1),
            true
        )
        if (scaled !== rotated) rotated.recycle()
        return scaled
    }
}
