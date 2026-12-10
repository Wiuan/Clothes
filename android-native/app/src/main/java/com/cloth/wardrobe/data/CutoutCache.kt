package com.cloth.wardrobe.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

/**
 * 从原图四边去掉连在边上的浅色底，缓存透明 PNG。原图 jpg 不改，导出仍只用 jpg。
 * 抠掉面积过小或几乎整张被抠空时不采用，避免白衣服被吃掉后每次重试。
 */
object CutoutCache {
    private const val MAX_EDGE = 800
    private val locks = ConcurrentHashMap<String, Any>()
    /** 解码和抠底同一时间只跑一张，避免搭配列表一点开就占满内存。 */
    private val generationLock = Any()

    fun displayFile(context: Context, ref: String): File {
        val source = ImageStore.fileForRef(context, ref)
        val cutout = cutoutFile(context, ref)
        if (cutout.isFile && source.isFile && cutout.lastModified() >= source.lastModified()) {
            return cutout
        }
        return source
    }

    fun ensure(context: Context, ref: String): File {
        val source = ImageStore.fileForRef(context, ref)
        if (!source.isFile) return source
        val cutout = cutoutFile(context, ref)
        val skip = skipFile(context, ref)
        if (cutout.isFile && cutout.lastModified() >= source.lastModified()) return cutout
        if (skip.isFile && skip.lastModified() >= source.lastModified()) return source
        val lock = locks.getOrPut(ref) { Any() }
        synchronized(generationLock) {
            synchronized(lock) {
            if (cutout.isFile && cutout.lastModified() >= source.lastModified()) return cutout
            if (skip.isFile && skip.lastModified() >= source.lastModified()) return source
            val bitmap = decodeScaled(source)
            if (bitmap == null) {
                skip.writeText("")
                return source
            }
            try {
                if (!removeEdgeBackground(bitmap)) {
                    skip.writeText("")
                    if (cutout.exists()) cutout.delete()
                    return source
                }
                FileOutputStream(cutout).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (skip.exists()) skip.delete()
                return cutout
            } finally {
                bitmap.recycle()
            }
            }
        }
    }

    fun delete(context: Context, ref: String) {
        cutoutFile(context, ref).delete()
        skipFile(context, ref).delete()
    }

    private fun cutoutFile(context: Context, ref: String): File {
        val jpg = ImageStore.fileForRef(context, ref)
        return File(jpg.parentFile, "${jpg.nameWithoutExtension}_cutout.png")
    }

    private fun skipFile(context: Context, ref: String): File {
        val jpg = ImageStore.fileForRef(context, ref)
        return File(jpg.parentFile, "${jpg.nameWithoutExtension}_cutout.skip")
    }

    private fun decodeScaled(source: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(source.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > MAX_EDGE || bounds.outHeight / sample > MAX_EDGE) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(source.absolutePath, opts)
    }

    /** @return 是否值得保存这张透明图 */
    private fun removeEdgeBackground(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 2 || h < 2) return false
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val seen = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()
        fun enqueue(index: Int) {
            if (seen[index] || !isLightBackground(pixels[index])) return
            seen[index] = true
            queue.add(index)
        }
        for (x in 0 until w) {
            enqueue(x)
            enqueue((h - 1) * w + x)
        }
        for (y in 1 until h - 1) {
            enqueue(y * w)
            enqueue(y * w + w - 1)
        }
        var removed = 0
        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            pixels[index] = pixels[index] and 0x00FFFFFF
            removed++
            val x = index % w
            val y = index / w
            if (x > 0) enqueue(index - 1)
            if (x + 1 < w) enqueue(index + 1)
            if (y > 0) enqueue(index - w)
            if (y + 1 < h) enqueue(index + w)
        }
        val ratio = removed.toFloat() / pixels.size
        if (ratio < 0.02f || ratio > 0.88f) return false
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        return true
    }

    private fun isLightBackground(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        val lum = (r + g + b) / 3
        val spread = maxOf(r, g, b) - minOf(r, g, b)
        return lum >= 214 && spread <= 36
    }
}
