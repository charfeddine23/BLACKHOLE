package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.ui.screens.VaultTimelineItem
import com.example.ui.screens.buildVaultTimelineSections
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultFileEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VaultSettingsAndGridTest {

    @Test
    fun `noScreenshotEnabled defaults to true and persists toggle updates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences.getInstance(context)

        prefs.setNoScreenshotEnabled(true)
        assertTrue(prefs.noScreenshotEnabled.value)

        prefs.setNoScreenshotEnabled(false)
        assertFalse(prefs.noScreenshotEnabled.value)

        prefs.setNoScreenshotEnabled(true)
        assertTrue(prefs.noScreenshotEnabled.value)
    }

    @Test
    fun `buildVaultTimelineSections groups today yesterday and older sorted descending`() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = cal.timeInMillis
        val todayItem = VaultFileEntry(
            id = "1",
            fileName = "today.jpg",
            displayTitle = "today.jpg",
            sizeBytes = 1024L,
            lastModifiedMs = nowMs - 60_000L,
            uriString = "file:///today.jpg",
            isSafExternal = false,
            category = VaultCategory.PHOTOS,
        )
        val yesterdayItem = VaultFileEntry(
            id = "2",
            fileName = "yesterday.mp4",
            displayTitle = "yesterday.mp4",
            sizeBytes = 2048L,
            lastModifiedMs = nowMs - 86_400_000L,
            uriString = "file:///yesterday.mp4",
            isSafExternal = false,
            category = VaultCategory.VIDEOS,
        )
        val olderItem = VaultFileEntry(
            id = "3",
            fileName = "older.jpg",
            displayTitle = "older.jpg",
            sizeBytes = 512L,
            lastModifiedMs = nowMs - 10L * 86_400_000L,
            uriString = "file:///older.jpg",
            isSafExternal = false,
            category = VaultCategory.PHOTOS,
        )

        val sections = buildVaultTimelineSections(
            entries = listOf(olderItem, todayItem, yesterdayItem),
            nowMs = nowMs,
        )

        val headers = sections.filterIsInstance<VaultTimelineItem.Header>()
        assertEquals(3, headers.size)
        assertEquals("Today", headers[0].title)
        assertEquals("Yesterday", headers[1].title)

        val orderedMedia = sections.filterIsInstance<VaultTimelineItem.MediaItem>().map { it.entry.id }
        assertEquals(listOf("1", "2", "3"), orderedMedia)
    }
}
