package com.glassos26.launcher.widgets

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import com.glassos26.launcher.R
import com.glassos26.launcher.data.BuiltInWidgetType
import com.glassos26.launcher.glass.LiquidGlassContainerView

/**
 * Shared Liquid Glass frame for both built-in GlassOS widgets and system [AppWidgetHostView]s,
 * sized for 2x2, 4x2, or 4x4 grid spans.
 */
class LiquidGlassWidgetFrame @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LiquidGlassContainerView(context, attrs, defStyleAttr) {

    var spanX: Int = 2
        private set
    var spanY: Int = 2
        private set

    private var contentView: View? = null

    init {
        setCornerRadius(resources.getDimension(R.dimen.widget_corner_radius))
    }

    fun setWidgetSpan(spanX: Int, spanY: Int) {
        this.spanX = spanX.coerceIn(1, 4)
        this.spanY = spanY.coerceIn(1, 6)
        requestLayout()
    }

    fun setContentView(view: View) {
        contentView?.let { removeView(it) }
        contentView = view
        addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
    }

    fun bindBuiltIn(type: BuiltInWidgetType): View {
        val view: View = when (type) {
            BuiltInWidgetType.CLOCK -> BuiltInClockWidgetView(context)
            BuiltInWidgetType.BATTERY -> BuiltInBatteryWidgetView(context)
            BuiltInWidgetType.CALENDAR -> BuiltInCalendarWidgetView(context)
            BuiltInWidgetType.FOCUS_TIMER -> BuiltInFocusTimerWidgetView(context)
        }
        setContentView(view)
        return view
    }

    fun bindAppWidget(hostView: AppWidgetHostView) {
        setContentView(hostView)
    }

    fun getContentView(): View? = contentView
}
