package com.example.weighttracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val monthNames = arrayOf(
    "Январь","Февраль","Март","Апрель","Май","Июнь",
    "Июль","Август","Сентябрь","Октябрь","Ноябрь","Декабрь"
)

private val weekdaysShort = arrayOf("Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб")

private fun prettyDate(dateKey: String): String {
    val parts = dateKey.split("-")
    return if (parts.size == 3) "${parts[2]}.${parts[1]}.${parts[0]}" else dateKey
}

private fun prettyDateWithWeekday(dateKey: String): String {
    return try {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val y = parts[0].toInt()
        val m = parts[1].toInt() - 1
        val d = parts[2].toInt()
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m)
            set(Calendar.DAY_OF_MONTH, d)
        }
        val weekday = weekdaysShort[cal.get(Calendar.DAY_OF_WEEK) - 1]
        "${parts[2]}.${parts[1]}.${parts[0]} ($weekday)"
    } catch (e: Exception) {
        dateKey
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutsScreen(db: DbHelper, onBack: () -> Unit) {
    val cal = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(cal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(cal.get(Calendar.MONTH)) }

    val today = remember {
        val c = Calendar.getInstance()
        dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }
    var selectedDate by remember { mutableStateOf(today) }
    var workoutDone by remember { mutableStateOf(false) }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    val allWorkouts = remember(refreshTrigger) { db.getAllWorkouts() }
    val workoutsByDate = remember(allWorkouts) { allWorkouts.associateBy { it.dateKey } }
    val exercisesForDay = remember(selectedDate, refreshTrigger) { db.getExercises(selectedDate) }

    LaunchedEffect(selectedDate, refreshTrigger) {
        workoutDone = db.getWorkout(selectedDate) != null
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseRecord?>(null) }
    var showCopyDialog by remember { mutableStateOf(false) }

    val workoutsByMonth = remember(allWorkouts) {
        allWorkouts
            .groupBy { it.dateKey.substring(0, 7) }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.first }
    }

    val totalExercises = exercisesForDay.size
    val doneExercises = exercisesForDay.count { it.done }
    val totalTonnage = exercisesForDay
        .filter { it.done }
        .sumOf { (it.weight ?: 0.0) * it.reps * it.sets }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Тренировки") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Назад") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    if (month == 0) { month = 11; year-- } else month--
                }) { Text("‹") }

                Text("${monthNames[month]} $year", fontWeight = FontWeight.Bold)

                TextButton(onClick = {
                    if (month == 11) { month = 0; year++ } else month++
                }) { Text("›") }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach {
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))

            val calMonth = Calendar.getInstance().apply { set(year, month, 1) }
            val firstDayOfWeek = (calMonth.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val daysInMonth = calMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
            val cells = mutableListOf<Int?>()
            repeat(firstDayOfWeek) { cells.add(null) }
            for (d in 1..daysInMonth) cells.add(d)
            while (cells.size % 7 != 0) cells.add(null)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        week.forEach { day ->
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clickable(enabled = day != null) {
                                        if (day != null) selectedDate = dateKey(year, month, day)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (day != null) {
                                    val dk = dateKey(year, month, day)
                                    val isSelected = dk == selectedDate
                                    val hasWorkout = workoutsByDate.containsKey(dk)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                day.toString(),
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 14.sp
                                            )
                                            if (hasWorkout) {
                                                Text(
                                                    "✓",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                            } else {
                                                Spacer(Modifier.height(13.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !workoutDone
                            workoutDone = next
                            if (next) {
                                db.saveWorkout(WorkoutRecord(selectedDate, "Тренировка", 0, ""))
                            } else {
                                db.deleteWorkout(selectedDate)
                            }
                            refreshTrigger++
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = workoutDone,
                        onCheckedChange = { checked ->
                            workoutDone = checked
                            if (checked) {
                                db.saveWorkout(WorkoutRecord(selectedDate, "Тренировка", 0, ""))
                            } else {
                                db.deleteWorkout(selectedDate)
                            }
                            refreshTrigger++
                        }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Тренировка была (${prettyDateWithWeekday(selectedDate)})",
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (exercisesForDay.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Упражнение", Modifier.weight(2f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Подходы", Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Кол-во", Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("Вес", Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text("✓", Modifier.width(40.dp), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.width(32.dp))
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
                exercisesForDay.forEach { ex ->
                    ExerciseRow(
                        exercise = ex,
                        onClick = {
                            editingExercise = ex
                            showAddDialog = true
                        },
                        onDoneChange = { checked ->
                            db.saveExercise(ex.copy(done = checked))
                            refreshTrigger++
                        },
                        onDelete = {
                            db.deleteExercise(ex.id)
                            refreshTrigger++
                        }
                    )
                    HorizontalDivider()
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    "Упражнений: $doneExercises / $totalExercises · Тоннаж: %.0f кг".format(totalTonnage),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Упражнений пока нет",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        editingExercise = null
                        showAddDialog = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("+ Упражнение")
                }

                OutlinedButton(
                    onClick = { showCopyDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Копировать...")
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (showAddDialog) {
        ExerciseDialog(
            exercise = editingExercise,
            onDismiss = { showAddDialog = false },
            onSave = { name, sets, reps, weight, done ->
                db.saveExercise(
                    ExerciseRecord(
                        id = editingExercise?.id ?: 0,
                        dateKey = selectedDate,
                        name = name,
                        sets = sets,
                        reps = reps,
                        weight = weight,
                        done = done
                    )
                )
                showAddDialog = false
                refreshTrigger++
            }
        )
    }

    if (showCopyDialog) {
        CopyExercisesDialog(
            db = db,
            targetDate = selectedDate,
            onDismiss = { showCopyDialog = false },
            onCopied = {
                showCopyDialog = false
                refreshTrigger++
            }
        )
    }
}

@Composable
private fun ExerciseRow(
    exercise: ExerciseRecord,
    onClick: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(exercise.name, Modifier.weight(2f), fontSize = 14.sp)
        Text(exercise.sets.toString(), Modifier.weight(1f), fontSize = 14.sp)
        Text(exercise.reps.toString(), Modifier.weight(1f), fontSize = 14.sp)
        Text(
            exercise.weight?.let { "%.0f кг".format(it) } ?: "—",
            Modifier.weight(1f),
            fontSize = 14.sp
        )
        Checkbox(
            checked = exercise.done,
            onCheckedChange = onDoneChange,
            modifier = Modifier.width(40.dp)
        )
        TextButton(
            onClick = onDelete,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.width(32.dp)
        ) {
            Text("×", fontSize = 18.sp, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ExerciseDialog(
    exercise: ExerciseRecord?,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, Double?, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(exercise?.name ?: "") }
    var sets by remember { mutableStateOf((exercise?.sets ?: 3).toString()) }
    var reps by remember { mutableStateOf((exercise?.reps ?: 8).toString()) }
    var weight by remember { mutableStateOf(exercise?.weight?.let { "%.0f".format(it) } ?: "") }
    var done by remember { mutableStateOf(exercise?.done ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exercise == null) "Новое упражнение" else "Редактировать упражнение") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Упражнение") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sets,
                        onValueChange = { sets = it.filter { c -> c.isDigit() } },
                        label = { Text("Подходы") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = reps,
                        onValueChange = { reps = it.filter { c -> c.isDigit() } },
                        label = { Text("Кол-во") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text("Вес, кг (необязательно)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = done, onCheckedChange = { done = it })
                    Spacer(Modifier.width(8.dp))
                    Text("Выполнено")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val s = sets.toIntOrNull() ?: 1
                    val r = reps.toIntOrNull() ?: 1
                    val w = weight.replace(',', '.').toDoubleOrNull()
                    if (name.isNotBlank()) {
                        onSave(name.trim(), s, r, w, done)
                    }
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun CopyExercisesDialog(
    db: DbHelper,
    targetDate: String,
    onDismiss: () -> Unit,
    onCopied: () -> Unit
) {
    val sourceDates = remember { db.getDatesWithExercises() }
    var sourceDate by remember { mutableStateOf(sourceDates.firstOrNull()?.first ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Копировать упражнения") },
        text = {
            Column {
                if (sourceDates.isEmpty()) {
                    Text("Нет дней с упражнениями для копирования.")
                } else {
                    Text("Откуда:", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    DropdownSelector(
                        items = sourceDates.map {
                            "${prettyDateWithWeekday(it.first)} (${it.second})" to it.first
                        },
                        selectedKey = sourceDate,
                        onSelect = { sourceDate = it }
                    )

                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Куда: ${prettyDateWithWeekday(targetDate)}",
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = sourceDates.isNotEmpty() && sourceDate.isNotEmpty(),
                onClick = {
                    val list = db.getExercises(sourceDate)
                    list.forEach { ex ->
                        db.saveExercise(
                            ExerciseRecord(
                                dateKey = targetDate,
                                name = ex.name,
                                sets = ex.sets,
                                reps = ex.reps,
                                weight = ex.weight,
                                done = false
                            )
                        )
                    }
                    if (db.getWorkout(targetDate) == null) {
                        db.saveWorkout(WorkoutRecord(targetDate, "Тренировка", 0, ""))
                    }
                    onCopied()
                }
            ) { Text("Скопировать") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun DropdownSelector(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = items.firstOrNull { it.second == selectedKey }?.first ?: "—"
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(selectedLabel)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            items.forEach { (label, key) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(key)
                        expanded = false
                    }
                )
            }
        }
    }
}