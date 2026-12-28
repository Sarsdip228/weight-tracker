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
    fun saveWeight_overwritesSameDay() {
        db.saveWeight("2026-01-01", null, 80.5)
        db.saveWeight("2026-01-01", null, 81.0)
        assertEquals(81.0, db.getWeight("2026-01-01")?.actualKg ?: 0.0, 0.001)
    }

    @Test
    fun deleteWeight_removesRecord() {
        db.saveWeight("2026-01-01", null, 80.5)
        db.deleteWeight("2026-01-01")
        assertNull(db.getWeight("2026-01-01"))
    }

    @Test
    fun getAllWeights_sortedByDate() {
        db.saveWeight("2026-01-03", null, 82.0)
        db.saveWeight("2026-01-01", null, 80.0)
        db.saveWeight("2026-01-02", null, 81.0)

        val dates = db.getAllWeights().map { it.dateKey }
        assertEquals(listOf("2026-01-01", "2026-01-02", "2026-01-03"), dates)
    }

    @Test
    fun saveAndGetWorkout_works() {
        db.saveWorkout(WorkoutRecord("2026-01-01", "Тренировка", 0, ""))
        val rec = db.getWorkout("2026-01-01")
        assertEquals("Тренировка", rec?.type)
    }

    @Test
    fun deleteWorkout_removesRecord() {
        db.saveWorkout(WorkoutRecord("2026-01-01", "Тренировка", 0, ""))
        db.deleteWorkout("2026-01-01")
        assertNull(db.getWorkout("2026-01-01"))
    }

    @Test
    fun exportImportJson_roundTrip() {
        db.saveWeight("2026-01-01", 75.0, 80.5)
        db.saveWeight("2026-01-02", null, 80.1)
        db.saveWorkout(WorkoutRecord("2026-01-01", "Тренировка", 0, ""))
        db.saveMainGoal(72.0)

        val json = db.exportToJson()

        db.clearAllWeights()
        db.clearAllWorkouts()
        db.saveMainGoal(null)

        val ok = db.importFromJson(json)
        assertTrue(ok)

        assertEquals(2, db.getAllWeights().size)
        assertEquals(1, db.getAllWorkouts().size)
        assertEquals(72.0, db.getMainGoal() ?: 0.0, 0.001)
    }

    @Test
    fun importInvalidJson_returnsFalse() {
        val ok = db.importFromJson("not a json")
        assertFalse(ok)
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