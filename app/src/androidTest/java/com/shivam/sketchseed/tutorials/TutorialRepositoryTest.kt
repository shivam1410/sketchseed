package com.shivam.sketchseed.tutorials

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TutorialRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "tutorials-${System.nanoTime()}.preferences_pb")
    private var online = false
    private val repository = TutorialRepository(
        dataStore = PreferenceDataStoreFactory.create { file },
        fetchDetails = { TutorialDetails("Title of ${it.id}", "Someone", null).takeIf { online } },
    )

    private val video = Tutorial(TutorialKind.VIDEO, "dQw4w9WgXcQ")
    private val playlist = Tutorial(TutorialKind.PLAYLIST, "PLBCF2DAC6FFB574DE")

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun newestComesFirstAndNothingIsSavedTwice() = runTest {
        assertTrue(repository.add(video))
        assertTrue(repository.add(playlist))
        assertFalse(repository.add(video))

        assertEquals(listOf(playlist, video), repository.tutorials.first())
    }

    @Test
    fun aLinkSharedOfflineIsKeptAndNamedLater() = runTest {
        repository.add(video)
        repository.fillMissingDetails()
        assertNull(repository.tutorials.first().single().title)

        online = true
        repository.fillMissingDetails()
        assertEquals("Title of dQw4w9WgXcQ", repository.tutorials.first().single().title)
    }

    @Test
    fun removingOneLeavesTheOther() = runTest {
        repository.add(video)
        repository.add(playlist)
        repository.remove(video.id)

        assertEquals(listOf(playlist), repository.tutorials.first())
    }
}
