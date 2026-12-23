package com.shivam.sketchseed.data

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.ExtraSketch
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Prompt
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class JourneyRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "journey-${System.nanoTime()}.preferences_pb")
    private val store = PreferenceDataStoreFactory.create { file }
    private val journey = JourneyRepository(store)
    private val today = LocalDate.of(2026, 12, 23)
    private val week = listOf(PlanStep("Slowly", sketches = 6), PlanStep("Again", redraw = true))

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun sketchesFromBeforeRoundsStayAndNewOnesFollowOn() = runTest {
        // Exactly what 1.3.1 left on disk: days of the hundred, with gaps.
        store.edit {
            it[stringPreferencesKey("journey_records")] =
                """[{"day":1,"promptText":"Apple","difficulty":"EASY","completedOnEpochDay":20668},
                    {"day":25,"promptText":"Backpack","difficulty":"MEDIUM","completedOnEpochDay":20692}]"""
        }

        // Prompt 1 again: its number in the pack must not collide with day 1.
        journey.complete(Prompt(1, "Apple", Difficulty.EASY), today.atTime(12, 0), roundId = 1)

        assertEquals(listOf(1, 25, 26), journey.records.first().map { it.day })
    }

    @Test
    fun aDayIsFinishedOnlyOnce() = runTest {
        journey.complete(Prompt(1, "Apple", Difficulty.EASY), today.atTime(12, 0))
        journey.complete(Prompt(2, "Leaf", Difficulty.EASY), today.atTime(12, 1))

        assertEquals("Apple", journey.records.first().single().promptText)
    }

    @Test
    fun aSessionKeepsItsTitleAndTimesAndCanBeRenamed() = runTest {
        journey.startRound(week, today, title = " Hands ", reminders = listOf(1200, 540, 540))
        assertEquals("Hands", journey.rounds.first().single().title)
        assertEquals(listOf(540, 1200), journey.rounds.first().single().reminders)

        journey.renameRound(1, "Feet")

        assertEquals("Feet", journey.rounds.first().single().title)
        assertEquals(listOf(540, 1200), journey.rounds.first().single().reminders)
    }

    @Test
    fun aDoubleTapBeginsOneRound() = runTest {
        journey.startRound(week, today)
        journey.startRound(week, today)

        assertEquals(1, journey.rounds.first().size)
    }

    @Test
    fun shufflingAndStoppingOnlyTouchTheLatestRound() = runTest {
        journey.startRound(listOf(PlanStep("Once")), today)
        journey.complete(Prompt(1, "Apple", Difficulty.EASY), today.atTime(12, 0), roundId = 1)
        journey.startRound(week, today.plusDays(7))
        journey.shuffle(today.plusDays(7))
        journey.stopRound()

        val (first, second) = journey.rounds.first()
        assertEquals(false, first.stopped)
        assertEquals(0, first.shuffles)
        assertEquals(true, second.stopped)
        assertEquals(1, second.shufflesOn(today.plusDays(7)))
    }

    @Test
    fun theLastSketchOfThePlanFinishesTheSession() = runTest {
        journey.startRound(listOf(PlanStep("Slowly", sketches = 2)), today)
        journey.complete(Prompt(1, "Apple", Difficulty.EASY), today.atTime(12, 0), roundId = 1)
        assertEquals(null, journey.rounds.first().single().finishedOnEpochDay)

        val later = today.plusDays(40)
        journey.complete(Prompt(2, "Leaf", Difficulty.EASY), later.atTime(12, 0), roundId = 1)

        assertEquals(later.toEpochDay(), journey.rounds.first().single().finishedOnEpochDay)
    }

    @Test
    fun randomSketchesNeverUseUpTheDayOrAStep() = runTest {
        journey.startRound(listOf(PlanStep("Once")), today)
        val apple = Prompt(1, "Apple", Difficulty.EASY)

        assertEquals(1, journey.complete(apple, today.atTime(9, 0), random = true))
        assertEquals(2, journey.complete(apple, today.atTime(10, 0), random = true))
        assertEquals(null, journey.rounds.first().single().finishedOnEpochDay)
        assertEquals(3, journey.complete(apple, today.atTime(11, 0), roundId = 1))
        assertEquals(null, journey.complete(apple, today.atTime(12, 0), roundId = 1))
    }

    @Test
    fun thePlanCanChangeWhileItRunsButNotItsLength() = runTest {
        journey.startRound(week, today)
        val other = listOf(PlanStep("Boldly", sketches = 7))

        journey.changePlan(1, other, subjects = listOf("my cat"), avoided = listOf("Leaf", "Leaf"))
        journey.changePlan(1, other + other, subjects = emptyList(), avoided = emptyList())

        val round = journey.rounds.first().single()
        assertEquals(other, round.plan)
        assertEquals(listOf("my cat"), round.subjects)
        assertEquals(listOf("Leaf"), round.avoided)
    }

    @Test
    fun takingAwayAnExtrasPhotoKeepsItOnlyIfItHasATitle() = runTest {
        journey.complete(Prompt(1, "Apple", Difficulty.EASY), today.atTime(12, 0))
        listOf("named" to "Cup", "blank" to "").forEach { (id, title) ->
            journey.addExtra(1, ExtraSketch(id, title, "$id.jpg", today.toEpochDay(), 5L))
        }
        suspend fun extras() = journey.records.first().single().extras

        journey.setExtraPhoto(1, "named", "new.jpg", takenAt = 9L)
        assertEquals(listOf("new.jpg" to 9L, "blank.jpg" to 5L), extras().map { it.photoFileName to it.photoTakenAtEpochSecond })

        journey.setExtraPhoto(1, "named", null)
        journey.setExtraPhoto(1, "blank", null)
        assertEquals(listOf(ExtraSketch("named", "Cup", null, today.toEpochDay())), extras())
    }
}
