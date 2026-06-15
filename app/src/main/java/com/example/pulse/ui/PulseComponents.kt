package com.example.pulse.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pulse.engine.TimerMode
import com.example.pulse.engine.TimerState
import com.example.pulse.engine.WorkoutPhase
import com.example.pulse.ui.theme.*
import com.example.pulse.data.PresetEntity
import java.util.Locale

@Composable
fun GreetingHeader(greeting: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = "Pulse",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = greeting,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
fun StatusPanel(currentTime: String, weatherText: String) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = currentTime,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = weatherText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
fun ModeSelector(currentMode: TimerMode, onModeSelected: (TimerMode) -> Unit, modifier: Modifier = Modifier) {
    val scrollState = rememberScrollState()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(6.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TimerMode.values().forEach { mode ->
                val isSelected = currentMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f) else Color.Transparent)
                        .clickable { onModeSelected(mode) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val textColor = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary
                    val modeText = if (mode == TimerMode.EMOM) "EMOM" else mode.name.lowercase().replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                    }
                    Text(
                        text = modeText,
                        color = textColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@Composable
fun WorkoutInfo(phase: WorkoutPhase, round: Int, totalRounds: Int, onEditClick: () -> Unit) {
    if (phase == WorkoutPhase.IDLE) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(
                onClick = onEditClick,
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "Edit Configuration",
                    color = PrimaryAccent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        return
    }
    
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (totalRounds > 0) {
            Text(
                text = "ROUND $round / $totalRounds",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        val phaseText = phase.name.lowercase().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
        Text(
            text = phaseText,
            style = MaterialTheme.typography.titleLarge,
            color = if (phase == WorkoutPhase.WORK) PrimaryAccent else MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun WorkoutConfigDialog(
    mode: TimerMode,
    currentConfig: com.example.pulse.engine.WorkoutConfig,
    onDismiss: () -> Unit,
    onSave: (com.example.pulse.engine.WorkoutConfig) -> Unit
) {
    var workSec by remember { mutableStateOf((currentConfig.workDurationMs / 1000).toString()) }
    var restSec by remember { mutableStateOf((currentConfig.restDurationMs / 1000).toString()) }
    var rounds by remember { mutableStateOf(currentConfig.totalRounds.toString()) }
    var timerMin by remember { mutableStateOf((currentConfig.timerDurationMs / 60000).toString()) }
    var timerSec by remember { mutableStateOf(((currentConfig.timerDurationMs % 60000) / 1000).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp),
        title = { 
            val titleText = if (mode == TimerMode.TIMER) "Timer Configuration" else if (mode == TimerMode.EMOM) "EMOM Configuration" else mode.name.lowercase().replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            } + " Configuration"
            Text(
                text = titleText, 
                color = MaterialTheme.colorScheme.onSurface, 
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            ) 
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                if (mode == TimerMode.TIMER) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            ConfigField("Minutes", timerMin) { timerMin = it }
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            ConfigField("Seconds", timerSec) { timerSec = it }
                        }
                    }
                } else if (mode != TimerMode.STOPWATCH && mode != TimerMode.METRONOME) {
                    ConfigField("Work (Seconds)", workSec) { workSec = it }
                    if (mode != TimerMode.EMOM) {
                        ConfigField("Rest (Seconds)", restSec) { restSec = it }
                    }
                    ConfigField("Total Rounds", rounds) { rounds = it }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minVal = timerMin.toLongOrNull() ?: 0L
                    val secVal = timerSec.toLongOrNull() ?: 0L
                    val config = com.example.pulse.engine.WorkoutConfig(
                        workDurationMs = workSec.toLongOrNull()?.times(1000) ?: 0L,
                        restDurationMs = restSec.toLongOrNull()?.times(1000) ?: 0L,
                        totalRounds = rounds.toIntOrNull() ?: 1,
                        timerDurationMs = (minVal * 60000) + (secVal * 1000),
                        bpm = currentConfig.bpm
                    )
                    onSave(config)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryAccent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.height(56.dp).fillMaxWidth(0.4f)
            ) {
                Text("SAVE", color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(56.dp)
            ) {
                Text("CANCEL", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column {
        Text(label.uppercase(), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.sp)
        Spacer(modifier = Modifier.height(8.dp))
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            colors = TextFieldDefaults.textFieldColors(
                containerColor = MaterialTheme.colorScheme.background,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = PrimaryAccent,
                focusedIndicatorColor = PrimaryAccent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            shape = RoundedCornerShape(12.dp),
            textStyle = MaterialTheme.typography.titleLarge
        )
    }
}

@Composable
fun MainDigitalDisplay(formattedTime: String) {
    val fontSize = if (formattedTime.length > 8) 48.sp else 64.sp
    Text(
        text = formattedTime,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace
        ),
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun MetronomeLayout(
    bpm: Int,
    elapsedTime: Long,
    timerState: TimerState,
    onBpmChange: (Int) -> Unit
) {
    val beatIntervalMs = if (bpm > 0) 60000L / bpm else 333L
    val isRunning = timerState == TimerState.RUNNING
    val beatPhase = if (isRunning) {
        (elapsedTime % beatIntervalMs).toFloat() / beatIntervalMs
    } else {
        0f
    }

    val scale = if (isRunning) {
        // Exp decay curve: starts at 1.15f and decays to 1.0f on each beat
        1f + 0.15f * kotlin.math.exp(-5f * beatPhase)
    } else {
        1f
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onBpmChange(bpm - 1) },
                contentAlignment = Alignment.Center
            ) {
                Text("-", color = MaterialTheme.colorScheme.onSurface, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.width(40.dp))
            
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(140.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
            ) {
                if (isRunning) {
                    // Pulsing glow ring
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        PrimaryAccent.copy(alpha = 0.25f * (1f - beatPhase)),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = bpm.toString(),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "SPM",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        letterSpacing = 2.sp
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(40.dp))
            
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onBpmChange(bpm + 1) },
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = MaterialTheme.colorScheme.onSurface, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))

        Slider(
            value = bpm.toFloat(),
            onValueChange = { onBpmChange(it.toInt()) },
            valueRange = 40f..300f,
            colors = SliderDefaults.colors(
                thumbColor = PrimaryAccent,
                activeTrackColor = PrimaryAccent,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            listOf(160, 170, 180, 190, 200).forEach { preset ->
                val isSelected = bpm == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface)
                        .clickable { onBpmChange(preset) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = preset.toString(),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@Composable
fun ControlButtons(
    timerState: TimerState,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEndSession: () -> Unit,
    onLap: () -> Unit,
    onWorkDone: () -> Unit,
    showLap: Boolean,
    showWorkDone: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        when (timerState) {
            TimerState.IDLE -> {
                PrimaryPillButton(
                    text = "Start Workout",
                    onClick = onStart,
                    backgroundColor = PrimaryAccent,
                    contentColor = Color.White,
                    modifier = Modifier.width(240.dp)
                )
            }
            TimerState.RUNNING -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showLap) {
                        SecondaryPillButton(
                            text = "Lap",
                            onClick = onLap,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (showWorkDone) {
                        SecondaryPillButton(
                            text = "Done",
                            onClick = onWorkDone,
                            borderColor = PrimaryAccent.copy(alpha = 0.5f),
                            contentColor = PrimaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PrimaryPillButton(
                        text = "Pause",
                        onClick = onPause,
                        backgroundColor = MaterialTheme.colorScheme.onBackground,
                        contentColor = MaterialTheme.colorScheme.background,
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
            TimerState.PAUSED -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SecondaryPillButton(
                        text = "End",
                        onClick = onEndSession,
                        borderColor = AlertRed.copy(alpha = 0.5f),
                        contentColor = AlertRed,
                        modifier = Modifier.weight(1f)
                    )
                    PrimaryPillButton(
                        text = "Resume",
                        onClick = onResume,
                        backgroundColor = PrimaryAccent,
                        contentColor = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.onBackground,
    contentColor: Color = MaterialTheme.colorScheme.background
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = backgroundColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp
        )
    }
}

@Composable
fun SecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f),
    contentColor: Color = MaterialTheme.colorScheme.onBackground
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor,
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.5.dp, borderColor),
        shape = RoundedCornerShape(28.dp),
        contentPadding = PaddingValues(horizontal = 24.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun SwipeToConfirm(
    text: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PrimaryAccent
) {
    var dragOffsetX by remember { mutableStateOf(0f) }
    val maxDragWidthDp = 180.dp
    val maxDragWidthPx = with(LocalDensity.current) { maxDragWidthDp.toPx() }
    
    val animatedDragOffset by animateFloatAsState(
        targetValue = dragOffsetX,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
    )

    Box(
        modifier = modifier
            .width(240.dp)
            .height(56.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), RoundedCornerShape(28.dp)),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = text.uppercase(),
            color = MaterialTheme.colorScheme.secondary.copy(alpha = (1f - (dragOffsetX / maxDragWidthPx)).coerceIn(0.15f, 1.0f)),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center
        )

        Box(
            modifier = Modifier
                .offset(x = with(LocalDensity.current) { animatedDragOffset.toDp() })
                .padding(4.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(accentColor)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            if (dragOffsetX >= maxDragWidthPx * 0.85f) {
                                onConfirm()
                            }
                            dragOffsetX = 0f
                        },
                        onDragCancel = {
                            dragOffsetX = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetX = (dragOffsetX + dragAmount.x).coerceIn(0f, maxDragWidthPx)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Slide to confirm",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun LockIcon(onClick: () -> Unit, modifier: Modifier = Modifier) {
    var isPressed by remember { mutableStateOf(false) }
    val borderColor = if (isPressed) PrimaryAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
    val tintColor = if (isPressed) PrimaryAccent else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.5.dp, borderColor, CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                        onClick()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Lock Screen",
            tint = tintColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun LockOverlay(
    mode: TimerMode,
    bpm: Int,
    formattedTime: String,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        onUnlock()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        val displayText = if (mode == TimerMode.METRONOME) bpm.toString() else formattedTime
        val fontSize = if (displayText.length > 8) 48.sp else 64.sp
        
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = displayText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = fontSize,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = "DOUBLE TAP TO UNLOCK",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    }
}



@Composable
fun PulseBottomBar(
    currentTab: String,
    onTabSelected: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Column {
            Divider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f), thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf<Triple<String, String, ImageVector>>(
                    Triple("WORKOUT", "Home", Icons.Default.PlayArrow),
                    Triple("HISTORY", "Activity", Icons.Default.Refresh),
                    Triple("SETTINGS", "Settings", Icons.Default.Settings)
                ).forEach { (tabId, label, icon) ->
                    val isSelected = currentTab == tabId
                    
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onTabSelected(tabId) },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) else Color.Transparent)
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                AnimatedVisibility(visible = isSelected) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = label,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorkoutBackground(isRunning: Boolean) {
    val onBackgroundColor = MaterialTheme.colorScheme.onBackground
    val density = LocalDensity.current

    val infiniteTransition = rememberInfiniteTransition(label = "gridOffset")
    val gridOffsetPx = if (isRunning) {
        val gridSizePx = with(density) { 48.dp.toPx() }
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = gridSizePx,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "offset"
        ).value
    } else {
        0f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Draw Sport Grid Lines (Tile Graphics)
            val gridColor = onBackgroundColor.copy(alpha = 0.06f)
            val strokeWidth = 1.dp.toPx()
            val gridSize = 48.dp.toPx()
            
            val startX = (gridOffsetPx % gridSize) - gridSize
            var x = startX
            while (x < size.width + gridSize) {
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = strokeWidth
                )
                x += gridSize
            }
            
            val startY = (gridOffsetPx % gridSize) - gridSize
            var y = startY
            while (y < size.height + gridSize) {
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = strokeWidth
                )
                y += gridSize
            }
        }
    }
}

@Composable
fun CountdownOverlay(
    countdownValue: Int,
    onCancel: () -> Unit
) {
    val displayText = if (countdownValue == 0) "GO" else countdownValue.toString()
    
    // Scale animation that pops when the number changes
    val scale = remember { Animatable(0.5f) }
    
    LaunchedEffect(countdownValue) {
        scale.snapTo(0.3f)
        scale.animateTo(
            targetValue = 1.0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f)) // Amoled black background with slight transparency
            .clickable(enabled = false) {}, // Consume all tap events
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 48.dp, horizontal = 24.dp)
        ) {
            // Spacer to balance the bottom cancel button
            Spacer(modifier = Modifier.height(64.dp))
            
            // Centered animated numbers/text
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayText,
                    color = PrimaryAccent,
                    fontSize = 120.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer(
                        scaleX = scale.value,
                        scaleY = scale.value
                    )
                )
            }
            
            // Cancel button - only visible if it's counting down (3, 2, 1) and not "GO"
            if (countdownValue > 0) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(56.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(
                        text = "CANCEL",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp
                    )
                }
            } else {
                // Keep the height to prevent layout shifts
                Spacer(modifier = Modifier.height(56.dp))
            }
        }
    }
}

fun formatPresetSummary(
    mode: TimerMode,
    workMs: Long,
    restMs: Long,
    rounds: Int,
    timerMs: Long,
    bpm: Int
): String {
    return when (mode) {
        TimerMode.TIMER -> {
            val min = timerMs / 60000
            val sec = (timerMs % 60000) / 1000
            String.format("%d:%02d", min, sec)
        }
        TimerMode.INTERVALS -> {
            val workStr = formatDurationShort(workMs)
            val restStr = formatDurationShort(restMs)
            "$workStr / $restStr × $rounds"
        }
        TimerMode.EMOM -> {
            "$rounds Rounds"
        }
        TimerMode.TABATA -> {
            val workStr = formatDurationShort(workMs)
            val restStr = formatDurationShort(restMs)
            "$workStr / $restStr × $rounds"
        }
        TimerMode.METRONOME -> {
            "$bpm SPM"
        }
        TimerMode.STOPWATCH -> "Stopwatch"
    }
}

private fun formatDurationShort(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return if (min > 0) {
        if (sec > 0) String.format("%d:%02d", min, sec) else "${min}m"
    } else {
        "${sec}s"
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PresetCard(
    preset: PresetEntity,
    onSelect: () -> Unit,
    onFavoriteToggle: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .combinedClickable(
                onClick = onSelect,
                onLongClick = { showMenu = true }
            ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = preset.mode.name,
                        color = PrimaryAccent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "•",
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatPresetSummary(
                            preset.mode,
                            preset.workDurationMs,
                            preset.restDurationMs,
                            preset.totalRounds,
                            preset.timerDurationMs,
                            preset.bpm
                        ),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            IconButton(onClick = onFavoriteToggle) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Favorite",
                    tint = if (preset.isFavorite) PrimaryAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                )
            }
            
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
            ) {
                if (!preset.isStarter) {
                    DropdownMenuItem(
                        text = { Text("Rename", color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            showMenu = false
                            onRename()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Duplicate", color = MaterialTheme.colorScheme.onSurface) },
                    onClick = {
                        showMenu = false
                        onDuplicate()
                    }
                )
                if (!preset.isStarter) {
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.onSurface) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun QuickStartPanel(
    presets: List<PresetEntity>,
    currentMode: TimerMode,
    onPresetSelect: (PresetEntity) -> Unit,
    onFavoriteToggle: (PresetEntity) -> Unit,
    onRename: (PresetEntity) -> Unit,
    onDuplicate: (PresetEntity) -> Unit,
    onDelete: (PresetEntity) -> Unit,
    onSaveCurrentClick: () -> Unit
) {
    val favoritePresets = presets.filter { it.isFavorite }
    val recentPresets = presets.filter { !it.isFavorite }.sortedByDescending { it.lastUsed }.take(5)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK START",
                style = MaterialTheme.typography.labelMedium,
                color = PrimaryAccent,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            if (currentMode != TimerMode.STOPWATCH) {
                TextButton(
                    onClick = onSaveCurrentClick,
                    colors = ButtonDefaults.textButtonColors(contentColor = PrimaryAccent)
                ) {
                    Text("+ SAVE CURRENT", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(8.dp))

        if (favoritePresets.isNotEmpty()) {
            Text(
                text = "FAVORITES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(vertical = 4.dp)
            )
            favoritePresets.forEach { preset ->
                PresetCard(
                    preset = preset,
                    onSelect = { onPresetSelect(preset) },
                    onFavoriteToggle = { onFavoriteToggle(preset) },
                    onRename = { onRename(preset) },
                    onDuplicate = { onDuplicate(preset) },
                    onDelete = { onDelete(preset) }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Text(
            text = "RECENT PRESETS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        
        if (recentPresets.isEmpty() && favoritePresets.isEmpty()) {
            Text(
                text = "No presets found.",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            recentPresets.forEach { preset ->
                PresetCard(
                    preset = preset,
                    onSelect = { onPresetSelect(preset) },
                    onFavoriteToggle = { onFavoriteToggle(preset) },
                    onRename = { onRename(preset) },
                    onDuplicate = { onDuplicate(preset) },
                    onDelete = { onDelete(preset) }
                )
            }
        }
    }
}



