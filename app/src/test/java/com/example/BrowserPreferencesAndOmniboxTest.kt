package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserSearchEngine
import com.example.data.local.OmniboxSuggestionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrowserPreferencesAndOmniboxTest {

    @Test
    fun bottomAddressBarAndForceDarkPreferencesPersist() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = BrowserPreferencesStore.getInstance(context)

        store.setBottomAddressBar(true)
        store.setForceDarkWeb(true)
        assertTrue(store.bottomAddressBar.value)
        assertTrue(store.forceDarkWeb.value)

        store.setBottomAddressBar(false)
        store.setForceDarkWeb(false)
        assertFalse(store.bottomAddressBar.value)
        assertFalse(store.forceDarkWeb.value)
    }

    @Test
    fun browserDownloadRecordsAddRemoveAndClear() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = BrowserPreferencesStore.getInstance(context)
        store.clearBrowserDownloads()

        val rec = store.recordBrowserDownload(
            fileName = "reel_sample.mp4",
            url = "https://www.instagram.com/reel/XYZ123/",
            mimeType = "video/mp4",
            statusLabel = "Completed",
            sizeBytes = 4_200_000L,
            isVaultProtected = true,
        )
        assertEquals(1, store.browserDownloads.value.size)
        assertEquals("instagram.com", rec.host)
        assertTrue(rec.isVaultProtected)

        store.removeBrowserDownload(rec.id)
        assertTrue(store.browserDownloads.value.isEmpty())
    }

    @Test
    fun omniboxSuggestionsMatchBookmarksHistoryAndSearchAndRespectIncognito() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = BrowserPreferencesStore.getInstance(context)
        store.clearHistory()

        if (!store.isBookmarked("https://developer.android.com/jetpack")) {
            store.toggleBookmark("https://developer.android.com/jetpack", "Jetpack Docs")
        }
        store.recordHistory("https://kotlinlang.org/docs", "Kotlin Documentation")

        val standardSuggestions = store.getOmniboxSuggestions(
            query = "kotlin",
            engine = BrowserSearchEngine.GOOGLE,
            includeHistory = true,
            limit = 6,
        )
        assertTrue(standardSuggestions.any { it.source == OmniboxSuggestionSource.HISTORY && it.url.contains("kotlinlang.org") })
        assertTrue(standardSuggestions.any { it.source == OmniboxSuggestionSource.SEARCH })

        val incognitoSuggestions = store.getOmniboxSuggestions(
            query = "kotlin",
            engine = BrowserSearchEngine.GOOGLE,
            includeHistory = false,
            limit = 6,
        )
        assertFalse(incognitoSuggestions.any { it.source == OmniboxSuggestionSource.HISTORY })
    }
}
