package com.example.pulse

import android.app.*
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.pulse.data.PulseDatabase
import com.example.pulse.engine.*
import com.example.pulse.ui.PulseAlertManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class WorkoutService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var hasBeenActive = false
    
    companion object {
        const val CHANNEL_ID = "workout_channel"
        const val NOTIFICATION_ID = 1
        
        const val ACTION_PAUSE = "com.example.pulse.ACTION_PAUSE"
        const val ACTION_RESUME = "com.example.pulse.ACTION_RESUME"
        const val ACTION_LAP = "com.example.pulse.ACTION_LAP"
        const val ACTION_END = "com.example.pulse.ACTION_END"
        
        private var _sessionEngine: SessionEngine? = null
        val sessionEngine: SessionEngine get() = _sessionEngine!!
        
        fun isInitialized() = _sessionEngine != null
        
        fun initialize(context: android.content.Context) {
            if (_sessionEngine != null) return
            val appContext = context.applicationContext
            val database = PulseDatabase.getDatabase(appContext)
            val sessionDao = database.sessionDao()
            val recordDao = database.recordDao()
            val recoveryDao = database.recoveryDao()
            val alertManager = PulseAlertManager(appContext)
            _sessionEngine = SessionEngine(
                context = appContext,
                sessionDao = sessionDao,
                recordDao = recordDao,
                recoveryDao = recoveryDao,
                alertCallback = alertManager,
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        observeEngineState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> sessionEngine.pause()
            ACTION_RESUME -> sessionEngine.start()
            ACTION_LAP -> sessionEngine.lap()
            ACTION_END -> {
                sessionEngine.endSession()
                return START_NOT_STICKY
            }
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification("Workout Active", "00:00"),
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, buildNotification("Workout Active", "00:00"))
        }
        return START_STICKY
    }

    private fun observeEngineState() {
        combine(
            sessionEngine.elapsedTime,
            sessionEngine.timerState,
            sessionEngine.currentMode,
            sessionEngine.currentPhase,
            sessionEngine.currentRound
        ) { elapsedTime, timerState, mode, phase, round ->
            if (timerState != TimerState.IDLE) {
                hasBeenActive = true
            }
            
            if (timerState == TimerState.IDLE) {
                if (hasBeenActive) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    notificationManager.cancel(NOTIFICATION_ID)
                    sendCompletionNotification()
                    stopSelf()
                }
                return@combine
            }
            
            val title = when (mode) {
                TimerMode.STOPWATCH -> "Stopwatch"
                TimerMode.TIMER -> "Timer"
                TimerMode.METRONOME -> "Metronome"
                else -> "${mode.name} - Round $round"
            }
            
            val phaseText = if (mode in listOf(TimerMode.INTERVALS, TimerMode.EMOM, TimerMode.TABATA)) {
                "${phase.name}: "
            } else ""
            
            val content = "$phaseText${sessionEngine.formatTime(elapsedTime)}"
            
            updateNotification(title, content, timerState)
        }.launchIn(serviceScope)
    }

    private fun updateNotification(title: String, content: String, state: TimerState) {
        val notification = buildNotification(title, content, state)
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun sendCompletionNotification() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Workout Saved")
            .setContentText("Your session has been saved successfully.")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(false) // swipable
            .setAutoCancel(true) // dismiss when clicked
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
            
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(2, notification)
    }

    private fun buildNotification(title: String, content: String, state: TimerState = TimerState.RUNNING): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val pauseIntent = Intent(this, WorkoutService::class.java).apply { action = ACTION_PAUSE }
        val resumeIntent = Intent(this, WorkoutService::class.java).apply { action = ACTION_RESUME }
        val endIntent = Intent(this, WorkoutService::class.java).apply { action = ACTION_END }
        val lapIntent = Intent(this, WorkoutService::class.java).apply { action = ACTION_LAP }

        val pausePending = PendingIntent.getService(this, 1, pauseIntent, PendingIntent.FLAG_IMMUTABLE)
        val resumePending = PendingIntent.getService(this, 2, resumeIntent, PendingIntent.FLAG_IMMUTABLE)
        val endPending = PendingIntent.getService(this, 3, endIntent, PendingIntent.FLAG_IMMUTABLE)
        val lapPending = PendingIntent.getService(this, 4, lapIntent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (state == TimerState.RUNNING) {
            builder.addAction(android.R.drawable.ic_media_pause, "Pause", pausePending)
            if (sessionEngine.currentMode.value == TimerMode.STOPWATCH) {
                builder.addAction(android.R.drawable.ic_input_add, "Lap", lapPending)
            }
        } else {
            builder.addAction(android.R.drawable.ic_media_play, "Resume", resumePending)
        }
        builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "End Session", endPending)

        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pulse Workout Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing workout tracking and controls"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
