package com.shivam.sketchseed.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubjectRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "subjects-${System.nanoTime()}.preferences_pb")
    private val subjects = SubjectRepository(PreferenceDataStoreFactory.create { file })

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun addsOnceAndRemoves() = runTest {
        subjects.add(listOf("my bike"))
        subjects.add(listOf("my cat", " My bike "))
        assertEquals(listOf("my cat", "My bike"), subjects.mine.first())

        subjects.remove("my cat")
        assertEquals(listOf("My bike"), subjects.mine.first())
    }
}
