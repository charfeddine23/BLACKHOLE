package com.example

import com.example.data.local.DownloadedVideoEntity
import com.example.ui.components.DownloadTimelineItem
import com.example.ui.components.buildDownloadTimelineSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DownloadsTimelineTest {

    private fun sampleVideo(id: Long, title: String, createdAt: Long): DownloadedVideoEntity {
        return DownloadedVideoEntity(
            id = id,
            title = title,
            sourceUrl = "https://example.com/$id",
            streamUrl = "https://cdn.example.com/$id.mp4",
            platform = "Instagram",
            qualityLabel = "1080p",
            resolution = "1080x1920",
            mimeType = "video/mp4",
            fileSizeBytes = 1024L * 1024L,
            durationMs = 15_000L,
            contentUri = "content://media/$id",
            filePath = "/tmp/$id.mp4",
            thumbnailPath = null,
            createdAt = createdAt,
        )
    }

    @Test
    fun `buildDownloadTimelineSections groups today yesterday and older chronologically`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val todayMorning = nowMs - 2 * 60 * 60 * 1000L
        val yesterdayMs = nowMs - 24 * 60 * 60 * 1000L
        val olderMs = nowMs - 5 * 24 * 60 * 60 * 1000L

        val sections = buildDownloadTimelineSections(
            videos = listOf(
                sampleVideo(1L, "Old Video", olderMs),
                sampleVideo(2L, "Today Earlier", todayMorning),
                sampleVideo(3L, "Yesterday Video", yesterdayMs),
                sampleVideo(4L, "Today Latest", nowMs),
            ),
            nowMs = nowMs,
        )

        val headers = sections.filterIsInstance<DownloadTimelineItem.Header>()
        assertEquals(3, headers.size)
        assertEquals("Today", headers[0].title)
        assertEquals("Yesterday", headers[1].title)
        assertEquals(2, headers[0].videos.size)
        assertEquals(4L, headers[0].videos[0].id)
        assertEquals(2L, headers[0].videos[1].id)
        assertTrue(headers[2].title.isNotBlank() && headers[2].title != "Today" && headers[2].title != "Yesterday")
    }

    @Test
    fun `buildDownloadTimelineSections returns empty list for empty input`() {
        assertTrue(buildDownloadTimelineSections(emptyList()).isEmpty())
    }

    @Test
    fun `buildDownloadGalleryGridRows emits date headers and 3-column chunks per day`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 20, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val aug10Ms = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 10, 11, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val videos = listOf(
            sampleVideo(1L, "Today 1", nowMs),
            sampleVideo(2L, "Today 2", nowMs - 1_000L),
            sampleVideo(3L, "Today 3", nowMs - 2_000L),
            sampleVideo(4L, "Today 4", nowMs - 3_000L),
            sampleVideo(5L, "Aug10 1", aug10Ms),
        )

        val rows = com.example.ui.components.buildDownloadGalleryGridRows(
            videos = videos,
            columns = 3,
            nowMs = nowMs,
        )

        val headers = rows.filterIsInstance<com.example.ui.components.DownloadGalleryListRow.DateHeader>()
        val gridRows = rows.filterIsInstance<com.example.ui.components.DownloadGalleryListRow.GridRow>()
        assertEquals(2, headers.size)
        assertEquals("Today", headers[0].dateLabel)
        assertEquals("Aug 10", headers[1].dateLabel)
        assertEquals(3, gridRows.size)
        assertEquals(3, gridRows[0].videos.size)
        assertEquals(1, gridRows[1].videos.size)
        assertEquals(1, gridRows[2].videos.size)
    }

    @Test
    fun `buildVaultGalleryGridRows groups vault media into 3-column date chunks`() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 20, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val yesterdayMs = nowMs - 24 * 60 * 60 * 1000L
        val entries = (1..5).map { idx ->
            com.example.vault.data.VaultFileEntry(
                id = idx.toString(),
                fileName = "item_$idx.jpg",
                displayTitle = "item_$idx.jpg",
                sizeBytes = 1024L,
                lastModifiedMs = if (idx <= 4) nowMs - idx * 1000L else yesterdayMs,
                uriString = "file:///item_$idx.jpg",
                isSafExternal = false,
                category = com.example.vault.data.VaultCategory.PHOTOS,
            )
        }

        val rows = com.example.ui.screens.buildVaultGalleryGridRows(
            entries = entries,
            columns = 3,
            nowMs = nowMs,
        )
        val headers = rows.filterIsInstance<com.example.ui.screens.VaultGalleryListRow.DateHeader>()
        val gridRows = rows.filterIsInstance<com.example.ui.screens.VaultGalleryListRow.GridRow>()
        assertEquals(2, headers.size)
        assertEquals("Today", headers[0].dateLabel)
        assertEquals("Yesterday", headers[1].dateLabel)
        assertEquals(3, gridRows.size)
        assertEquals(3, gridRows[0].entries.size)
        assertEquals(1, gridRows[1].entries.size)
        assertEquals(1, gridRows[2].entries.size)
    }
}
