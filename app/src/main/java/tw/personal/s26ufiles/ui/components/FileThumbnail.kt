package tw.personal.s26ufiles.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.data.FileThumbnailLoader
import tw.personal.s26ufiles.domain.FileEntry

@Composable
fun FileThumbnail(
    entry: FileEntry,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val supportsThumb = !entry.isDirectory && FileThumbnailLoader.hasThumbnailSupport(entry.extension)
    var bitmap by remember(entry.path, entry.lastModified) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(entry.path, entry.lastModified) {
        if (supportsThumb) {
            bitmap = FileThumbnailLoader.loadThumbnail(
                context = context,
                path = entry.path,
                extension = entry.extension,
                lastModified = entry.lastModified,
            )
        }
    }

    val currentBitmap = bitmap
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap,
            contentDescription = entry.name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp)),
        )
        return
    }

    val (icon, tint, bg) = when {
        entry.isDirectory -> Triple(
            Icons.Default.Folder,
            Color(0xFFE0911B),
            Color(0xFFFFF3DC),
        )
        entry.extension == "zip" || entry.extension == "rar" || entry.extension == "7z" -> Triple(
            Icons.Default.FolderZip,
            Color(0xFF7B4B94),
            Color(0xFFF3E8FF),
        )
        entry.extension == "pdf" -> Triple(
            Icons.Default.PictureAsPdf,
            Color(0xFFC62828),
            Color(0xFFFFEBEE),
        )
        entry.extension == "apk" -> Triple(
            Icons.Default.Android,
            Color(0xFF2E7D32),
            Color(0xFFE8F5E9),
        )
        entry.extension in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp") -> Triple(
            Icons.Default.Image,
            Color(0xFF1565C0),
            Color(0xFFE3F2FD),
        )
        entry.extension in setOf("mp4", "mkv", "mov", "webm", "avi", "3gp") -> Triple(
            Icons.Default.VideoFile,
            Color(0xFFAD1457),
            Color(0xFFFCE4EC),
        )
        entry.extension in setOf("mp3", "m4a", "wav", "flac", "ogg", "aac") -> Triple(
            Icons.Default.AudioFile,
            Color(0xFF00838F),
            Color(0xFFE0F7FA),
        )
        entry.extension in setOf("kt", "java", "py", "js", "ts", "json", "xml", "html", "css", "sh", "ps1") -> Triple(
            Icons.Default.Code,
            Color(0xFF37474F),
            Color(0xFFECEFF1),
        )
        entry.extension in setOf("txt", "md", "log", "csv", "doc", "docx") -> Triple(
            Icons.Default.Description,
            Color(0xFF283593),
            Color(0xFFE8EAF6),
        )
        else -> Triple(
            Icons.AutoMirrored.Filled.InsertDriveFile,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = entry.name,
            tint = tint,
            modifier = Modifier.fillMaxSize(0.58f),
        )
    }
}
