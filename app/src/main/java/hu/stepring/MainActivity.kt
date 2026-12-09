package hu.stepring

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.permission.PermissionController
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZonedDateTime

private val Bg = Color(0xFF0F1115)
private val Panel = Color(0xFF181B21)
private val PanelHigh = Color(0xFF22262D)
private val MainText = Color(0xFFECEEF2)
private val Muted = Color(0xFF8C929E)
private val Track = Color(0xFF3A3F48)
private val Accent = Color(0xFF5EC4A0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StepRingApp() }
    }
}

@Composable
private fun StepRingApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("stepring", 0) }
    var steps by remember { mutableIntStateOf(prefs.getInt("steps", 0)) }
    var goal by remember { mutableIntStateOf(prefs.getInt("goal", 8500)) }
    var goalInput by remember { mutableStateOf(goal.toString()) }
    var status by remember { mutableStateOf("Csatlakoztasd a Health Connectet a lépések beolvasásához.") }

    fun persist(newSteps: Int = steps, newGoal: Int = goal) {
        prefs.edit().putInt("steps", newSteps).putInt("goal", newGoal).apply()
        StepWidgetProvider.updateAll(context, newSteps, newGoal)
    }
    suspend fun refreshSteps() {
        try {
            val client = HealthConnectClient.getOrCreate(context)
            val zone = ZonedDateTime.now().zone
            val start = ZonedDateTime.now().toLocalDate().atStartOfDay(zone).toInstant()
            val result = client.readRecords(ReadRecordsRequest(
                recordType = StepsRecord::class,
                timeRangeFilter = TimeRangeFilter.between(start, Instant.now())
            ))
            val total = result.records.sumOf { it.count }.toInt()
            steps = total
            persist(newSteps = total)
            status = "Lépésszám frissítve."
        } catch (_: Exception) {
            status = "Nem sikerült beolvasni. Ellenőrizd a Health Connectet."
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            scope.launch { refreshSteps() }
        } else status = "A lépések olvasásához engedély szükséges."
    }

    LaunchedEffect(Unit) { persist() }
    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, surfaceVariant = PanelHigh,
        primary = Accent, onBackground = MainText, onSurface = MainText
    )) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("StepRing", color = MainText, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(26.dp))
                Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
                    ProgressRings(steps, goal, Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("%,d".format(steps), color = MainText, fontSize = 38.sp, fontWeight = FontWeight.Bold)
                        Text("${(steps * 100f / goal.coerceAtLeast(1)).toInt()}%", color = Muted, fontSize = 17.sp)
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(status, color = Muted, fontSize = 13.sp)
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        if (HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE) {
                            permissionLauncher.launch(setOf(HealthPermission.getReadPermission(StepsRecord::class)))
                        } else status = "Telepítsd vagy frissítsd a Health Connect alkalmazást."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()
                ) { Text("Health Connect csatlakoztatása", fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(26.dp))
                Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Napi cél", color = MainText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = goalInput,
                                onValueChange = { goalInput = it.filter(Char::isDigit).take(6) },
                                modifier = Modifier.weight(1f), singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text("Lépés") }
                            )
                            Spacer(Modifier.width(10.dp))
                            Button(onClick = {
                                val value = goalInput.toIntOrNull()
                                if (value != null && value in 100..100000) {
                                    goal = value
                                    persist(newGoal = value)
                                } else goalInput = goal.toString()
                            }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) {
                                Text("Mentés")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Alapértelmezett cél: 8500 lépés", color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.weight(1f))
                Text("Az óra vagy a Zepp adatai a Health Connecten keresztül érkezhetnek.",
                    color = Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ProgressRings(steps: Int, goal: Int, modifier: Modifier = Modifier) {
    val progress = steps.toFloat() / goal.coerceAtLeast(1)
    Canvas(modifier.padding(12.dp)) {
        val rings = kotlin.math.ceil(progress.toDouble()).toInt().coerceIn(1, 4)
        val stroke = size.minDimension * 0.035f
        for (i in 0 until rings) {
            val inset = i * stroke * 2.5f
            val diameter = size.minDimension - inset * 2 - stroke
            if (diameter <= 0f) continue
            val origin = androidx.compose.ui.geometry.Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = androidx.compose.ui.geometry.Size(diameter, diameter)
            drawArc(Track, -90f, 360f, false, origin, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            val portion = (progress - i).coerceIn(0f, 1f)
            if (portion > 0f) drawArc(Accent, -90f, 360f * portion, false, origin, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
}
