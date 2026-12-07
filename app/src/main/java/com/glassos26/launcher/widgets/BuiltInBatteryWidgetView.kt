package com.glassos26.launcher.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.BatteryManager
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import com.glassos26.launcher.R
import kotlin.math.min

/**
 * 2x2 live BatteryManager ring + charging status glass widget.
 */
class BuiltInBatteryWidgetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val ringView: BatteryRingView
    private val percentText: TextView
    private val statusText: TextView
    private var receiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent != null) {
                applyBatteryIntent(intent)
            }
        }
    }

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_battery, this, true)
        val ringContainer = findViewById<FrameLayout>(R.id.battery_ring_container)
        ringView = BatteryRingView(context)
        ringContainer.addView(
            ringView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        percentText = findViewById(R.id.battery_percent_text)
        statusText = findViewById(R.id.battery_status_text)
        refreshFromSystem()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!receiverRegistered) {
            val sticky = context.registerReceiver(
                batteryReceiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            receiverRegistered = true
            if (sticky != null) {
                applyBatteryIntent(sticky)
            }
        }
    }

    override fun onDetachedFromWindow() {
        if (receiverRegistered) {
            try {
                context.unregisterReceiver(batteryReceiver)
            } catch (_: IllegalArgumentException) {
            }
            receiverRegistered = false
        }
        super.onDetachedFromWindow()
    }

    fun refreshFromSystem() {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val capacity = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: 100
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) {
            applyBatteryIntent(sticky)
        } else {
            updateUi(capacity, isCharging = false, isFull = capacity == 100)
        }
    }

    private fun applyBatteryIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
        val isFull = status == BatteryManager.BATTERY_STATUS_FULL
        updateUi(pct, isCharging, isFull)
    }

    private fun updateUi(percent: Int, isCharging: Boolean, isFull: Boolean) {
        percentText.text = "$percent%"
        statusText.text = when {
            isFull -> "Charged"
            isCharging -> "Charging"
            percent <= 15 -> "Low Battery"
            else -> "Discharging"
        }
        ringView.setBatteryState(percent, isCharging)
    }

    private class BatteryRingView(context: Context) : View(context) {
        private var percent = 100
        private var isCharging = false
        private val arcBounds = RectF()

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(55, 255, 255, 255)
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }

        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(48, 209, 88)
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }

        fun setBatteryState(percent: Int, isCharging: Boolean) {
            this.percent = percent.coerceIn(0, 100)
            this.isCharging = isCharging
            progressPaint.color = when {
                isCharging || this.percent > 20 -> Color.rgb(48, 209, 88)
                this.percent > 10 -> Color.rgb(255, 214, 10)
                else -> Color.rgb(255, 69, 58)
            }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val stroke = trackPaint.strokeWidth
            val half = stroke / 2f + 2f
            val size = min(width, height).toFloat()
            if (size <= stroke) return
            val left = (width - size) / 2f + half
            val top = (height - size) / 2f + half
            arcBounds.set(left, top, left + size - 2f * half, top + size - 2f * half)
            canvas.drawArc(arcBounds, 0f, 360f, false, trackPaint)
            val sweep = 360f * (percent / 100f)
            canvas.drawArc(arcBounds, -90f, sweep, false, progressPaint)
        }
    }
}
