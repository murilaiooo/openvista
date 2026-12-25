package com.openvista.prototype.ui

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.text.TextUtils
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import com.openvista.prototype.LibraryRoute
import com.openvista.prototype.OpenVistaActivity
import com.openvista.prototype.R
import com.openvista.prototype.library.LibraryItem
import com.openvista.prototype.library.LibraryStore
import com.openvista.prototype.library.MediaFamily
import com.openvista.prototype.playback.PlaybackSession
import com.openvista.prototype.playback.PlaybackSnapshot

/** Focused controls consume arrows; hidden controls leave contextual arrows to the scene. */
@UnstableApi
class PlayerScreen(private val host: OpenVistaActivity, private val store: LibraryStore) {
    private val ui get() = host.ui
    private val main = Handler(Looper.getMainLooper())
    private var session: PlaybackSession? = null
    private var scene: SceneView? = null
    private val ambient get() = scene?.ambient
    private var menu: LinearLayout? = null
    private var title: TextView? = null
    private var subtitle: TextView? = null
    private var previousButton: Button? = null
    private var pauseButton: Button? = null
    private var nextButton: Button? = null
    private var soundButton: Button? = null
    private var diagnostics: TextView? = null
    private var attached = false
    private var dialog = false
    private val hide = Runnable { if (!dialog) dismissMenu() }
    val isAttached get() = attached && session?.isReleased != true
    val currentItemId get() = session?.currentItem?.id

    fun create(items: List<LibraryItem>, selected: String?, shuffle: Boolean, saved: PlaybackSnapshot? = null): View {
        stop()
        attached = true
        val frame = FrameLayout(host).apply { setBackgroundColor(Color.BLACK) }
        // Loading states stay silent; only failures the viewer can act on are shown.
        val createdScene = SceneView(host, store).also { frame.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        scene = createdScene
        diagnostics = ui.description("").apply {
            setBackgroundColor(0xC0000000.toInt()); visibility = View.GONE
        }.also { frame.addView(it, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL or Gravity.END)) }
        // A bottom sheet over a soft scrim: the scene stays visible above it and nothing floats mid-frame.
        val panel = ui.column().apply {
            setPadding(ui.dp(42), ui.dp(40), ui.dp(42), ui.dp(24))
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(0xE6050C14.toInt(), 0xB3050C14.toInt(), 0x4D050C14, 0)); visibility = View.GONE
            isFocusable = false
        }
        menu = panel
        title = ui.text("", 17f).apply { typeface = TvDesign.light; maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        subtitle = ui.text("", 10.5f, TvDesign.muted).apply { maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
        panel.addView(title)
        panel.addView(subtitle, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ui.dp(10) })
        val controls = ui.row()
        previousButton = pill(controls, R.string.control_previous, TvIcon.Symbol.PREVIOUS, "previous") { session?.previous(); interaction() }
        pauseButton = pill(controls, R.string.control_pause, TvIcon.Symbol.PAUSE, "pause") { session?.togglePause(); interaction() }
        nextButton = pill(controls, R.string.control_next, TvIcon.Symbol.NEXT, "next") { session?.next(); interaction() }
        soundButton = pill(controls, R.string.control_mute, TvIcon.Symbol.VOLUME, "sound") {
            session?.let { it.setMuted(!it.isMuted) }; interaction()
        }
        // Toggles keep the width of their longer label, so the row never shifts under focus.
        pauseButton?.let { reserveWidth(it, R.string.control_pause, R.string.control_play) }
        soundButton?.let { reserveWidth(it, R.string.control_mute, R.string.control_unmute) }
        controls.addView(View(host), LinearLayout.LayoutParams(0, 1, 1f))
        pill(controls, R.string.control_forecast, TvIcon.Symbol.WEATHER, "forecast") { host.openForecast(session?.currentItem) }
        pill(controls, R.string.library, TvIcon.Symbol.LIBRARY, "library") {
            host.open(LibraryRoute(if (session?.currentItem?.family == MediaFamily.VIDEOS) "videos" else "cameras"))
        }
        pill(controls, R.string.settings, TvIcon.Symbol.SETTINGS, "settings") { host.open(LibraryRoute("settings")) }
        pill(controls, R.string.control_more, TvIcon.Symbol.MORE, "more") { showMore() }
        panel.addView(controls, LinearLayout.LayoutParams(-1, -2))
        frame.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        val created = PlaybackSession(host, store, { notice ->
            scene?.show(notice)
            updateDiagnostics()
        }, { item ->
            ambient?.updateItem(item)
            refreshControls()
        }, {
            attached = false
            main.removeCallbacksAndMessages(null)
            scene?.detach()
        })
        session = created
        createdScene.attach(created)
        created.player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (session === created && !created.isReleased) updateDiagnostics()
            }
        })
        if (saved != null) created.restore(saved) else created.play(items, selected, shuffle)
        createdScene.video.requestFocus()
        return frame
    }

    fun dispatchKey(event: KeyEvent): Boolean {
        if (!attached || dialog) return false
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return false
        if (event.action != KeyEvent.ACTION_DOWN) return false
        ambient?.userInteraction()
        when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> { if (event.repeatCount == 0) session?.togglePause(); interaction(); return true }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                session?.let { if (!it.isReleased && !it.player.playWhenReady) it.togglePause() }
                interaction(); return true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                session?.let { if (!it.isReleased && it.player.playWhenReady) it.togglePause() }
                interaction(); return true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> { if (event.repeatCount == 0) session?.next(); interaction(); return true }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { if (event.repeatCount == 0) session?.previous(); interaction(); return true }
            KeyEvent.KEYCODE_MEDIA_REWIND -> { session?.seekBy(-10_000); interaction(); return true }
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { session?.seekBy(10_000); interaction(); return true }
        }
        if (menu?.visibility == View.VISIBLE) { interaction(); return false }
        return when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { if (event.repeatCount == 0) showMenu(); true }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (session?.currentItem?.family == MediaFamily.VIDEOS) session?.seekBy(-10_000) else if (event.repeatCount == 0) session?.previous()
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP -> {
                if (session?.currentItem?.family == MediaFamily.VIDEOS) session?.seekBy(10_000) else if (event.repeatCount == 0) session?.next()
                true
            }
            else -> false
        }
    }

    fun hideControls(): Boolean {
        if (menu?.visibility != View.VISIBLE) return false
        dismissMenu(); return true
    }
    fun dialogOpened() { dialog = true; main.removeCallbacks(hide) }
    fun dialogClosed() { dialog = false; interaction() }
    private fun showMenu() {
        refreshControls()
        menu?.visibility = View.VISIBLE; ambient?.setControlsVisible(true)
        pauseButton?.requestFocus(); interaction()
    }
    private fun dismissMenu() { main.removeCallbacks(hide); menu?.visibility = View.GONE; ambient?.setControlsVisible(false); diagnostics?.visibility = View.GONE; scene?.video?.requestFocus() }
    private fun interaction() {
        ambient?.userInteraction(); main.removeCallbacks(hide); if (!dialog) main.postDelayed(hide, 5000)
        refreshControls(); updateDiagnostics()
    }

    private fun pill(parent: LinearLayout, label: Int, icon: TvIcon.Symbol, key: String, action: () -> Unit): Button =
        ui.button(parent, host.getString(label), key, action).apply {
            textSize = 10.5f
            gravity = Gravity.CENTER
            minHeight = ui.dp(30); minimumHeight = ui.dp(30)
            setPadding(ui.dp(12), ui.dp(4), ui.dp(15), ui.dp(4))
            background = TvDesign.control(host, base = 0x8C0A1724.toInt(), stroke = 0x33FFFFFF, radiusDp = 15f)
            compoundDrawablePadding = ui.dp(7)
            setIcon(this, icon)
            layoutParams = (layoutParams as LinearLayout.LayoutParams).apply {
                width = LinearLayout.LayoutParams.WRAP_CONTENT; weight = 0f
                setMargins(0, 0, ui.dp(7), 0)
            }
        }

    private fun reserveWidth(button: Button, vararg labels: Int) {
        val text = labels.maxOf { button.paint.measureText(host.getString(it)) }
        val icon = button.compoundDrawablesRelative[0]?.intrinsicWidth ?: 0
        button.minWidth = (text + icon + button.compoundDrawablePadding + button.paddingStart + button.paddingEnd).toInt() + 1
        button.minimumWidth = button.minWidth
    }

    private fun setIcon(button: Button, icon: TvIcon.Symbol) =
        button.setCompoundDrawablesRelativeWithIntrinsicBounds(TvIcon(host, icon, 11f, TvDesign.text, 1.8f), null, null, null)

    /** Labels name the action a press performs now; the header names what is on screen. */
    private fun refreshControls() {
        val current = session?.takeIf { !it.isReleased } ?: return
        val item = current.currentItem
        title?.text = item?.title.orEmpty()
        val place = item?.let { listOf(it.city, it.country).filter(String::isNotBlank) }.orEmpty()
        val position = current.position?.takeIf { it.second > 1 }?.let { host.getString(R.string.control_position, it.first, it.second) }
        subtitle?.text = (place + listOfNotNull(position)).joinToString("  ·  ")
        val playing = current.wantsToPlay
        pauseButton?.let { button ->
            val label = host.getString(if (playing) R.string.control_pause else R.string.control_play)
            if (button.text != label) { button.text = label; setIcon(button, if (playing) TvIcon.Symbol.PAUSE else TvIcon.Symbol.PLAY) }
        }
        soundButton?.let { button ->
            val muted = current.isMuted
            val label = host.getString(if (muted) R.string.control_unmute else R.string.control_mute)
            if (button.text != label) { button.text = label; setIcon(button, if (muted) TvIcon.Symbol.MUTE else TvIcon.Symbol.VOLUME) }
        }
        val single = (current.position?.second ?: 0) <= 1
        previousButton?.isEnabled = !single
        nextButton?.isEnabled = !single
    }

    /** Rare actions stay one press away without crowding the transport row. */
    private fun showMore() {
        val current = session?.takeIf { !it.isReleased } ?: return
        val family = current.currentItem?.family
        val actions = mutableListOf<Pair<String, () -> Unit>>()
        if (family != MediaFamily.CAMERAS) actions += host.getString(R.string.play_cameras) to { switchFamily(MediaFamily.CAMERAS) }
        if (family != MediaFamily.VIDEOS) actions += host.getString(R.string.play_my_videos) to { switchFamily(MediaFamily.VIDEOS) }
        actions += host.getString(R.string.audio_track) to { selectAudio() }
        actions += host.getString(R.string.retry) to { current.retry(); interaction() }
        if (current.isFallback) actions += host.getString(R.string.stay_local) to { current.stayLocal(); interaction() }
        host.showDialog(AlertDialog.Builder(host).setTitle(R.string.control_more)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton(R.string.close, null).create())
    }
    private fun switchFamily(family: MediaFamily) {
        val items = store.items().filter { it.family == family }
        if (items.isEmpty()) { scene?.message(host.getString(R.string.no_playable_items), persistent = false); interaction(); return }
        if (family == MediaFamily.CAMERAS) host.mutate { store.saveSettings(store.settings().copy(stayLocal = false)) }
        host.play(items, shuffle = family == MediaFamily.CAMERAS)
    }
    private fun selectAudio() {
        if (session?.isReleased != false) return
        val player = session?.player ?: return
        val tracks = player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSupported(it) }.map { index -> group to index }
        }
        if (tracks.isEmpty()) {
            host.showDialog(AlertDialog.Builder(host).setMessage(R.string.no_audio).setPositiveButton(R.string.close, null).create()); return
        }
        val labels = listOf(host.getString(R.string.auto_audio)) + tracks.mapIndexed { i, (group, index) ->
            val format = group.getTrackFormat(index)
            host.getString(R.string.audio_track_name, i + 1, format.label ?: format.language ?: host.getString(R.string.unknown))
        }
        host.showDialog(AlertDialog.Builder(host).setTitle(R.string.audio_track).setItems(labels.toTypedArray()) { _, which ->
            if (session?.isReleased != false || session?.player !== player) return@setItems
            val builder = player.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            if (which > 0) tracks[which - 1].let { (group, index) -> builder.addOverride(TrackSelectionOverride(group.mediaTrackGroup, listOf(index))) }
            player.trackSelectionParameters = builder.build()
            interaction()
        }.setNegativeButton(R.string.cancel, null).create())
    }
    private fun updateDiagnostics() {
        diagnostics?.visibility = if (store.settings().diagnosticsEnabled && menu?.visibility == View.VISIBLE) View.VISIBLE else View.GONE
        diagnostics?.text = session?.diagnostics().orEmpty()
    }
    fun diagnosticText() = session?.diagnostics().orEmpty()
    fun snapshot(): PlaybackSnapshot? = session?.snapshot()
    fun suspendPlayback(): PlaybackSnapshot? = snapshot().also { stop() }
    fun stop() {
        attached = false; dialog = false
        main.removeCallbacksAndMessages(null)
        scene?.detach()
        session?.release(); session = null
        scene = null; menu = null; diagnostics = null; title = null; subtitle = null
        previousButton = null; pauseButton = null; nextButton = null; soundButton = null
    }
}
