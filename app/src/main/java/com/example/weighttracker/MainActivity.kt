package com.example.weighttracker

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.weighttracker.ui.theme.WeightTrackerTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val db = remember { DbHelper(applicationContext) }
            var screen by remember { mutableStateOf("home") }
            var refresh by remember { mutableIntStateOf(0) }
            var themeVersion by remember { mutableIntStateOf(0) }

            val themeMode = remember(themeVersion) { db.getThemeMode() }
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> systemDark
            }

            WeightTrackerTheme(darkTheme = darkTheme) {
                BackHandler(enabled = screen != "home") {
                    refresh++
                    screen = "home"
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(Modifier.padding(innerPadding)) {
                        when (screen) {
                            "home" -> HomeScreen(
                                db = db,
                                refresh = refresh,
                                onThemeChanged = { themeVersion++ },
                                onOpenWeight = { screen = "weight" },
                                onOpenWorkouts = { screen = "workouts" }
                            )
                            "weight" -> WeightScreen(
                                db = db,
                                onBack = {
                                    refresh++
                                    WeightWidgetProvider.updateAllWidgets(applicationContext)
                                    screen = "home"
                                }
                            )
                            "workouts" -> WorkoutsScreen(
                                db = db,
                                onBack = {
                                    refresh++
                                    screen = "home"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MoodFace(
    mood: Int,
    modifier: Modifier = Modifier,
    faceColor: Color = MaterialTheme.colorScheme.primary,
    featuresColor: Color = MaterialTheme.colorScheme.surface
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = minOf(w, h) * 0.48f
        val cx = w / 2f
        val cy = h / 2f

        drawCircle(color = faceColor, radius = r, center = Offset(cx, cy))

        val eyeOffsetX = r * 0.35f
        val eyeOffsetY = -r * 0.20f
        val eyeRadius = r * 0.09f

        drawCircle(color = featuresColor, radius = eyeRadius, center = Offset(cx - eyeOffsetX, cy + eyeOffsetY))
        drawCircle(color = featuresColor, radius = eyeRadius, center = Offset(cx + eyeOffsetX, cy + eyeOffsetY))

        val strokeWidth = r * 0.12f
        val mouthCenterY = cy + r * 0.20f
        val mouthRadius = r * 0.40f

        when (mood) {
            1 -> drawArc(
                color = featuresColor,
                startAngle = 15f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - mouthRadius, mouthCenterY - mouthRadius),
                size = Size(mouthRadius * 2, mouthRadius * 2),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            -1 -> drawArc(
                color = featuresColor,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(cx - mouthRadius, mouthCenterY + r * 0.05f - mouthRadius),
                size = Size(mouthRadius * 2, mouthRadius * 2),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            else -> drawLine(
                color = featuresColor,
                start = Offset(cx - r * 0.35f, cy + r * 0.28f),
                end = Offset(cx + r * 0.35f, cy + r * 0.28f),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun HomeScreen(
    db: DbHelper,
    refresh: Int,
    onThemeChanged: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenWorkouts: () -> Unit
) {
    val context = LocalContext.current
    var localRefresh by remember { mutableIntStateOf(0) }

    val records = remember(refresh, localRefresh) { db.getAllWeights() }
    val last = records.lastOrNull()
    val prev = if (records.size >= 2) records[records.size - 2] else null
    val diff = if (last != null && prev != null) last.actualKg - prev.actualKg else null

    val mood = when {
        diff == null -> 0
        diff < -0.05 -> 1
        diff > 0.05 -> -1
        else -> 0
    }

    var goalDialog by remember { mutableStateOf(false) }
    var goalInput by remember { mutableStateOf("") }
    var goalVersion by remember { mutableIntStateOf(0) }
    var settingsDialog by remember { mutableStateOf(false) }
    val mainGoal = remember(refresh, goalVersion, localRefresh) { db.getMainGoal() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = db.exportToJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Бэкап сохранён", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Ошибка сохранения: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                if (text != null && db.importFromJson(text)) {
                    localRefresh++
                    goalVersion++
                    WeightWidgetProvider.updateAllWidgets(context)
                    Toast.makeText(context, "Бэкап загружен", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Не удалось прочитать бэкап", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Ошибка чтения: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            if (uri != null) {
                db.setReminderSound(uri.toString())
                if (db.isReminderEnabled()) {
                    ReminderScheduler.enable(context)
                }
            }
        }
    }

    val todayStr = remember {
        SimpleDateFormat("d MMM", Locale.forLanguageTag("ru")).format(Date())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Сегодня, $todayStr", fontWeight = FontWeight.Medium)
            Text(
                "⚙",
                fontSize = 20.sp,
                modifier = Modifier.clickable { settingsDialog = true }
            )
        }

        Spacer(Modifier.weight(0.5f))

        Surface(
            shape = CircleShape,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(210.dp)
        ) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MoodFace(
                    mood = mood,
                    modifier = Modifier.size(64.dp),
                    faceColor = MaterialTheme.colorScheme.primary,
                    featuresColor = MaterialTheme.colorScheme.surface
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = last?.let { "%.1f кг".format(it.actualKg) } ?: "— кг",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                if (diff != null) {
                    val arrow = when (mood) {
                        1 -> "↓"
                        -1 -> "↑"
                        else -> "→"
                    }
                    Text(
                        "$arrow %.1f".format(abs(diff)),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        val lastRecord = last
        if (mainGoal != null && lastRecord != null) {
            val startWeight = records.first().actualKg
            val total = abs(startWeight - mainGoal)
            val done = abs(startWeight - lastRecord.actualKg)
            val progress = if (total > 0.01) (done / total).coerceIn(0.0, 1.0).toFloat() else 1f

            Text(
                "Главная цель: %.1f кг".format(mainGoal),
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable {
                    goalInput = mainGoal.toString()
                    goalDialog = true
                }
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(10.dp),
                strokeCap = StrokeCap.Round
            )
            Spacer(Modifier.height(4.dp))
            Text("${(progress * 100).toInt()}%", fontSize = 13.sp)
        } else {
            Text(
                "Нажмите, чтобы указать главную цель",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable {
                    goalInput = ""
                    goalDialog = true
                }
            )
        }

        Spacer(Modifier.weight(0.5f))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = onOpenWeight,
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("⚖", fontSize = 24.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Вес")
                }
            }

            Button(
                onClick = onOpenWorkouts,
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🏋", fontSize = 24.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Тренировки")
                }
            }
        }
    }

    if (goalDialog) {
        AlertDialog(
            onDismissRequest = { goalDialog = false },
            title = { Text("Главная цель") },
            text = {
                OutlinedTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text("Цель, кг") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val g = goalInput.replace(',', '.').toDoubleOrNull()
                    if (g != null) {
                        db.saveMainGoal(g)
                        goalVersion++
                        goalDialog = false
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { goalDialog = false }) { Text("Отмена") }
            }
        )
    }

    if (settingsDialog) {
        AlertDialog(
            onDismissRequest = { settingsDialog = false },
            title = { Text("Настройки") },
            text = {
                Column {
                    Text("Тема", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))

                    val modes = listOf(
                        "system" to "Как в системе",
                        "light" to "Светлая",
                        "dark" to "Тёмная"
                    )
                    val currentMode = db.getThemeMode()
                    modes.forEach { (mode, label) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    db.saveThemeMode(mode)
                                    onThemeChanged()
                                    settingsDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentMode == mode,
                                onClick = {
                                    db.saveThemeMode(mode)
                                    onThemeChanged()
                                    settingsDialog = false
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Бэкап", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row {
                        TextButton(onClick = {
                            settingsDialog = false
                            exportLauncher.launch("weight_backup.json")
                        }) { Text("Экспорт") }
                        TextButton(onClick = {
                            settingsDialog = false
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        }) { Text("Импорт") }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("Напоминания", fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))

                    var reminderEnabled by remember { mutableStateOf(db.isReminderEnabled()) }
                    var selectedDays by remember { mutableStateOf(db.getReminderDays()) }
                    var hourInput by remember { mutableStateOf(db.getReminderHour().toString().padStart(2, '0')) }
                    var minuteInput by remember { mutableStateOf(db.getReminderMinute().toString().padStart(2, '0')) }

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                val next = !reminderEnabled
                                reminderEnabled = next
                                db.setReminderEnabled(next)
                                if (next) ReminderScheduler.enable(context) else ReminderScheduler.disable(context)
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = reminderEnabled,
                            onCheckedChange = { checked ->
                                reminderEnabled = checked
                                db.setReminderEnabled(checked)
                                if (checked) ReminderScheduler.enable(context) else ReminderScheduler.disable(context)
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Включить напоминание")
                    }

                    if (reminderEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Text("Дни недели:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val days = listOf(
                                Calendar.MONDAY to "Пн",
                                Calendar.TUESDAY to "Вт",
                                Calendar.WEDNESDAY to "Ср",
                                Calendar.THURSDAY to "Чт",
                                Calendar.FRIDAY to "Пт",
                                Calendar.SATURDAY to "Сб",
                                Calendar.SUNDAY to "Вс"
                            )
                            days.forEach { (day, label) ->
                                FilterChip(
                                    selected = day in selectedDays,
                                    onClick = {
                                        val newSet = if (day in selectedDays) selectedDays - day else selectedDays + day
                                        if (newSet.isNotEmpty()) {
                                            selectedDays = newSet
                                            db.setReminderDays(newSet)
                                            ReminderScheduler.enable(context)
                                        }
                                    },
                                    label = { Text(label, fontSize = 12.sp) }
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Text("Время:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = hourInput,
                                onValueChange = { v ->
                                    val digits = v.filter { it.isDigit() }.take(2)
                                    hourInput = digits
                                    val h = digits.toIntOrNull()
                                    if (h != null && h in 0..23) {
                                        db.setReminderHour(h)
                                        ReminderScheduler.enable(context)
                                    }
                                },
                                label = { Text("Час") },
                                modifier = Modifier.width(80.dp)
                            )
                            OutlinedTextField(
                                value = minuteInput,
                                onValueChange = { v ->
                                    val digits = v.filter { it.isDigit() }.take(2)
                                    minuteInput = digits
                                    val m = digits.toIntOrNull()
                                    if (m != null && m in 0..59) {
                                        db.setReminderMinute(m)
                                        ReminderScheduler.enable(context)
                                    }
                                },
                                label = { Text("Мин") },
                                modifier = Modifier.width(80.dp)
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Выберите звук")
                                    db.getReminderSound()?.let {
                                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                    }
                                }
                                ringtoneLauncher.launch(intent)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Выбрать звук из телефона")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { settingsDialog = false }) { Text("Закрыть") }
            }
        )
    }
}