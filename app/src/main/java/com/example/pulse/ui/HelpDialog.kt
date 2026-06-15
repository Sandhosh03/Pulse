package com.example.pulse.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.pulse.engine.TimerMode
import com.example.pulse.ui.theme.PrimaryAccent
import com.example.pulse.ui.theme.SecondaryText
import com.example.pulse.ui.theme.SurfaceCard
import java.util.Locale

data class HelpContent(
    val purpose: String,
    val whenToUse: String,
    val exampleWorkout: String,
    val controls: String,
    val sessionReport: String,
    val benefits: String,
    val trainingTip: String
)

private fun getHelpContent(mode: TimerMode): HelpContent {
    return when (mode) {
        TimerMode.INTERVALS -> HelpContent(
            purpose = "High-intensity cardiovascular training involving alternating work and recovery phases.",
            whenToUse = "Speed development, sprint intervals, running workouts, and metabolic conditioning.",
            exampleWorkout = "10 rounds of 30 seconds sprint (Work) followed by 30 seconds walk (Rest).",
            controls = "Tap Start to begin the preparation countdown. During the work phase, tap Done to skip early to rest. Tap Pause to temporarily stop the timers.",
            sessionReport = "Generates total work and rest times, rounds completed, and a detailed breakdown of each interval's duration.",
            benefits = "Maximizes VO2 max, increases caloric burn post-workout, and builds mental resilience.",
            trainingTip = "Start with 6 rounds of 1 minute work and 30 seconds recovery if you are new to interval training."
        )
        TimerMode.EMOM -> HelpContent(
            purpose = "Every Minute On The Minute. Complete a target exercise within each minute, using the remaining time to recover.",
            whenToUse = "Strength endurance, pacing practice, training volume accumulation, and conditioning.",
            exampleWorkout = "10 rounds. Perform 15 kettlebell swings inside each minute, then recover during the remaining seconds.",
            controls = "Ticks count down from 60 seconds. Tap Done as soon as you complete the target exercise. The engine immediately switches to rest phase for the remainder of that minute, transitioning to the next round when the minute ends.",
            sessionReport = "Tracks your active work vs rest intervals for each minute, rounds completed, and overall pace consistency.",
            benefits = "Teaches structural pacing, builds work capacity under fatigue, and provides a clear progress metric.",
            trainingTip = "Finish your work early to maximize recovery before the next minute begins."
        )
        TimerMode.TABATA -> HelpContent(
            purpose = "Standardized maximum-intensity interval protocol consisting of fixed rounds of maximum effort and recovery.",
            whenToUse = "Short-duration, high-intensity anaerobic conditioning and cardiovascular stamina.",
            exampleWorkout = "8 rounds of 20 seconds maximum effort work followed by 10 seconds rest.",
            controls = "Preset values are loaded automatically (20s work, 10s rest, 8 rounds). Tap Start to begin the session. Tap Pause if you need a break.",
            sessionReport = "Displays your total round counts, completed vs total intervals, work/recovery durations, and chronological event logs.",
            benefits = "Burns body fat rapidly, increases anaerobic capacity, and boosts metabolic rate in just 4 minutes.",
            trainingTip = "Keep the intensity high during the work phase to get the maximum HIIT benefit."
        )
        TimerMode.METRONOME -> HelpContent(
            purpose = "Keeps a steady rhythmic audio beat to monitor and maintain target performance cadence.",
            whenToUse = "Running cadence development, cycling RPM training, and pacing drills.",
            exampleWorkout = "Set BPM to 180 and sync your foot strikes to the audio beats to practice optimal running cadence.",
            controls = "Adjust BPM using the '+' or '-' buttons, or select from common presets. Tap Start to play the auditory ticks, and Pause to stop.",
            sessionReport = "Records your total active SPM (Steps Per Minute) time, duration of cadence training, and log timeline.",
            benefits = "Reduces impact forces on joints, increases running efficiency, and helps prevent overstriding injuries.",
            trainingTip = "Most recreational runners benefit from cadence training between 170 and 180 BPM."
        )
        TimerMode.STOPWATCH -> HelpContent(
            purpose = "Measures elapsed time for sets, drills, laps, or generic workout sessions.",
            whenToUse = "Direct timing of sports activities, running laps, time trials, and circuit sets.",
            exampleWorkout = "Run 4 laps around a track, tapping Lap at the end of each lap to record individual split times.",
            controls = "Tap Start to count up. Tap Lap to record splits. Tap Pause to halt timekeeping, and hold End for 1 second to save.",
            sessionReport = "Computes total elapsed time, active split durations, fastest lap, slowest lap, and average lap metrics.",
            benefits = "Provides precise performance tracking, helps evaluate pacing strategy, and maps progress over time.",
            trainingTip = "Use laps to mark set distances or intervals during a workout."
        )
        TimerMode.TIMER -> HelpContent(
            purpose = "Countdown time tracking for dedicated sets, recovery breaks, stretching, or timed exercises.",
            whenToUse = "Warm-ups, cooling down, stretching blocks, static holds, and generic rest breaks.",
            exampleWorkout = "A 5-minute recovery block or a 60-second plank hold set.",
            controls = "Set custom minutes and seconds in the configuration dialog. Tap Start to count down. An alert plays when the timer finishes.",
            sessionReport = "Logs total countdown duration, pause events, and completion status.",
            benefits = "Enforces strict rest intervals, tracks static holds precisely, and structures workout blocks.",
            trainingTip = "Set custom intervals for specific stretches or recovery durations."
        )
    }
}

private fun formatModeName(mode: TimerMode): String {
    return when (mode) {
        TimerMode.STOPWATCH -> "Stopwatch"
        TimerMode.TIMER -> "Timer"
        TimerMode.INTERVALS -> "Intervals"
        TimerMode.EMOM -> "EMOM"
        TimerMode.TABATA -> "Tabata"
        TimerMode.METRONOME -> "Metronome"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpDialog(
    mode: TimerMode,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        // Dim overlay (40% opacity black)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            // Enter Transition Animation
            val transitionState = remember { MutableTransitionState(false) }.apply {
                targetState = true
            }
            val transition = updateTransition(transitionState, label = "HelpDialogTransition")
            
            val scale by transition.animateFloat(
                transitionSpec = { tween(durationMillis = 250) },
                label = "scale"
            ) { state -> if (state) 1f else 0.85f }
            
            val alpha by transition.animateFloat(
                transitionSpec = { tween(durationMillis = 250) },
                label = "alpha"
            ) { state -> if (state) 1f else 0f }

            // Help Card
            Card(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .fillMaxHeight(0.85f)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        alpha = alpha
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Consume click inside card */ },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${formatModeName(mode)} Guide",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Black
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Scrollable Help Content
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        val content = getHelpContent(mode)
                        
                        HelpSection("Purpose", content.purpose)
                        HelpSection("When to Use", content.whenToUse)
                        HelpSection("Example Workout", content.exampleWorkout)
                        HelpSection("Controls Explanation", content.controls)
                        HelpSection("Session Report", content.sessionReport)
                        HelpSection("Training Benefits", content.benefits)
                        
                        Spacer(modifier = Modifier.height(24.dp))
                        Divider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Training Tip
                        Text(
                            text = "TRAINING TIP",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryAccent,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = content.trainingTip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HelpSection(title: String, body: String) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = PrimaryAccent,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            lineHeight = 20.sp
        )
    }
}

@Composable
fun HelpIcon(onClick: () -> Unit, modifier: Modifier = Modifier) {
    var isPressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                        onClick()
                    }
                )
            }
            .border(1.dp, if (isPressed) PrimaryAccent else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f), CircleShape)
            .background(if (isPressed) PrimaryAccent.copy(alpha = 0.15f) else Color.Transparent),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "?",
            color = if (isPressed) PrimaryAccent else MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
