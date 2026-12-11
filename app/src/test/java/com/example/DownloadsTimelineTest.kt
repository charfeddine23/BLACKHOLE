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
}
