package com.example.weighttracker

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class WeightRecord(
    val dateKey: String,
    val goalKg: Double?,
    val actualKg: Double
)

data class WorkoutRecord(
    val dateKey: String,
    val type: String,
    val durationMin: Int,
    val note: String
)

fun dateKey(year: Int, month: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)

class DbHelper(context: Context) :
    SQLiteOpenHelper(context, "tracker.db", null, 1) {

    private val prefs = context.getSharedPreferences("tracker_prefs", Context.MODE_PRIVATE)

    fun getMainGoal(): Double? {
        val v = prefs.getFloat("main_goal", -1f)
        return if (v > 0f) v.toDouble() else null
    }

    fun saveMainGoal(goal: Double?) {
        prefs.edit().apply {
            if (goal == null) remove("main_goal") else putFloat("main_goal", goal.toFloat())
        }.apply()
    }

    fun getThemeMode(): String = prefs.getString("theme_mode", "system") ?: "system"

    fun saveThemeMode(mode: String) {
        prefs.edit().putString("theme_mode", mode).apply()
    }

    fun isReminderEnabled(): Boolean = prefs.getBoolean("reminder_enabled", false)

    fun setReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("reminder_enabled", enabled).apply()
    }

    fun getReminderDays(): Set<Int> {
        val raw = prefs.getString("reminder_days", Calendar.SUNDAY.toString()) ?: Calendar.SUNDAY.toString()
        return raw.split(",").mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun setReminderDays(days: Set<Int>) {
        prefs.edit().putString("reminder_days", days.joinToString(",")).apply()
    }

    fun getReminderHour(): Int = prefs.getInt("reminder_hour", 10)

    fun setReminderHour(hour: Int) {
        prefs.edit().putInt("reminder_hour", hour).apply()
    }

    fun getReminderMinute(): Int = prefs.getInt("reminder_minute", 0)

    fun setReminderMinute(minute: Int) {
        prefs.edit().putInt("reminder_minute", minute).apply()
    }

    fun getReminderSound(): String? = prefs.getString("reminder_sound", null)

    fun setReminderSound(uri: String?) {
        prefs.edit().apply {
            if (uri == null) remove("reminder_sound") else putString("reminder_sound", uri)
        }.apply()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE weight_records (
                date_key TEXT PRIMARY KEY,
                goal_kg REAL,
                actual_kg REAL NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE workout_records (
                date_key TEXT PRIMARY KEY,
                type TEXT NOT NULL,
                duration_min INTEGER NOT NULL,
                note TEXT
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun saveWeight(dateKey: String, goalKg: Double?, actualKg: Double) {
        val values = ContentValues().apply {
            put("date_key", dateKey)
            put("goal_kg", goalKg)
            put("actual_kg", actualKg)
        }
        writableDatabase.insertWithOnConflict(
            "weight_records", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteWeight(dateKey: String) {
        writableDatabase.delete("weight_records", "date_key = ?", arrayOf(dateKey))
    }

    fun clearAllWeights() {
        writableDatabase.delete("weight_records", null, null)
    }

    fun getWeight(dateKey: String): WeightRecord? {
        readableDatabase.query(
            "weight_records", null, "date_key = ?", arrayOf(dateKey),
            null, null, null
        ).use { c ->
            return if (c.moveToFirst()) {
                val goal = if (c.isNull(c.getColumnIndexOrThrow("goal_kg"))) null
                else c.getDouble(c.getColumnIndexOrThrow("goal_kg"))
                WeightRecord(
                    dateKey = dateKey,
                    goalKg = goal,
                    actualKg = c.getDouble(c.getColumnIndexOrThrow("actual_kg"))
                )
            } else null
        }
    }

    fun getAllWeights(): List<WeightRecord> {
        val list = mutableListOf<WeightRecord>()
        readableDatabase.query(
            "weight_records", null, null, null,
            null, null, "date_key ASC"
        ).use { c ->
            while (c.moveToNext()) {
                val goal = if (c.isNull(c.getColumnIndexOrThrow("goal_kg"))) null
                else c.getDouble(c.getColumnIndexOrThrow("goal_kg"))
                list.add(
                    WeightRecord(
                        dateKey = c.getString(c.getColumnIndexOrThrow("date_key")),
                        goalKg = goal,
                        actualKg = c.getDouble(c.getColumnIndexOrThrow("actual_kg"))
                    )
                )
            }
        }
        return list
    }

    fun saveWorkout(record: WorkoutRecord) {
        val values = ContentValues().apply {
            put("date_key", record.dateKey)
            put("type", record.type)
            put("duration_min", record.durationMin)
            put("note", record.note)
        }
        writableDatabase.insertWithOnConflict(
            "workout_records", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteWorkout(dateKey: String) {
        writableDatabase.delete("workout_records", "date_key = ?", arrayOf(dateKey))
    }

    fun clearAllWorkouts() {
        writableDatabase.delete("workout_records", null, null)
    }

    fun getWorkout(dateKey: String): WorkoutRecord? {
        readableDatabase.query(
            "workout_records", null, "date_key = ?", arrayOf(dateKey),
            null, null, null
        ).use { c ->
            return if (c.moveToFirst()) {
                WorkoutRecord(
                    dateKey = dateKey,
                    type = c.getString(c.getColumnIndexOrThrow("type")),
                    durationMin = c.getInt(c.getColumnIndexOrThrow("duration_min")),
                    note = c.getString(c.getColumnIndexOrThrow("note")) ?: ""
                )
            } else null
        }
    }

    fun getAllWorkouts(): List<WorkoutRecord> {
        val list = mutableListOf<WorkoutRecord>()
        readableDatabase.query(
            "workout_records", null, null, null,
            null, null, "date_key ASC"
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    WorkoutRecord(
                        dateKey = c.getString(c.getColumnIndexOrThrow("date_key")),
                        type = c.getString(c.getColumnIndexOrThrow("type")),
                        durationMin = c.getInt(c.getColumnIndexOrThrow("duration_min")),
                        note = c.getString(c.getColumnIndexOrThrow("note")) ?: ""
                    )
                )
            }
        }
        return list
    }

    fun exportToJson(): String {
        val root = JSONObject()
        getMainGoal()?.let { root.put("mainGoal", it) }

        val wArr = JSONArray()
        getAllWeights().forEach { w ->
            val o = JSONObject()
            o.put("date", w.dateKey)
            if (w.goalKg != null) o.put("goal", w.goalKg)
            o.put("actual", w.actualKg)
            wArr.put(o)
        }
        root.put("weights", wArr)

        val woArr = JSONArray()
        getAllWorkouts().forEach { wo ->
            val o = JSONObject()
            o.put("date", wo.dateKey)
            o.put("type", wo.type)
            o.put("duration", wo.durationMin)
            o.put("note", wo.note)
            woArr.put(o)
        }
        root.put("workouts", woArr)

        return root.toString(2)
    }

    fun importFromJson(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            clearAllWeights()
            clearAllWorkouts()
            saveMainGoal(null)

            if (root.has("mainGoal")) {
                saveMainGoal(root.getDouble("mainGoal"))
            }

            val wArr = root.optJSONArray("weights") ?: JSONArray()
            for (i in 0 until wArr.length()) {
                val o = wArr.getJSONObject(i)
                val date = o.getString("date")
                val goal = if (o.has("goal")) o.getDouble("goal") else null
                val actual = o.getDouble("actual")
                saveWeight(date, goal, actual)
            }

            val woArr = root.optJSONArray("workouts") ?: JSONArray()
            for (i in 0 until woArr.length()) {
                val o = woArr.getJSONObject(i)
                saveWorkout(
                    WorkoutRecord(
                        dateKey = o.getString("date"),
                        type = o.optString("type", "Тренировка"),
                        durationMin = o.optInt("duration", 0),
                        note = o.optString("note", "")
                    )
                )
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}