package com.shivam.sketchseed.planner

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
class AiKeyStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "key-${System.nanoTime()}.preferences_pb")
    private val keys = AiKeyStore(PreferenceDataStoreFactory.create { file })

    // Shaped like a key and good for nothing.
    private val fake = "sk-proj-" + "not-a-real-key-".repeat(3)

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun aKeyComesBackButIsNeverOnDiskInTheClear() = runTest {
        assertTrue(keys.save("  $fake\n"))

        assertEquals(fake, keys.read())
        assertTrue(keys.hasKey.first())
        assertFalse(file.readBytes().toString(Charsets.ISO_8859_1).contains("not-a-real-key"))
    }

    @Test
    fun somethingElseIsTurnedAway() = runTest {
        assertFalse(keys.save("my password"))
        assertFalse(keys.save("sk-ant-" + "not-a-real-key-".repeat(3)))
        assertFalse(keys.save("$fake\r\nx-other: header"))
        assertFalse(keys.hasKey.first())
    }

    @Test
    fun removingForgetsIt() = runTest {
        keys.save(fake)
        keys.remove()

        assertNull(keys.read())
    }
}
