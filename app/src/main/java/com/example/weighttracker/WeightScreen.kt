package com.example.weighttracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightScreen(db: DbHelper, onBack: () -> Unit) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(0) } // 0 = Календарь, 1 = График

    val cal = remember { Calendar.getInstance() }
    var year by remember { mutableIntStateOf(cal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(cal.get(Calendar.MONTH)) }

    val today = remember {
        val c = Calendar.getInstance()
        dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }
    var selectedDate by remember { mutableStateOf(today) }
    var weightInput by remember { mutableStateOf("") }
    var showClearAllDialog by remember { mutableStateOf(false) }

    var refreshTrigger by remember { mutableIntStateOf(0) }
    val allWeights = remember(refreshTrigger) { db.getAllWeights() }
    val recordsByDate = remember(allWeights) { allWeights.associateBy { it.dateKey } }

    LaunchedEffect(selectedDate) {
        val rec = db.getWeight(selectedDate)
        weightInput = rec?.actualKg?.toString() ?: ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Вес") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("← Назад") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp).fillMaxSize()
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { tab = 0 },
                    modifier = Modifier.weight(1f).height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (tab == 0) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (tab == 0) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Календарь") }

                Button(
                    onClick = { tab = 1 },
                    modifier = Modifier.weight(1f).height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (tab == 1) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (tab == 1) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("График") }
            }

            Spacer(Modifier.height(16.dp))

            if (tab == 0) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        if (month == 0) { month = 11; year-- } else month--
                    }) { Text("‹") }

                    val monthNames = arrayOf(
                        "Январь","Февраль","Март","Апрель","Май","Июнь",
                        "Июль","Август","Сентябрь","Октябрь","Ноябрь","Декабрь"
                    )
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
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            week.forEach { day ->
                                Box(
                                    Modifier
                                        .size(42.dp)
                                        .clickable(enabled = day != null) {
                                            if (day != null) {
                                                selectedDate = dateKey(year, month, day)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (day != null) {
                                        val dk = dateKey(year, month, day)
                                        val isSelected = dk == selectedDate
                                        val hasRecord = recordsByDate.containsKey(dk)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                            else Color.Transparent
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    day.toString(),
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface,
                                                    fontSize = 14.sp
                                                )
                                                Spacer(Modifier.height(2.dp))
                                                if (hasRecord) {
                                                    Box(
                                                        Modifier
                                                            .size(4.dp)
                                                            .background(
                                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                else MaterialTheme.colorScheme.primary,
                                                                shape = CircleShape
                                                            )
                                                    )
                                                } else {
                                                    Spacer(Modifier.height(4.dp))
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

                Text("Выбрано: $selectedDate", fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = weightInput,
                    onValueChange = { weightInput = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text("Актуальный вес, кг") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val w = weightInput.replace(',', '.').toDoubleOrNull()
                            if (w != null) {
                                db.saveWeight(selectedDate, null, w)
                                refreshTrigger++
                                WeightWidgetProvider.updateAllWidgets(context)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Сохранить") }

                    OutlinedButton(
                        onClick = {
                            val rec = db.getWeight(selectedDate)
                            if (rec != null) {
                                db.deleteWeight(selectedDate)
                                weightInput = ""
                                refreshTrigger++
                                WeightWidgetProvider.updateAllWidgets(context)

                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Запись за $selectedDate удалена",
                                        actionLabel = "Отменить",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) {
                                        db.saveWeight(selectedDate, rec.goalKg, rec.actualKg)
                                        refreshTrigger++
                                        WeightWidgetProvider.updateAllWidgets(context)
                                    }
                                }
                            }
                        },
                        enabled = recordsByDate.containsKey(selectedDate),
                        modifier = Modifier.weight(1f)
                    ) { Text("Стереть за день") }
                }

                Spacer(Modifier.height(12.dp))

                TextButton(
                    onClick = { showClearAllDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Стереть все данные", color = MaterialTheme.colorScheme.error)
                }

            } else {
                WeightChart(records = allWeights)
            }
        }
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Стереть все данные?") },
            text = { Text("Будут удалены все записи веса, тренировок и главная цель. Это действие нельзя отменить.") },
            confirmButton = {
                TextButton(onClick = {
                    val backup = db.exportToJson()
                    db.clearAllWeights()
                    db.clearAllWorkouts()
                    db.saveMainGoal(null)
                    weightInput = ""
                    refreshTrigger++
                    WeightWidgetProvider.updateAllWidgets(context)
                    showClearAllDialog = false

                    scope.launch {
                        val result = snackbarHostState.showSnackbar(
                            message = "Все данные стёрты",
                            actionLabel = "Отменить",
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) {
                            db.importFromJson(backup)
                            refreshTrigger++
                            WeightWidgetProvider.updateAllWidgets(context)
                        }
                    }
                }) {
                    Text("Стереть", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) { Text("Отмена") }
            }
        )
    }
}

@Composable
fun WeightChart(records: List<WeightRecord>) {
    var period by remember { mutableStateOf(0) }

    val startKey = remember(period) {
        val c = Calendar.getInstance()
        when (period) {
            0 -> c.add(Calendar.MONTH, -1)
            1 -> c.add(Calendar.MONTH, -3)
            2 -> c.add(Calendar.YEAR, -1)
        }
        dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }

    val filtered = remember(records, startKey) {
        records.filter { it.dateKey >= startKey }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Месяц", "Квартал", "Год").forEachIndexed { idx, label ->
                FilterChip(
                    selected = period == idx,
                    onClick = { period = idx },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (filtered.size < 2) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Недостаточно данных за выбранный период.\nДобавьте минимум 2 записи в календаре.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Column
        }

        val minW = filtered.minOf { it.actualKg }
        val maxW = filtered.maxOf { it.actualKg }
        val range = (maxW - minW).coerceAtLeast(1.0)

        val lineColor = MaterialTheme.colorScheme.primary
        val gridColor = MaterialTheme.colorScheme.outlineVariant
        val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

        Text(
            "Вес (${filtered.first().dateKey} — ${filtered.last().dateKey})",
            fontSize = 13.sp,
            color = labelColor
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Средний вес: %.1f кг".format(filtered.map { it.actualKg }.average()),
            fontSize = 13.sp,
            color = labelColor
        )
        Spacer(Modifier.height(8.dp))

        val stepWidth = 64.dp
        val chartHeight = 280.dp
        val padLeft = 48.dp
        val padBottom = 32.dp
        val padTop = 16.dp
        val padRight = 16.dp

        val totalWidth = padLeft + padRight + stepWidth * filtered.size
        val scrollState = rememberScrollState()

        Row(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .horizontalScroll(scrollState)
        ) {
            Canvas(
                modifier = Modifier
                    .width(totalWidth)
                    .height(chartHeight)
            ) {
                val chartW = stepWidth.toPx() * (filtered.size - 1)
                val chartH = size.height - padTop.toPx() - padBottom.toPx()

                for (i in 0..4) {
                    val y = padTop.toPx() + chartH * i / 4f
                    drawLine(
                        color = gridColor,
                        start = Offset(padLeft.toPx(), y),
                        end = Offset(padLeft.toPx() + chartW, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val value = maxW - range * i / 4.0
                    drawContext.canvas.nativeCanvas.drawText(
                        String.format(Locale.US, "%.1f", value),
                        padLeft.toPx() - 8.dp.toPx(),
                        y + 4.dp.toPx(),
                        android.graphics.Paint().apply {
                            color = labelColor.toArgb()
                            textSize = 11.sp.toPx()
                            textAlign = android.graphics.Paint.Align.RIGHT
                        }
                    )
                }

                val points = filtered.mapIndexed { index, rec ->
                    val x = padLeft.toPx() + stepWidth.toPx() * index
                    val normY = (rec.actualKg - minW) / range
                    val y = padTop.toPx() + chartH * (1 - normY).toFloat()
                    Offset(x, y)
                }

                for (i in 0 until points.size - 1) {
                    drawLine(
                        color = lineColor,
                        start = points[i],
                        end = points[i + 1],
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                points.forEach { p ->
                    drawCircle(color = lineColor, radius = 5.dp.toPx(), center = p)
                }

                val paint = android.graphics.Paint().apply {
                    color = labelColor.toArgb()
                    textSize = 10.sp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                points.forEachIndexed { idx, p ->
                    val label = filtered[idx].dateKey.substring(5)
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        p.x,
                        size.height - 6.dp.toPx(),
                        paint
                    )
                }
            }
        }
    }
}