package com.tmplayer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelegramFilesTest {

    private fun file(
        name: String,
        mime: String = "",
        size: Long = 1,
        date: Int = 1,
        caption: String = "",
        downloaded: Boolean = false,
    ) = TelegramFile(7, date.toLong(), date, name, mime, size, date, isDownloaded = downloaded, caption = caption)

    @Test
    fun `classifies common telegram attachments`() {
        assertEquals(TelegramFileKind.Photo, TelegramFiles.kindOf("holiday.jpg"))
        assertEquals(TelegramFileKind.Photo, TelegramFiles.kindOf("image", "image/jpeg"))
        assertEquals(TelegramFileKind.Video, TelegramFiles.kindOf("lesson.mkv"))
        assertEquals(TelegramFileKind.Audio, TelegramFiles.kindOf("track.flac"))
        assertEquals(TelegramFileKind.Archive, TelegramFiles.kindOf("backup.zip"))
        assertEquals(TelegramFileKind.Document, TelegramFiles.kindOf("notes.pdf", "application/pdf"))
        assertEquals(TelegramFileKind.Other, TelegramFiles.kindOf(""))
    }

    @Test
    fun `archive suffix takes precedence over video like mime`() {
        assertEquals(TelegramFileKind.Archive, TelegramFiles.kindOf("lesson.mkv.zip", "video/x-matroska"))
    }

    @Test
    fun `filter combines category downloaded and caption search`() {
        val files = listOf(
            file("holiday.jpg", caption = "Beach trip", downloaded = true),
            file("lesson.mp4", "video/mp4", caption = "Kotlin course"),
            file("notes.pdf", "application/pdf", caption = "Kotlin notes", downloaded = true),
        )
        assertEquals(listOf("7:1"), TelegramFiles.filter(files, TelegramFileKind.Photo, true).map { it.id })
        assertEquals(listOf("7:2", "7:3"), TelegramFiles.filter(files, query = "KOTLIN").map { it.id })
        assertTrue(TelegramFiles.filter(files, TelegramFileKind.Audio).isEmpty())
    }

    @Test
    fun `sorting is deterministic for each supported order`() {
        val files = listOf(file("z.pdf", size = 30, date = 2), file("a.pdf", size = 10, date = 1))
        assertEquals(listOf("a.pdf", "z.pdf"), TelegramFiles.sort(files, TelegramFileSort.Name).map { it.fileName })
        assertEquals(listOf("z.pdf", "a.pdf"), TelegramFiles.sort(files, TelegramFileSort.Newest).map { it.fileName })
        assertEquals(listOf("a.pdf", "z.pdf"), TelegramFiles.sort(files, TelegramFileSort.Smallest).map { it.fileName })
    }

    @Test
    fun `display name strips paths and supplies a fallback`() {
        assertEquals("report.pdf", file("../folder/report.pdf").displayName)
        assertEquals("Untitled file", file("  ").displayName)
        assertFalse(file("a.txt").id.isBlank())
    }
}
