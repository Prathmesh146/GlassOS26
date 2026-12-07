package com.glassos26.launcher.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.glassos26.launcher.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 2x2 iOS 26 hybrid analog + digital glass clock widget.
 */
class BuiltInClockWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val dialView: AnalogDialView
    private val digitalTimeView: TextView
    private val dateLabelView: TextView

    private val handler = Handler(Looper.getMainLooper())
    private val dateFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    private val tickRunnable = object : Runnable {
        override fun run() {
            updateClock()
            val delay = 1000L - (System.currentTimeMillis() % 1000L)
            handler.postDelayed(this, delay)
        }
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_clock, this, true)
        val dialContainer = findViewById<FrameLayout>(R.id.clock_dial_container)
        dialView = AnalogDialView(context)
        dialContainer.addView(
            dialView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        digitalTimeView = findViewById(R.id.clock_digital_time)
        dateLabelView = findViewById(R.id.clock_date_label)
        updateClock()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(tickRunnable)
        super.onDetachedFromWindow()
    }

    fun updateClock() {
        val cal = Calendar.getInstance()
        val is24Hour = DateFormat.is24HourFormat(context)
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        digitalTimeView.text = SimpleDateFormat(pattern, Locale.getDefault()).format(cal.time)
        dateLabelView.text = dateFormat.format(cal.time)
        dialView.setTime(
            cal.get(Calendar.HOUR_OF_DAY) % 12,
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
    }

    private class AnalogDialView(context: Context) : View(context) {
        private var hours = 0
        private var minutes = 0
        private var seconds = 0

        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(90, 255, 255, 255)
            strokeWidth = 3f
        }

        private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(170, 255, 255, 255)
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.5f
        }

        private val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 6f
        }

        private val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(230, 255, 255, 255)
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 4f
        }

        private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(255, 159, 10)
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2f
        }

        private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }

        fun setTime(h: Int, m: Int, s: Int) {
            hours = h
            minutes = m
            seconds = s
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = min(cx, cy) - 4f
            if (radius <= 0f) return

            canvas.drawCircle(cx, cy, radius, ringPaint)

            for (i in 0 until 12) {
                val angle = Math.toRadians((i * 30.0) - 90.0)
                val inner = radius * 0.80f
                val outer = radius * 0.92f
                canvas.drawLine(
                    (cx + inner * cos(angle)).toFloat(),
                    (cy + inner * sin(angle)).toFloat(),
                    (cx + outer * cos(angle)).toFloat(),
                    (cy + outer * sin(angle)).toFloat(),
                    tickPaint
                )
            }

            val hourAngle = Math.toRadians(((hours + minutes / 60.0) * 30.0) - 90.0)
            val minAngle = Math.toRadians(((minutes + seconds / 60.0) * 6.0) - 90.0)
            val secAngle = Math.toRadians((seconds * 6.0) - 90.0)

            canvas.drawLine(
                cx,
                cy,
                (cx + radius * 0.48f * cos(hourAngle)).toFloat(),
                (cy + radius * 0.48f * sin(hourAngle)).toFloat(),
                hourPaint
            )
            canvas.drawLine(
                cx,
                cy,
                (cx + radius * 0.72f * cos(minAngle)).toFloat(),
                (cy + radius * 0.72f * sin(minAngle)).toFloat(),
                minutePaint
            )
            canvas.drawLine(
                cx,
                cy,
                (cx + radius * 0.78f * cos(secAngle)).toFloat(),
                (cy + radius * 0.78f * sin(secAngle)).toFloat(),
                secondPaint
            )
            canvas.drawCircle(cx, cy, 4f, centerPaint)
        }
    }
}
