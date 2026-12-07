package com.glassos26.launcher.widgets

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.FrameLayout
import android.widget.TextView
import com.glassos26.launcher.R
import java.util.Locale

enum class FocusPhase(val durationMs: Long, val label: String) {
    FOCUS(25 * 60 * 1000L, "FOCUS · 25:00"),
    BREAK(5 * 60 * 1000L, "BREAK · 05:00")
}

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class FocusTimerState(
    val phase: FocusPhase = FocusPhase.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val remainingMs: Long = FocusPhase.FOCUS.durationMs,
    val completedSessions: Int = 0
)

/**
 * Pure JVM-testable state machine for [BuiltInFocusTimerWidgetView].
 */
class FocusTimerStateMachine(initialState: FocusTimerState = FocusTimerState()) {
    var state: FocusTimerState = initialState
        private set

    fun start(): FocusTimerState {
        if (state.status == TimerStatus.RUNNING) return state
        val remaining = if (state.remainingMs <= 0L) state.phase.durationMs else state.remainingMs
        state = state.copy(status = TimerStatus.RUNNING, remainingMs = remaining)
        return state
    }

    fun pause(): FocusTimerState {
        if (state.status != TimerStatus.RUNNING) return state
        state = state.copy(status = TimerStatus.PAUSED)
        return state
    }

    fun reset(): FocusTimerState {
        state = state.copy(
            status = TimerStatus.IDLE,
            remainingMs = state.phase.durationMs
        )
        return state
    }

    fun togglePhase(): FocusTimerState {
        val nextPhase = if (state.phase == FocusPhase.FOCUS) FocusPhase.BREAK else FocusPhase.FOCUS
        state = state.copy(
            phase = nextPhase,
            status = TimerStatus.IDLE,
            remainingMs = nextPhase.durationMs
        )
        return state
    }

    fun onTick(millisUntilFinished: Long): FocusTimerState {
        if (state.status != TimerStatus.RUNNING) return state
        state = state.copy(remainingMs = millisUntilFinished.coerceAtLeast(0L))
        return state
    }

    fun onFinish(): FocusTimerState {
        val nextSessions = if (state.phase == FocusPhase.FOCUS) {
            state.completedSessions + 1
        } else {
            state.completedSessions
        }
        val nextPhase = if (state.phase == FocusPhase.FOCUS) FocusPhase.BREAK else FocusPhase.FOCUS
        state = FocusTimerState(
            phase = nextPhase,
            status = TimerStatus.IDLE,
            remainingMs = nextPhase.durationMs,
            completedSessions = nextSessions
        )
        return state
    }

    companion object {
        fun formatTime(ms: Long): String {
            val totalSeconds = ((ms.coerceAtLeast(0L) + 999L) / 1000L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

/**
 * 4x2 interactive Pomodoro 25:00 / 05:00 CountDownTimer widget with Start/Pause/Reset glass pills.
 */
class BuiltInFocusTimerWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val phaseBadge: TextView
    private val timerDisplay: TextView
    private val sessionsLabel: TextView
    private val startPauseBtn: TextView
    private val resetBtn: TextView

    val stateMachine = FocusTimerStateMachine()
    private var countDownTimer: CountDownTimer? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_focus_timer, this, true)
        phaseBadge = findViewById(R.id.focus_phase_badge)
        timerDisplay = findViewById(R.id.focus_timer_display)
        sessionsLabel = findViewById(R.id.focus_sessions_label)
        startPauseBtn = findViewById(R.id.focus_btn_start_pause)
        resetBtn = findViewById(R.id.focus_btn_reset)

        stylePill(startPauseBtn, Color.argb(68, 255, 255, 255))
        stylePill(resetBtn, Color.argb(38, 255, 255, 255))

        phaseBadge.setOnClickListener {
            cancelTimer()
            stateMachine.togglePhase()
            render()
        }

        startPauseBtn.setOnClickListener {
            when (stateMachine.state.status) {
                TimerStatus.RUNNING -> {
                    cancelTimer()
                    stateMachine.pause()
                    render()
                }
                TimerStatus.IDLE, TimerStatus.PAUSED -> {
                    stateMachine.start()
                    startCountDown(stateMachine.state.remainingMs)
                    render()
                }
            }
        }

        resetBtn.setOnClickListener {
            cancelTimer()
            stateMachine.reset()
            render()
        }

        render()
    }

    override fun onDetachedFromWindow() {
        cancelTimer()
        if (stateMachine.state.status == TimerStatus.RUNNING) {
            stateMachine.pause()
            render()
        }
        super.onDetachedFromWindow()
    }

    private fun startCountDown(durationMs: Long) {
        cancelTimer()
        countDownTimer = object : CountDownTimer(durationMs, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                stateMachine.onTick(millisUntilFinished)
                render()
            }

            override fun onFinish() {
                countDownTimer = null
                stateMachine.onFinish()
                render()
            }
        }.start()
    }

    private fun cancelTimer() {
        countDownTimer?.cancel()
        countDownTimer = null
    }

    private fun render() {
        val s = stateMachine.state
        phaseBadge.text = s.phase.label
        phaseBadge.setTextColor(
            if (s.phase == FocusPhase.FOCUS) Color.rgb(255, 159, 10) else Color.rgb(48, 209, 88)
        )
        timerDisplay.text = FocusTimerStateMachine.formatTime(s.remainingMs)
        startPauseBtn.text = when (s.status) {
            TimerStatus.RUNNING -> "Pause"
            TimerStatus.PAUSED -> "Resume"
            TimerStatus.IDLE -> "Start"
        }
        sessionsLabel.text = if (s.completedSessions > 0) {
            "Sessions: ${s.completedSessions} · Tap label to switch"
        } else {
            "Tap label to switch Focus / Break"
        }
    }

    private fun stylePill(view: TextView, fillColor: Int) {
        val radius = 17f * resources.displayMetrics.density
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(fillColor)
            setStroke((1f * resources.displayMetrics.density).toInt(), Color.argb(90, 255, 255, 255))
        }
    }
}
