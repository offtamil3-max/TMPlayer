package com.tmplayer.data

import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessagePhoto

/**
 * Maps Telegram photo and document posts into the file-manager model.
 *
 * Video playback continues to use [MediaMapper]. This mapper deliberately does not turn a document
 * into a [MediaItem], because a file manager must retain PDFs, audio, archives and unknown types.
 */
object TelegramFileMapper {

    /**
     * The attachment in [message], or null when it is not a supported file post.
     *
     * Protected and self-destructing content may be displayed where Telegram permits it, but the
     * save permission is carried on the model and is never inferred from the file extension.
     */
    fun fromMessage(message: Message, chatProtected: Boolean = false): TelegramFile? {
        if (message.selfDestructType != null) return null
        if (message.schedulingState != null || message.sendingState != null) return null
        if (!message.restrictionInfo?.restrictionReason.isNullOrEmpty()) return null

        val mapped = when (val content = message.content) {
            is MessageDocument -> {
                val document = content.document
                if (document.document.id == 0) return null
                TelegramFile(
                    chatId = message.chatId,
                    messageId = message.id,
                    fileId = document.document.id,
                    fileName = document.fileName.orEmpty(),
                    mimeType = document.mimeType.orEmpty(),
                    sizeBytes = document.document.size.takeIf { it > 0 }
                        ?: document.document.expectedSize.coerceAtLeast(0),
                    date = message.date,
                    caption = content.caption?.text.orEmpty(),
                )
            }

            is MessagePhoto -> {
                val photo = content.photo
                val size = photo.sizes.orEmpty()
                    .filter { it.photo.id != 0 }
                    .maxByOrNull { it.width.toLong() * it.height.toLong() }
                    ?: return null
                TelegramFile(
                    chatId = message.chatId,
                    messageId = message.id,
                    fileId = size.photo.id,
                    fileName = "Photo",
                    mimeType = "image/jpeg",
                    sizeBytes = size.photo.size.takeIf { it > 0 }
                        ?: size.photo.expectedSize.coerceAtLeast(0),
                    date = message.date,
                    caption = content.caption.text,
                )
            }

            else -> null
        } ?: return null

        return when (ContentProtection.verdict(message.canBeSaved, chatProtected, selfDestructs = false)) {
            ContentProtection.Verdict.Full -> mapped
            else -> mapped.copy(canBeSaved = false)
        }
    }
}
