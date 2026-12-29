package com.example.weighttracker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DbHelperTest {

    private lateinit var context: Context
    private lateinit var db: DbHelper

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase("tracker.db")
        context.getSharedPreferences("tracker_prefs", Context.MODE_PRIVATE).edit().clear().apply()
        db = DbHelper(context)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase("tracker.db")
        context.getSharedPreferences("tracker_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    @Test
    fun dateKey_formatsCorrectly() {
        assertEquals("2026-01-05", dateKey(2026, 0, 5))
        assertEquals("2026-12-31", dateKey(2026, 11, 31))
    }

    @Test
    fun saveAndGetWeight_works() {
        db.saveWeight("2026-01-01", null, 80.5)
        val rec = db.getWeight("2026-01-01")
        assertEquals(80.5, rec?.actualKg ?: 0.0, 0.001)
    }

    @Test
    fun deleteWeight_removesRecord() {
        db.saveWeight("2026-01-01", null, 80.5)
        db.deleteWeight("2026-01-01")
        assertNull(db.getWeight("2026-01-01"))
    }

    @Test
    fun saveAndGetExercise_works() {
        db.saveExercise(
            ExerciseRecord(
                dateKey = "2026-01-01",
                name = "Жим лёжа",
                sets = 3,
                reps = 8,
                weight = 80.0,
                done = true
            )
        )
        val list = db.getExercises("2026-01-01")
        assertEquals(1, list.size)
        assertEquals("Жим лёжа", list[0].name)
        assertEquals(3, list[0].sets)
        assertEquals(8, list[0].reps)
        assertEquals(80.0, list[0].weight ?: 0.0, 0.001)
        assertTrue(list[0].done)
    }

    @Test
    fun deleteExercise_removesIt() {
        val id = db.saveExercise(
            ExerciseRecord(
                dateKey = "2026-01-01",
                name = "Присед",
                sets = 5,
                reps = 5,
                weight = 100.0,
                done = false
            )
        )
        db.deleteExercise(id)
        assertTrue(db.getExercises("2026-01-01").isEmpty())
    }

    @Test
    fun deleteWorkout_deletesExercisesOfDay() {
        db.saveWorkout(WorkoutRecord("2026-01-01", "Тренировка", 0, ""))
        db.saveExercise(
            ExerciseRecord(
                dateKey = "2026-01-01",
                name = "Жим",
                sets = 3,
                reps = 8,
                weight = 80.0,
                done = true
            )
        )
        db.deleteWorkout("2026-01-01")
        assertTrue(db.getExercises("2026-01-01").isEmpty())
        assertNull(db.getWorkout("2026-01-01"))
    }

    @Test
    fun exportImportJson_withExercises_roundTrip() {
        db.saveWeight("2026-01-01", 75.0, 80.5)
        db.saveWorkout(WorkoutRecord("2026-01-01", "Тренировка", 0, ""))
        db.saveExercise(
            ExerciseRecord(
                dateKey = "2026-01-01",
                name = "Жим лёжа",
                sets = 3,
                reps = 8,
                weight = 80.0,
                done = true
            )
        )
        db.saveMainGoal(72.0)

        val json = db.exportToJson()
        db.clearAllWeights()
        db.clearAllWorkouts()
        db.clearAllExercises()
        db.saveMainGoal(null)

        val ok = db.importFromJson(json)
        assertTrue(ok)
        assertEquals(1, db.getExercises("2026-01-01").size)
        assertEquals("Жим лёжа", db.getExercises("2026-01-01")[0].name)
        assertEquals(80.0, db.getExercises("2026-01-01")[0].weight ?: 0.0, 0.001)
    }

    @Test
    fun reminderDays_saveAndRead() {
        db.setReminderDays(setOf(1, 3, 7))
        assertEquals(setOf(1, 3, 7), db.getReminderDays())
    }

    @Test
    fun themeMode_defaultsToSystem() {
        assertEquals("system", db.getThemeMode())
        db.saveThemeMode("dark")
        assertEquals("dark", db.getThemeMode())
    }
}