package com.tmplayer.data

/** Independent Telegram search cursors for the file manager's attachment categories. */
data class TelegramFileCursors(
    val photo: Long = 0,
    val document: Long = 0,
    val video: Long = 0,
    val animation: Long = 0,
    val photoDone: Boolean = false,
    val documentDone: Boolean = false,
    val videoDone: Boolean = false,
    val animationDone: Boolean = false,
) {
    val allDone: Boolean
        get() = photoDone && documentDone && videoDone && animationDone
}

/** One merged page of files from a Telegram chat. */
data class TelegramFilePage(
    val files: List<TelegramFile>,
    val next: TelegramFileCursors,
    val done: Boolean,
)
