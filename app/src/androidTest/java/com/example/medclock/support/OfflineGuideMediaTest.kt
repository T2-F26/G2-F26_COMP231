package com.example.medclock.support

import android.content.Intent
import android.media.MediaMetadataRetriever
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withText
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OfflineGuideMediaTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun fourBundledVideosContainReadableMedia() {
        assertEquals(4, OfflineGuideCatalog.videos.size)
        assertEquals(4, OfflineGuideCatalog.videos.map { it.id }.toSet().size)
        OfflineGuideCatalog.videos.forEach { guide ->
            val retriever = MediaMetadataRetriever()
            try {
                requireNotNull(context.resources.openRawResourceFd(guide.resourceId)).use { fd ->
                    assertTrue(fd.length > 0)
                    retriever.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    assertTrue((retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0) > 0)
                    assertEquals("1920", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH))
                    assertEquals("1080", retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT))
                    val frame = retriever.getFrameAtTime(0)
                    assertNotNull(frame)
                    frame?.recycle()
                }
            } finally { retriever.release() }
        }
    }

    @Test fun invalidVideoShowsErrorInsteadOfCrashing() {
        val intent = Intent(context, OfflineGuidePlayerActivity::class.java)
            .putExtra(OfflineGuidePlayerActivity.EXTRA_GUIDE, "not_a_guide")
        ActivityScenario.launch<OfflineGuidePlayerActivity>(intent).use {
            onView(withText("Guide video is unavailable.")).check(matches(isDisplayed()))
            onView(withText("Back")).check(matches(isDisplayed()))
        }
    }
}
