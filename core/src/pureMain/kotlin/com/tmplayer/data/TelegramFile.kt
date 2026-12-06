package com.tmplayer.data

import com.tmplayer.i18n.L

/**
 * A Telegram attachment as it appears in a file-manager listing. This is deliberately independent
 * of TDLib so classification, filtering and ordering can be tested without an account or a device.
 */
@androidx.compose.runtime.Immutable
data class TelegramFile(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val fileName: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0,
    val date: Int = 0,
    val canBeSaved: Boolean = true,
    val isDownloaded: Boolean = false,
    val caption: String = "",
) {
    /** Stable across refreshes and independent of the current display name. */
    val id: String get() = "$chatId:$messageId"

    /** A safe display name when Telegram supplied no filename. */
    val displayName: String
        get() = fileName.trim().substringAfterLast('/').substringAfterLast('\\')
            .takeIf { it.isNotBlank() } ?: L.mediaUntitledFile

    /** Classification is derived rather than persisted, so a corrected MIME type is reflected. */
    val kind: TelegramFileKind get() = TelegramFiles.kindOf(fileName, mimeType)

    /** Searchable text, including the caption that often describes an attachment. */
    val searchText: String
        get() = listOf(displayName, mimeType, caption).filter { it.isNotBlank() }
            .joinToString(" ").lowercase()
}

/** File-manager categories, kept distinct from the player's video-only [MediaItem]. */
enum class TelegramFileKind {
    Photo,
    Video,
    Audio,
    Archive,
    Document,
    Other,
}

/** Sort orders available to a file-manager listing. */
enum class TelegramFileSort {
    Name,
    Newest,
    Oldest,
    Largest,
    Smallest,
}

/** Pure rules shared by the Telegram file browser and its tests. */
object TelegramFiles {

    private val photoExtensions = setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "bmp", "gif", "tif", "tiff", "avif")
    private val audioExtensions = setOf("mp3", "m4a", "aac", "ogg", "opus", "flac", "wav", "wma", "alac", "aiff", "amr", "mid", "midi")
    private val archiveExtensions = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst", "z01", "r00")

    /** Classifies a filename and MIME type without trusting either to be well-formed. */
    fun kindOf(fileName: String, mimeType: String = ""): TelegramFileKind {
        val name = fileName.trim().substringAfterLast('/').substringAfterLast('\\').lowercase()
        val extension = name.substringAfterLast('.', "").takeIf { it != name }.orEmpty()
        val mime = mimeType.substringBefore(';').trim().lowercase()

        // A video extension wins over a misleading generic MIME type. Archives are never sent
        // to the video decoder just because their names contain a video filename.
        if (Archives.kindOf(name, mime) != null || extension in archiveExtensions) return TelegramFileKind.Archive
        if (extension in MediaText.VIDEO_EXTENSIONS || mime.startsWith("video/")) return TelegramFileKind.Video
        if (extension in photoExtensions || mime.startsWith("image/")) return TelegramFileKind.Photo
        if (extension in audioExtensions || mime.startsWith("audio/")) return TelegramFileKind.Audio
        if (mime.isNotBlank() || extension.isNotBlank()) return TelegramFileKind.Document
        return TelegramFileKind.Other
    }

    /** Applies category, download and case-insensitive text filters in one place. */
    fun filter(
        files: List<TelegramFile>,
        kind: TelegramFileKind? = null,
        downloadedOnly: Boolean = false,
        query: String = "",
    ): List<TelegramFile> {
        val needle = query.trim().lowercase()
        return files.filter { file ->
            (kind == null || file.kind == kind) &&
                (!downloadedOnly || file.isDownloaded) &&
                (needle.isEmpty() || file.searchText.contains(needle))
        }
    }

    /** Stable sorting with message identity as the tie-breaker. */
    fun sort(files: List<TelegramFile>, order: TelegramFileSort): List<TelegramFile> =
        when (order) {
            TelegramFileSort.Name -> files.sortedWith(compareBy<TelegramFile> { it.displayName.lowercase() }.thenBy { it.id })
            TelegramFileSort.Newest -> files.sortedWith(compareByDescending<TelegramFile> { it.date }.thenBy { it.id })
            TelegramFileSort.Oldest -> files.sortedWith(compareBy<TelegramFile> { it.date }.thenBy { it.id })
            TelegramFileSort.Largest -> files.sortedWith(compareByDescending<TelegramFile> { it.sizeBytes }.thenBy { it.id })
            TelegramFileSort.Smallest -> files.sortedWith(compareBy<TelegramFile> { it.sizeBytes }.thenBy { it.id })
        }
}
