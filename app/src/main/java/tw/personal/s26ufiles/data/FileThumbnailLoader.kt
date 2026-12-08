package tw.personal.s26ufiles.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.ThumbnailUtils
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object FileThumbnailLoader {
    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "heic", "heif")
    private val VIDEO_EXTS = setOf("mp4", "mkv", "mov", "webm", "avi", "3gp")

    private val cache = object : LruCache<String, ImageBitmap>(150) {}

    fun hasThumbnailSupport(extension: String): Boolean {
        val ext = extension.lowercase()
        return ext in IMAGE_EXTS || ext in VIDEO_EXTS || ext == "apk"
    }

    suspend fun loadThumbnail(
        context: Context,
        path: String,
        extension: String,
        lastModified: Long,
    ): ImageBitmap? {
        val key = "$path@$lastModified"
        cache.get(key)?.let { return it }

        val loaded = withContext(Dispatchers.IO) {
            val file = File(path)
            if (!file.exists() || !file.isFile) return@withContext null
            val ext = extension.lowercase()
            when {
                ext in IMAGE_EXTS -> decodeSampledBitmap(file, 128, 128)?.asImageBitmap()
                ext in VIDEO_EXTS -> loadVideoThumbnail(file)?.asImageBitmap()
                ext == "apk" -> loadApkIcon(context, file)?.asImageBitmap()
                else -> null
            }
        }

        if (loaded != null) {
            cache.put(key, loaded)
        }
        return loaded
    }

    private fun decodeSampledBitmap(file: File, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var inSample = 1
            if (opts.outHeight > reqHeight || opts.outWidth > reqWidth) {
                val halfH = opts.outHeight / 2
                val halfW = opts.outWidth / 2
                while ((halfH / inSample) >= reqHeight && (halfW / inSample) >= reqWidth) {
                    inSample *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadVideoThumbnail(file: File): Bitmap? {
        return try {
            ThumbnailUtils.createVideoThumbnail(file, Size(128, 128), null)
        } catch (_: Throwable) {
            null
        }
    }

    private fun loadApkIcon(context: Context, file: File): Bitmap? {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    file.absolutePath,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(file.absolutePath, 0)
            }
            val appInfo = pkgInfo?.applicationInfo ?: return null
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
            val drawable = appInfo.loadIcon(pm)
            drawableToBitmap(drawable)
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bmp
    }
}
