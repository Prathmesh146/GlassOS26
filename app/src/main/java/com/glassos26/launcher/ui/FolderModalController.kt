package com.glassos26.launcher.ui

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.glassos26.launcher.R
import com.glassos26.launcher.data.AppInfo
import com.glassos26.launcher.data.GridItem
import com.glassos26.launcher.data.LauncherState
import com.glassos26.launcher.glass.GlassPaletteState
import com.glassos26.launcher.glass.LiquidGlassContainerView
import com.glassos26.launcher.glass.SquircleIconRenderer

/**
 * Controls the SpringAnimation-driven expanded folder modal overlay.
 */
class FolderModalController(
    private val container: FrameLayout,
    private val blurTarget: ViewGroup,
    private val windowBackground: Drawable?,
    private val onLaunchApp: (AppInfo) -> Unit,
    private val onRenameFolder: (folderId: String, newTitle: String) -> Unit,
    private val onRemoveFromFolder: (folderId: String, shortcutId: String) -> Unit
) {

    private val context: Context = container.context
    private val modalRoot: View = LayoutInflater.from(context).inflate(R.layout.view_folder_modal, container, false)
    private val scrimView: View = modalRoot.findViewById(R.id.folder_scrim)
    private val modalCard: LiquidGlassContainerView = modalRoot.findViewById(R.id.folder_modal_card)
    private val titleEdit: EditText = modalRoot.findViewById(R.id.folder_title_edit)
    private val recyclerView: RecyclerView = modalRoot.findViewById(R.id.folder_apps_recycler)

    private val iconRenderer = SquircleIconRenderer.getInstance(context)
    private var activeFolderId: String? = null
    private var currentState: LauncherState = LauncherState()
    private var currentPalette: GlassPaletteState = GlassPaletteState()

    val isOpen: Boolean
        get() = container.visibility == View.VISIBLE && activeFolderId != null

    private val adapter = FolderAppsAdapter()

    init {
        container.removeAllViews()
        container.addView(modalRoot)
        modalCard.setCornerRadius(context.resources.getDimension(R.dimen.sheet_corner_radius))
        modalCard.setupBlur(blurTarget, windowBackground)

        recyclerView.layoutManager = GridLayoutManager(context, 3)
        recyclerView.adapter = adapter

        scrimView.setOnClickListener { close() }
        modalCard.setOnClickListener { /* consume click inside card */ }

        titleEdit.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                commitRename()
                hideKeyboard(v)
                v.clearFocus()
                true
            } else {
                false
            }
        }
        titleEdit.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                commitRename()
            }
        }
    }

    fun open(folder: GridItem.FolderItem, state: LauncherState, palette: GlassPaletteState) {
        activeFolderId = folder.id
        currentState = state
        currentPalette = palette

        modalCard.applyPalette(palette)
        titleEdit.setTextColor(palette.textColorPrimary)
        titleEdit.setHintTextColor(palette.textColorSecondary)
        titleEdit.setText(folder.title)
        adapter.submit(folder.items)

        container.visibility = View.VISIBLE
        modalRoot.alpha = 0f
        modalRoot.animate().alpha(1f).setDuration(160L).start()

        modalCard.scaleX = 0.72f
        modalCard.scaleY = 0.72f
        animateCardScale(1f)
    }

    fun updateIfOpen(state: LauncherState, palette: GlassPaletteState) {
        currentState = state
        currentPalette = palette
        val folderId = activeFolderId ?: return
        val updated = state.gridItems.firstOrNull { it.id == folderId } as? GridItem.FolderItem
        if (updated == null) {
            close()
            return
        }
        modalCard.applyPalette(palette)
        adapter.submit(updated.items)
    }

    fun close() {
        if (!isOpen) return
        commitRename()
        hideKeyboard(titleEdit)
        activeFolderId = null

        modalRoot.animate()
            .alpha(0f)
            .setDuration(140L)
            .withEndAction {
                container.visibility = View.GONE
            }
            .start()
        animateCardScale(0.76f)
    }

    private fun commitRename() {
        val id = activeFolderId ?: return
        val text = titleEdit.text?.toString()?.trim().orEmpty()
        if (text.isNotEmpty()) {
            onRenameFolder(id, text)
        }
    }

    private fun animateCardScale(target: Float) {
        SpringAnimation(modalCard, DynamicAnimation.SCALE_X, target).apply {
            spring = SpringForce(target).apply {
                stiffness = SpringForce.STIFFNESS_MEDIUM
                dampingRatio = 0.78f
            }
        }.start()
        SpringAnimation(modalCard, DynamicAnimation.SCALE_Y, target).apply {
            spring = SpringForce(target).apply {
                stiffness = SpringForce.STIFFNESS_MEDIUM
                dampingRatio = 0.78f
            }
        }.start()
    }

    private fun hideKeyboard(view: View) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private inner class FolderAppsAdapter : RecyclerView.Adapter<FolderAppsAdapter.Holder>() {

        private var items: List<GridItem.AppShortcut> = emptyList()

        fun submit(newItems: List<GridItem.AppShortcut>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app_icon, parent, false)
            view.layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (92 * context.resources.displayMetrics.density).toInt()
            )
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        inner class Holder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            private val iconImage: ImageView = itemView.findViewById(R.id.icon_image)
            private val iconLabel: TextView = itemView.findViewById(R.id.icon_label)
            private val removeBadge: ImageView = itemView.findViewById(R.id.remove_badge)

            fun bind(shortcut: GridItem.AppShortcut) {
                val appInfo = currentState.apps.firstOrNull {
                    it.packageName == shortcut.packageName && it.activityName == shortcut.activityName
                } ?: currentState.apps.firstOrNull { it.packageName == shortcut.packageName }

                val iconSizePx = context.resources.getDimensionPixelSize(R.dimen.icon_size)
                if (appInfo != null) {
                    iconImage.setImageBitmap(
                        iconRenderer.renderAppIcon(
                            app = appInfo,
                            style = currentState.iconStyle,
                            sizePx = iconSizePx,
                            accentColor = currentPalette.vibrantColor
                        )
                    )
                    iconLabel.text = appInfo.label
                    itemView.setOnClickListener {
                        if (!currentState.isJiggleMode) {
                            close()
                            onLaunchApp(appInfo)
                        }
                    }
                } else {
                    iconImage.setImageDrawable(null)
                    iconLabel.text = shortcut.label
                    itemView.setOnClickListener(null)
                }

                iconLabel.setTextColor(currentPalette.textColorPrimary)
                removeBadge.visibility = if (currentState.isJiggleMode) View.VISIBLE else View.GONE
                removeBadge.setOnClickListener {
                    activeFolderId?.let { fId ->
                        onRemoveFromFolder(fId, shortcut.id)
                    }
                }
                itemView.setOnLongClickListener {
                    activeFolderId?.let { fId ->
                        onRemoveFromFolder(fId, shortcut.id)
                    }
                    true
                }
            }
        }
    }
}
