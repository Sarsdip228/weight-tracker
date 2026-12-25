package com.example.weighttracker

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val monthNames = arrayOf(
    "Январь","Февраль","Март","Апрель","Май","Июнь",
    "Июль","Август","Сентябрь","Октябрь","Ноябрь","Декабрь"
)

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

    LaunchedEffect(selectedDate) {
        workoutDone = db.getWorkout(selectedDate) != null
    }

    // Группировка тренировок по месяцам: "yyyy-MM" -> количество
    val workoutsByMonth = remember(allWorkouts) {
        allWorkouts
            .groupBy { it.dateKey.substring(0, 7) }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.first }
    }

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
            // Переключатель месяца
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

            // Дни недели
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach {
                    Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))

            // Сетка календаря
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

            // Галочка «Тренировка была»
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
                        "Тренировка была ($selectedDate)",
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Список месяцев с количеством тренировок
            Text(
                "Тренировок по месяцам:",
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))

            if (workoutsByMonth.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text = "Пока нет отметок",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                workoutsByMonth.forEach { (ym, count) ->
                    val y = ym.substring(0, 4).toInt()
                    val m = ym.substring(5, 7).toInt() - 1
                    val label = "${monthNames[m]} $y"
                    val isCurrent = (y == year && m == month)

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                year = y
                                month = m
                            },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent)
                                MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "$count",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}