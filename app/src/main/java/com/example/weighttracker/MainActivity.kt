package com.example.weighttracker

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
import androidx.compose.foundation.layout.*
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
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WeightTrackerTheme {
                val db = remember { DbHelper(applicationContext) }
                var screen by remember { mutableStateOf("home") }
                var refresh by remember { mutableIntStateOf(0) }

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
            title = { Text("Бэкап данных") },
            text = { Text("Сохраните копию всех записей в файл или восстановите данные из ранее сохранённого файла.") },
            confirmButton = {
                TextButton(onClick = {
                    settingsDialog = false
                    exportLauncher.launch("weight_backup.json")
                }) { Text("Экспорт") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        settingsDialog = false
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }) { Text("Импорт") }
                    TextButton(onClick = { settingsDialog = false }) { Text("Закрыть") }
                }
            }
        )
    }
}