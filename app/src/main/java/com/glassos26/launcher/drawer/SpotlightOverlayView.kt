package com.glassos26.launcher.drawer

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.IconStyle
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView
import com.glassos26.launcher.glass.SquircleIconRenderer
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderScriptBlur

/**
 * Full-screen BlurView (RenderScriptBlur) Spotlight Search overlay with auto-focused EditText,
 * recent apps row, DiffUtil instant filtering, and keyboard/dismiss handling.
 */
class SpotlightOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val blurView: BlurView
    private val searchBarContainer: LiquidGlassContainerView
    private val searchInput: EditText
    private val cancelButton: TextView
    private val recentHeader: TextView
    private val recentRecycler: RecyclerView
    private val resultsRecycler: RecyclerView

    private val iconRenderer = SquircleIconRenderer.getInstance(context)
    private val recentAdapter: SpotlightAdapter
    private val resultsAdapter: SpotlightAdapter

    private var allApps: List<AppInfo> = emptyList()
    private var recentApps: List<AppInfo> = emptyList()
    private var iconStyle: IconStyle = IconStyle.LIGHT
    private var paletteState: GlassPaletteState = GlassPaletteState()

    var onAppClick: ((AppInfo) -> Unit)? = null
    var onDismiss: (() -> Unit)? = null

    init {
        LayoutInflater.from(context).inflate(R.layout.view_spotlight_overlay, this, true)
        blurView = findViewById(R.id.spotlight_blur_view)
        searchBarContainer = findViewById(R.id.spotlight_search_bar_container)
        searchInput = findViewById(R.id.spotlight_search_input)
        cancelButton = findViewById(R.id.spotlight_cancel_button)
        recentHeader = findViewById(R.id.spotlight_recent_header)
        recentRecycler = findViewById(R.id.spotlight_recent_recycler)
        resultsRecycler = findViewById(R.id.spotlight_results_recycler)

        searchBarContainer.setCornerRadius(resources.getDimension(R.dimen.pill_corner_radius))

        val recentWidth = (80 * resources.displayMetrics.density).toInt()
        recentAdapter = SpotlightAdapter(iconRenderer, horizontalItemWidthPx = recentWidth) { app ->
            launchAndDismiss(app)
        }
        resultsAdapter = SpotlightAdapter(iconRenderer) { app ->
            launchAndDismiss(app)
        }

        recentRecycler.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        recentRecycler.adapter = recentAdapter

        resultsRecycler.layoutManager = GridLayoutManager(context, 4)
        resultsRecycler.adapter = resultsAdapter

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                filterApps(s?.toString().orEmpty())
            }
        })

        searchInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val firstMatch = resultsAdapter.currentList.firstOrNull()
                if (firstMatch != null) {
                    launchAndDismiss(firstMatch)
                }
                true
            } else {
                false
            }
        }

        cancelButton.setOnClickListener { dismiss() }
        findViewById<View>(R.id.spotlight_scrim).setOnClickListener { dismiss() }
        visibility = View.GONE
    }

    fun setupBlur(rootView: ViewGroup, background: Drawable?) {
        val facade = blurView.setupWith(rootView, RenderScriptBlur(context))
        if (background != null) {
            facade.setFrameClearDrawable(background)
        }
        facade.setBlurRadius(24f).setBlurAutoUpdate(true)
        blurView.setOverlayColor(Color.TRANSPARENT)
        searchBarContainer.setupBlur(rootView, background)
    }

    fun setApps(apps: List<AppInfo>, recent: List<AppInfo>) {
        allApps = apps
        recentApps = recent
        recentAdapter.submitList(recent)
        filterApps(searchInput.text?.toString().orEmpty())
    }

    fun setIconStyle(style: IconStyle) {
        iconStyle = style
        updateAdapterAppearance()
    }

    fun applyPalette(palette: GlassPaletteState) {
        paletteState = palette
        searchBarContainer.applyPalette(palette)
        updateAdapterAppearance()
    }

    fun show() {
        if (visibility == View.VISIBLE) return
        searchInput.setText("")
        filterApps("")
        visibility = View.VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(180L).start()
        searchInput.requestFocus()
        post {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    fun dismiss() {
        if (visibility != View.VISIBLE) return
        hideKeyboard()
        animate()
            .alpha(0f)
            .setDuration(150L)
            .withEndAction {
                visibility = View.GONE
                onDismiss?.invoke()
            }
            .start()
    }

    fun isShowing(): Boolean = visibility == View.VISIBLE

    private fun launchAndDismiss(app: AppInfo) {
        hideKeyboard()
        visibility = View.GONE
        onAppClick?.invoke(app)
        onDismiss?.invoke()
    }

    private fun filterApps(rawQuery: String) {
        val query = rawQuery.trim().lowercase()
        val showRecent = query.isEmpty() && recentApps.isNotEmpty()
        recentHeader.visibility = if (showRecent) View.VISIBLE else View.GONE
        recentRecycler.visibility = if (showRecent) View.VISIBLE else View.GONE

        val filtered = if (query.isEmpty()) {
            allApps
        } else {
            allApps.filter {
                it.label.lowercase().contains(query) || it.packageName.lowercase().contains(query)
            }
        }
        resultsAdapter.submitList(filtered)
    }

    private fun updateAdapterAppearance() {
        recentAdapter.updateIconAppearance(iconStyle, paletteState.vibrantColor, Color.WHITE)
        resultsAdapter.updateIconAppearance(iconStyle, paletteState.vibrantColor, Color.WHITE)
    }

    private fun hideKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(searchInput.windowToken, 0)
        searchInput.clearFocus()
    }
}
