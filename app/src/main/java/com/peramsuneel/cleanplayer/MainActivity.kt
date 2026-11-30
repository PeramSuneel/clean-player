package com.peramsuneel.cleanplayer

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.view.PixelCopy
import android.view.SurfaceView
import android.os.Environment
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.MotionEvent
import android.view.GestureDetector
import android.view.LayoutInflater
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.view.WindowManager
import android.view.View
import android.view.ViewGroup
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.RectF
import android.view.ScaleGestureDetector
import android.view.TextureView
import android.view.OrientationEventListener
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Size
import android.widget.ImageView
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.pm.ActivityInfo
import android.widget.FrameLayout
import android.graphics.Color
import android.widget.PopupWindow
import android.graphics.Typeface
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

private const val HOME_BRAND_LOGO_ENABLED = true
private const val VOLUME_PERCENT_INDICATOR_ENABLED = true
private const val MUTE_BUTTON_ENABLED = true
private const val REPLAY_AT_END_ENABLED = true
private const val PLAYER_MENU_FIX_ENABLED = true
private const val PLAYER_VECTOR_ICONS_ENABLED = true
private const val PLAYER_PALETTE_ENABLED = true
private const val PLAYER_SMOOTH_UI_ENABLED = true
private const val SUBTITLE_SIZE_ENABLED = true
private const val SUBTITLE_FILE_ENABLED = true
private const val LOCAL_SUBTITLES_ENABLED = false
private const val PLAYER_TOP_LEFT_ENABLED = true
private const val AUDIO_TRACK_SESSION_MEMORY_ENABLED = true
private const val SPEED_LABEL_LIVE_ENABLED = true
private const val SCREENSHOT_ENABLED = false
private const val REPEAT_ONE_ENABLED = false
private const val LIVE_SCRUBBING_ENABLED = true
private const val OPTIONS_ROW_MEDIA_ACTIONS_ENABLED = false
private const val PLAYER_TOP_OPTIONS_LAYOUT_ENABLED = true
private const val PLAYER_INLINE_OPTIONS_ENABLED = true
private const val PLAYER_FULLSCREEN_OVERLAY_ENABLED = true
private const val BOTTOM_ROTATION_BUTTON_ENABLED = true
private const val LANDSCAPE_COMPACT_CONTROLS_ENABLED = true
private const val PLAYER_ICON_REFRESH_ENABLED = true
private const val BOTTOM_CONTROLS_CENTERED_ENABLED = true
private const val PINCH_ZOOM_ENABLED = true
private const val ASPECT_RATIO_V21_ENABLED = true
private const val LONG_PRESS_2X_V21_ENABLED = true
internal const val OVERLAY_ROW_FIX_V21_ENABLED = true
internal const val ICON_ROW_LEFT_V21_ENABLED = true
private const val SEEK_BAR_STEP_MS = 3_000L
private const val NEW_PLAYER_UI_ENABLED = true
internal const val NEW_PLAYER_PIP_ENABLED = false
private const val PLAYER_NO_YELLOW_ENABLED = true
internal const val PLAYER_BOTTOM_ROW_LAYOUT_ENABLED = true
internal const val PLAYER_TOP_ROW_LAYOUT_ENABLED = true
internal const val PLAYER_ICON_ROW_LAYOUT_ENABLED = true
internal const val PLAYER_COMPACT_BOTTOM_ENABLED = true
internal const val PLAYER_PERCENT_ALIGNMENT_ENABLED = true

private data class MediaFile(
    val id: Long, val name: String, val uri: Uri, val folder: String, val duration: Long,
    val dateAdded: Long = 0L, val dateModified: Long = 0L, val sizeBytes: Long = 0L,
    val isNew: Boolean = false
)

private class PlayerSeekBar(
    context: Context,
    private val formatTime: (Long) -> String,
    private val onSeek: (Long) -> Unit,
    private val onInteraction: (Boolean) -> Unit,
    private val onLiveSeek: (Long) -> Unit,
    private val leftInsetRatio: Float? = null,
    private val rightInsetRatio: Float? = null
) : View(context) {
    private val density = resources.displayMetrics.density
    private val trackPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x77FFFFFF.toInt()
        strokeWidth = 3f * density
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private val bufferedPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x99FFFFFF.toInt()
        strokeWidth = 3f * density
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private val progressPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        strokeWidth = 3f * density
        strokeCap = android.graphics.Paint.Cap.ROUND
    }
    private val thumbPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = android.graphics.Paint.Style.FILL
    }
    private val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 11f * resources.displayMetrics.scaledDensity
    }
    private var durationMs = 0L
    private var positionMs = 0L
    private var bufferedMs = 0L
    private var dragging = false
    private var targetMs = 0L
    private val leftInset get() = leftInsetRatio?.let { width * it } ?: 58f * density
    private val rightInset get() = rightInsetRatio?.let { width * it } ?: 58f * density
    private val trackY get() = height - 18f * density
    private var previewBitmap: Bitmap? = null
    private val previewPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    private val previewBackgroundPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val previewBorderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0x99FFFFFF.toInt(); style = android.graphics.Paint.Style.STROKE; strokeWidth = density }

    fun setPreviewFrame(bitmap: Bitmap?) {
        val previous = previewBitmap
        previewBitmap = bitmap
        if (previous !== bitmap && previous?.isRecycled == false) previous.recycle()
        invalidate()
    }
    private fun trackWidth() = (width - leftInset - rightInset).coerceAtLeast(1f)
    private fun fraction(value: Long) = (value.toFloat() / durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    private fun positionFor(value: Long) = leftInset + trackWidth() * fraction(value)

    init {
        isClickable = true
        contentDescription = "Video progress"
        minimumHeight = (48f * density).toInt()
    }

    fun update(position: Long, duration: Long, buffered: Long) {
        durationMs = duration.takeIf { it > 0L } ?: 0L
        positionMs = position.coerceAtLeast(0L)
        bufferedMs = buffered.coerceAtLeast(0L)
        if (!dragging) targetMs = positionMs
        isEnabled = durationMs > 0L
        invalidate()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val left = leftInset
        val right = width - rightInset
        val y = trackY
        if (dragging) {
            val bitmap = previewBitmap?.takeUnless { it.isRecycled }
            if (bitmap != null) {
                val maxPreviewWidth = 112f * density
                val maxPreviewHeight = 63f * density
                val sourceRatio = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
                val previewWidth: Float
                val previewHeight: Float
                if (sourceRatio >= maxPreviewWidth / maxPreviewHeight) {
                    previewWidth = maxPreviewWidth
                    previewHeight = maxPreviewWidth / sourceRatio
                } else {
                    previewHeight = maxPreviewHeight
                    previewWidth = maxPreviewHeight * sourceRatio
                }
                val markerX = positionFor(targetMs)
                val previewLeft = (markerX - previewWidth / 2f).coerceIn(4f * density, (width - previewWidth - 4f * density).coerceAtLeast(4f * density))
                val previewTop = 2f * density
                val destination = RectF(previewLeft, previewTop, previewLeft + previewWidth, previewTop + previewHeight)
                canvas.drawRoundRect(destination, 7f * density, 7f * density, previewBackgroundPaint)
                val source = Rect(0, 0, bitmap.width, bitmap.height)
                canvas.drawBitmap(bitmap, source, destination, previewPaint)
                canvas.drawRoundRect(destination, 7f * density, 7f * density, previewBorderPaint)
            }
        }
        textPaint.textAlign = android.graphics.Paint.Align.LEFT
        canvas.drawText(formatTime(if (dragging) targetMs else positionMs), 0f, y + 4f * density, textPaint)
        textPaint.textAlign = android.graphics.Paint.Align.RIGHT
        canvas.drawText(formatTime(durationMs), width.toFloat(), y + 4f * density, textPaint)
        if (durationMs > 0L) {
            canvas.drawLine(left, y, right, y, trackPaint)
            if (bufferedMs > 0L) canvas.drawLine(left, y, positionFor(bufferedMs.coerceAtMost(durationMs)), y, bufferedPaint)
            val thumbX = positionFor(if (dragging) targetMs else positionMs)
            canvas.drawLine(left, y, thumbX, y, progressPaint)
            canvas.drawCircle(thumbX, y, 6f * density, thumbPaint)
        }
    }

    private fun updateTarget(x: Float) {
        if (durationMs <= 0L) return
        val ratio = ((x - leftInset) / trackWidth()).coerceIn(0f, 1f)
        val rawTarget = (durationMs * ratio).toLong()
        targetMs = if (ratio >= 0.999f) durationMs else
            (((rawTarget + SEEK_BAR_STEP_MS / 2L) / SEEK_BAR_STEP_MS) * SEEK_BAR_STEP_MS)
                .coerceAtMost(durationMs)
        invalidate()
        if (LIVE_SCRUBBING_ENABLED && dragging) {
            setPreviewFrame(null)
            try { onLiveSeek(targetMs) } catch (_: Exception) { }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (durationMs <= 0L) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                dragging = true
                onInteraction(true)
                updateTarget(event.x)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragging) updateTarget(event.x)
                return dragging
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    updateTarget(event.x)
                    onSeek(targetMs)
                    dragging = false
                    invalidate()
                    performClick()
                    onInteraction(false)
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) {
                    dragging = false
                    invalidate()
                    onInteraction(false)
                }
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

class MainActivity : AppCompatActivity() {
    private var isDark = true
    private var isGrid = true
    private var bg = 0xFF000000.toInt()
    private var panel = 0xFF121212.toInt()
    private var accent = 0xFFFFFFFF.toInt()
    private var text = 0xFFFFFFFF.toInt()
    private var muted = 0xFF888888.toInt()
    private var currentFolder: String? = null
    private var folderScrollView: ScrollView? = null
    private var originatingScrollY = 0
    private val folderScrollPositions = mutableMapOf<String, Int>()
    private var originatingFolder: String? = null
    private var originatingItems: List<MediaFile> = emptyList()
    private val sortOptions = listOf(
        "Name – A to Z", "Name – Z to A",
        "Date – New to Old", "Date – Old to New",
        "Size – Big to Small", "Size – Small to Big"
    )
    private var selectedSort = "Name – A to Z"

    private fun applyPalette() {
        if (!PLAYER_PALETTE_ENABLED) return
        bg = LiquidGlass.color(this, R.color.player_background)
        panel = LiquidGlass.color(this, R.color.player_surface)
        accent = LiquidGlass.color(this, R.color.player_accent)
        text = LiquidGlass.color(this, R.color.player_primary)
        muted = LiquidGlass.color(this, R.color.player_secondary)
    }
    private val files = mutableListOf<MediaFile>()
    private val queue = mutableListOf<MediaFile>()
    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var currentIndex = 0
    private var showingPlayer = false
    private lateinit var root: LinearLayout
    private lateinit var search: EditText
    private val mainHandler = Handler(Looper.getMainLooper())
    private val framePreviewExecutor = Executors.newSingleThreadExecutor()
    private val framePreviewRequest = AtomicLong(0L)
    private var framePreviewFuture: Future<*>? = null
    private var framePreviewThrottleRunnable: Runnable? = null
    private val playbackPositionSaveRunnable = object : Runnable {
        override fun run() {
            if (showingPlayer) {
                saveCurrentPlaybackPosition()
                mainHandler.postDelayed(this, 1_000L)
            }
        }
    }
    private var playerControls: View? = null
    private var playerSeekBar: PlayerSeekBar? = null
    private var seekBarUpdateRunnable: Runnable? = null
    private var playerTopBar: View? = null
    private var playerSeekIndicator: TextView? = null
    private var seekFeedbackHideRunnable: Runnable? = null
    private var playerTitleView: TextView? = null
    private var playPauseButton: ImageButton? = null
    private var controlsHideRunnable: Runnable? = null
    private var gestureMode = 0
    private var longPress2xRunnable: Runnable? = null
    private var longPress2xActive = false
    private var longPress2xPreviousParameters: androidx.media3.common.PlaybackParameters? = null
    private var longPress2xIndicator: TextView? = null
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragStartPosition = 0L
    private var dragTargetPosition = 0L
    private var initialBrightness = 1
    private var initialVolume = 0
    private var lastAudibleVolume = 0
    private var preferredAudioLanguage: String? = null
    private var playerMuteButton: ImageButton? = null
    private var repeatButton: ImageButton? = null
    private var seekWasPlaying = false
    private var lastLiveSeekAt = 0L
    private var videoZoomMatrix = Matrix()
    private var videoZoomScale = 1f
    private var videoPinching = false
    private var playerControlsLocked = false
    private var playerVideoFlipped = false
    private var videoTransformView: TextureView? = null
    private var zoomLabel: TextView? = null
    private var zoomLabelHideRunnable: Runnable? = null
    private var panLastX = 0f
    private var panLastY = 0f
    private var playerSpeedLabel: TextView? = null
    private var currentPlayerTitle = "Now playing"
    private var playerOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    private var rotationManuallySelected = false
    private var manualOrientationOverride: Int? = null
    private var lastDeviceOrientationDegrees: Int = OrientationEventListener.ORIENTATION_UNKNOWN
    private var manualOverrideBaselineDegrees: Int = OrientationEventListener.ORIENTATION_UNKNOWN
    private var deviceOrientationListener: OrientationEventListener? = null
    private var rotationButton: ImageButton? = null
    private var playerExpandedOptionsRow: View? = null
    private var playerOptionsScroll: HorizontalScrollView? = null
    private var playerToolbar: LinearLayout? = null
    private var playerControlFrame: FrameLayout? = null
    private var playerCenterControls: LinearLayout? = null
    private var playerExpandButton: ImageButton? = null
    private var playerOptionsPopup: PopupWindow? = null
    private var playerOptionsPopupAnchor: View? = null
    private var playerOptionsPopupWidth = 0
    private var playerOptionsPopupDesiredHeight = 0
    private var playerOptionsPopupAlignRight = false
    private var playerOptionsOpen = false
    private var replacingPlayerPopup = false
    private var suppressPlayerAnimations = false
    private val subtitleFilePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && SUBTITLE_FILE_ENABLED) applySubtitleFile(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReportManager.install(applicationContext)
        deviceOrientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val normalized = ((orientation % 360) + 360) % 360
                val baseline = manualOverrideBaselineDegrees
                if (showingPlayer && manualOrientationOverride != null &&
                    baseline != ORIENTATION_UNKNOWN && angularDistance(normalized, baseline) >= 45
                ) {
                    manualOrientationOverride = null
                    manualOverrideBaselineDegrees = ORIENTATION_UNKNOWN
                    rotationManuallySelected = false
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
                    playerOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                lastDeviceOrientationDegrees = normalized
            }
        }
        val prefs = getSharedPreferences("clean_player_preferences", MODE_PRIVATE)
        isDark = prefs.getBoolean("dark_theme", true)
        isGrid = prefs.getBoolean("grid_view", true)
        selectedSort = getSharedPreferences("clean_player_sort", MODE_PRIVATE)
            .getString("library_sort", "Name – A to Z") ?: "Name – A to Z"
        applyPalette()
        window.statusBarColor = bg
        window.navigationBarColor = bg
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        setContentView(root)
        if (hasMediaPermission()) loadLibrary() else requestMediaPermission()
        showHome()
        root.post { CrashReportManager.showIfPresent(this) }
    }

    private fun angularDistance(first: Int, second: Int): Int {
        val difference = kotlin.math.abs(first - second) % 360
        return minOf(difference, 360 - difference)
    }

    private fun readCurrentBrightnessPercent(): Int {
        val windowBrightness = window.attributes.screenBrightness
        val currentFraction = if (windowBrightness >= 0f && windowBrightness <= 1f) {
            windowBrightness
        } else {
            val systemBrightness = try {
                Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            } catch (_: Exception) {
                1
            }
            systemBrightness.coerceIn(0, 255) / 255f
        }
        return (currentFraction * 100f).roundToInt().coerceIn(1, 100)
    }

    override fun onStart() {
        super.onStart()
        deviceOrientationListener?.let { if (it.canDetectOrientation()) it.enable() }
    }

    override fun onPause() {
        cancelLongPress2x()
        player?.pause()
        saveCurrentPlaybackPosition()
        super.onPause()
    }

    override fun onStop() {
        cancelLongPress2x()
        saveCurrentFolderScrollPosition()
        saveCurrentPlaybackPosition()
        deviceOrientationListener?.disable()
        super.onStop()
    }

    private fun toggleManualPlayerOrientation() {
        if (!showingPlayer) return
        if (manualOrientationOverride != null) {
            manualOrientationOverride = null
            manualOverrideBaselineDegrees = OrientationEventListener.ORIENTATION_UNKNOWN
            rotationManuallySelected = false
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            playerOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            val target = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            manualOrientationOverride = target
            manualOverrideBaselineDegrees = lastDeviceOrientationDegrees
            rotationManuallySelected = true
            applyPlayerOrientation(target)
        }
    }

    private fun hasMediaPermission(): Boolean {
        val permissions = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
            else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        return permissions.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun requestMediaPermission() {
        val permissions = if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
            else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        ActivityCompat.requestPermissions(this, permissions, 41)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.isNotEmpty() && grantResults.any { it == PackageManager.PERMISSION_GRANTED }) {
                loadLibrary()
                showHome()
            } else {
                Toast.makeText(this, "Allow media access to show your folders and files.", Toast.LENGTH_LONG).show()
                showHome()
            }
        }
    }

    private fun loadLibrary() {
        files.clear()
        query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
    }

    private fun query(collection: Uri) {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DURATION, MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.DATE_ADDED, MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE
        )
        val newPrefs = getSharedPreferences("clean_player_new_videos", MODE_PRIVATE)
        val baselineKey = "baseline_epoch_seconds"
        val baseline = newPrefs.getLong(baselineKey, 0L)
        val nowSeconds = System.currentTimeMillis() / 1000L
        if (baseline == 0L) newPrefs.edit().putLong(baselineKey, nowSeconds).apply()
        try {
            contentResolver.query(collection, projection, null, null, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val durCol = c.getColumnIndex(MediaStore.MediaColumns.DURATION)
                val pathCol = c.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                val addedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val modifiedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: "Media"
                    val path = if (pathCol >= 0) c.getString(pathCol).orEmpty().trimEnd('/') else ""
                    val pathSegments = path.split('/').filter { it.isNotBlank() }
                    val isDriveContent = path.contains("com.google.android.apps.docs", ignoreCase = true) ||
                        pathSegments.any { it.equals("Drive", ignoreCase = true) || it.equals("Google Drive", ignoreCase = true) || it.equals("GoogleDrive", ignoreCase = true) }
                    if (isDriveContent) continue
                    val displayFolder = path.trim('/').ifBlank { "Internal storage" }
                    val uri = ContentUris.withAppendedId(collection, id)
                    val dateAdded = if (addedCol >= 0) c.getLong(addedCol) else 0L
                    val dateModified = if (modifiedCol >= 0) c.getLong(modifiedCol) else 0L
                    val sizeBytes = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                    val stableMediaKey = Uri.encode(uri.toString()) + "_" + dateAdded
                    val newKey = "new_" + stableMediaKey
                    val wasSeen = newPrefs.contains(newKey)
                    val isNewVideo = baseline > 0L && dateAdded > 0L && dateAdded >= baseline && !wasSeen
                    if (!wasSeen) newPrefs.edit().putBoolean(newKey, isNewVideo).apply()
                    val openedKey = "opened_" + stableMediaKey
                    val stillNew = newPrefs.getBoolean(newKey, false) && !newPrefs.getBoolean(openedKey, false)
                    files.add(MediaFile(
                        id, name, uri, displayFolder,
                        if (durCol >= 0) c.getLong(durCol) else 0L,
                        dateAdded, dateModified, sizeBytes, stillNew
                    ))
                }
            }
        } catch (_: Exception) { }
    }

    private fun showHome(filter: String = "") {
        saveCurrentFolderScrollPosition()
        saveCurrentPlaybackPosition()
        controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
        controlsHideRunnable = null
        showingPlayer = false
        currentFolder = null
        folderScrollView = null
        manualOrientationOverride = null
        manualOverrideBaselineDegrees = OrientationEventListener.ORIENTATION_UNKNOWN
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
        window.statusBarColor = bg
        window.navigationBarColor = bg
        root.removeAllViews()
        root.setPadding(0, 0, 0, 0)
        root.setBackgroundColor(bg)
        root.orientation = LinearLayout.VERTICAL
        applyScreenInsets(root)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(14))
            background = LiquidGlass.panel(this@MainActivity, 26)
            elevation = LiquidGlass.elevation(this@MainActivity)
            clipToOutline = true
        }
        val toolbar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        if (HOME_BRAND_LOGO_ENABLED) {
            try {
                val brandMark = ImageView(this).apply {
                    setImageResource(R.drawable.lg_play_arrow)
                    contentDescription = "Clean Player logo"
                    background = LiquidGlass.circular(this@MainActivity)
                    setPadding(dp(5), dp(5), dp(5), dp(5))
                    elevation = LiquidGlass.elevation(this@MainActivity)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                toolbar.addView(brandMark, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(9) })
            } catch (_: Exception) {
                // Branding is optional; keep the home screen usable if the asset cannot load.
            }
        }
        toolbar.addView(label("Clean Player", 24, text, true), LinearLayout.LayoutParams(0, -2, 1f))
        val sortButton = button("Sort", false)
        sortButton.contentDescription = "Sort video folders"
        toolbar.addView(sortButton, LinearLayout.LayoutParams(dp(58), dp(42)).apply { marginEnd = dp(7) })
        sortButton.setOnClickListener { showSortMenu("__library__", files.toList()) }
        val viewButton = button(if (isGrid) "Grid" else "List", false)
        viewButton.contentDescription = "Switch grid or list view"
        toolbar.addView(viewButton, LinearLayout.LayoutParams(dp(56), dp(42)).apply { marginEnd = dp(7) })
        viewButton.setOnClickListener { isGrid = !isGrid; getSharedPreferences("clean_player_preferences", MODE_PRIVATE).edit().putBoolean("grid_view", isGrid).apply(); showHome(search.text.toString()) }
        val themeButton = button(if (isDark) "Light" else "Dark", false)
        themeButton.contentDescription = "Switch light or dark theme"
        toolbar.addView(themeButton, LinearLayout.LayoutParams(dp(60), dp(42)))
        themeButton.setOnClickListener { isDark = !isDark; getSharedPreferences("clean_player_preferences", MODE_PRIVATE).edit().putBoolean("dark_theme", isDark).apply(); applyPalette(); showHome(search.text.toString()) }
        header.addView(toolbar)
        search = EditText(this).apply {
            hint = "Search videos or folders on this device"
            setSingleLine(true); textSize = 15f; setTextColor(this@MainActivity.text); setHintTextColor(muted)
            setPadding(dp(14), 0, dp(14), 0); background = LiquidGlass.panel(this@MainActivity)
            setText(filter)
        }
        val searchRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        searchRow.addView(search, LinearLayout.LayoutParams(-1, dp(50)))
        header.addView(searchRow, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(14) })
        root.addView(header, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(14), dp(10), dp(14), dp(8))
        })
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(30)) }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        populateHomeContent(content, filter)
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!showingPlayer) {
                    populateHomeContent(content, s.toString())
                }
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
    }

    private fun populateHomeContent(content: LinearLayout, filter: String) {
        content.removeAllViews()
        val q = filter.trim().lowercase(Locale.getDefault())
        val visible = files.filter { q.isBlank() || it.name.lowercase(Locale.getDefault()).contains(q) || it.folder.lowercase(Locale.getDefault()).contains(q) }
        val groups = sortFolderGroups(visible.groupBy { it.folder })
        content.addView(label("VIDEO FOLDERS", 12, muted, true))
        if (groups.isEmpty()) {
            val emptyTitle = if (files.isEmpty()) "Your library is waiting" else "No matching media"
            val emptyMessage = if (files.isEmpty()) "Allow media access to see your videos and audio here." else "Try another search term or clear your search."
            content.addView(glassEmptyState(emptyTitle, emptyMessage),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        } else {
            if (isGrid) {
                val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
                groups.forEach { (folder, items) ->
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(9), dp(12), dp(9), dp(12))
                        background = LiquidGlass.panel(this@MainActivity, 22)
                        elevation = LiquidGlass.elevation(this@MainActivity)
                        clipToOutline = true
                    }
                    val preview = folderThumbnail(items)
                    if (preview != null) card.addView(preview, LinearLayout.LayoutParams(-1, dp(94)))
                    else card.addView(mediaTypePlaceholder(), LinearLayout.LayoutParams(-1, dp(94)))
                    card.addView(label(folder.substringAfterLast('/'), 15, text, true).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    if (folderHasNewVideos(folder)) card.addView(newBadge())
                    card.addView(label("${items.size} videos", 12, muted, false).apply { gravity = Gravity.CENTER })
                    card.setOnClickListener { showFolder(folder, folderContents(folder)) }
                    val params = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); setMargins(dp(4), dp(4), dp(4), dp(4)) }
                    grid.addView(card, params)
                }
                content.addView(grid)
            } else {
                groups.forEach { (folder, items) ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        background = LiquidGlass.panel(this@MainActivity, 20)
                        elevation = LiquidGlass.elevation(this@MainActivity)
                        clipToOutline = true
                    }
                    val preview = folderThumbnail(items)
                    if (preview != null) row.addView(preview, LinearLayout.LayoutParams(dp(88), dp(66)).apply { marginEnd = dp(12) })
                    else row.addView(mediaTypePlaceholder(), LinearLayout.LayoutParams(dp(88), dp(66)))
                    val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    details.addView(label(folder.substringAfterLast('/'), 15, text, true))
                    if (folderHasNewVideos(folder)) details.addView(newBadge())
                    details.addView(label("${items.size} videos", 12, muted, false))
                    row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
                    row.setOnClickListener { showFolder(folder, folderContents(folder)) }
                    content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                }
            }
        }
    }

    private fun folderHasNewVideos(folder: String): Boolean =
        files.any { it.isNew && (it.folder == folder || it.folder.startsWith("$folder/")) }

    private fun newBadge(): TextView = label("NEW", 10, 0xFF111111.toInt(), true).apply {
        setPadding(dp(7), dp(3), dp(7), dp(3))
        background = GradientDrawable().apply {
            setColor(0xFFFFD54F.toInt())
            cornerRadius = dp(8).toFloat()
        }
    }

    private fun sortFolderGroups(groups: Map<String, List<MediaFile>>): List<Map.Entry<String, List<MediaFile>>> {
        val choice = getSharedPreferences("clean_player_sort", MODE_PRIVATE)
            .getString("library_sort", selectedSort) ?: selectedSort
        val entries = groups.entries.toList()
        return when (choice) {
            "Name – Z to A" -> entries.sortedByDescending { it.key.substringAfterLast('/').lowercase(Locale.ROOT) }
            "Date – New to Old" -> entries.sortedByDescending { entry -> entry.value.maxOfOrNull { it.dateAdded } ?: 0L }
            "Date – Old to New" -> entries.sortedBy { entry -> entry.value.minOfOrNull { it.dateAdded } ?: 0L }
            "Size – Big to Small" -> entries.sortedByDescending { entry -> entry.value.sumOf { it.sizeBytes } }
            "Size – Small to Big" -> entries.sortedBy { entry -> entry.value.sumOf { it.sizeBytes } }
            else -> entries.sortedBy { it.key.substringAfterLast('/').lowercase(Locale.ROOT) }
        }
    }

    private fun sortedItems(items: List<MediaFile>, folder: String): List<MediaFile> {
        val prefs = getSharedPreferences("clean_player_sort", MODE_PRIVATE)
        val librarySaved = prefs.getString("library_sort", "Name – A to Z") ?: "Name – A to Z"
        val libraryDefault = librarySaved.takeIf { it in sortOptions } ?: "Name – A to Z"
        val savedChoice = prefs.getString("folder_" + folder, libraryDefault) ?: libraryDefault
        val choice = savedChoice.takeIf { it in sortOptions } ?: libraryDefault
        if (savedChoice != choice) prefs.edit().putString("folder_" + folder, choice).apply()
        selectedSort = choice
        val comparator = when (choice) {
            "Name – Z to A" -> compareByDescending<MediaFile> { it.name.lowercase(Locale.ROOT) }
            "Date – New to Old" -> compareByDescending<MediaFile> { it.dateAdded }
            "Date – Old to New" -> compareBy<MediaFile> { it.dateAdded }
            "Size – Big to Small" -> compareByDescending<MediaFile> { it.sizeBytes }
            "Size – Small to Big" -> compareBy<MediaFile> { it.sizeBytes }
            else -> compareBy<MediaFile> { it.name.lowercase(Locale.ROOT) }
        }
        return items.sortedWith(comparator.thenBy { it.id })
    }

    private fun showSortMenu(folder: String, items: List<MediaFile>) {
        val prefs = getSharedPreferences("clean_player_sort", MODE_PRIVATE)
        val key = if (folder == "__library__") "library_sort" else "folder_" + folder
        val libraryDefault = prefs.getString("library_sort", "Name – A to Z")
            ?.takeIf { it in sortOptions } ?: "Name – A to Z"
        val savedCurrent = prefs.getString(key, libraryDefault) ?: libraryDefault
        val current = savedCurrent.takeIf { it in sortOptions } ?: libraryDefault
        val popup = PopupMenu(this, root.getChildAt(0))
        sortOptions.forEachIndexed { index, option ->
            popup.menu.add(0, index, index, (if (option == current) "✓ " else "") + option)
        }
        popup.setOnMenuItemClickListener { item ->
            val choice = sortOptions.getOrNull(item.itemId) ?: return@setOnMenuItemClickListener false
            selectedSort = choice
            if (folder == "__library__") {
                prefs.edit().putString("library_sort", choice).apply()
                showHome(search.text.toString())
            } else {
                prefs.edit().putString(key, choice).apply()
                showFolder(folder, folderContents(folder), folderScrollView?.scrollY ?: 0)
            }
            true
        }
        popup.show()
    }

    private fun folderContents(folder: String): List<MediaFile> =
        files.filter { it.folder == folder || it.folder.startsWith("$folder/") }

    private fun saveCurrentFolderScrollPosition() {
        val folder = currentFolder ?: return
        val scrollY = folderScrollView?.scrollY ?: return
        folderScrollPositions[folder] = scrollY
        getSharedPreferences("clean_player_browse_state", MODE_PRIVATE)
            .edit().putInt("scroll_" + Uri.encode(folder), scrollY).apply()
    }

    private fun returnToOriginatingFolder() {
        player?.pause()
        cancelSeekPreviewRequests()
        playerSeekBar = null
        val folder = originatingFolder
        if (folder != null) showFolder(folder, folderContents(folder), originatingScrollY) else showHome()
    }

    private fun navigateBackFromFolder(folder: String) {
        val parent = folder.substringBeforeLast('/', "")
        if (parent.isBlank() || files.none { it.folder == parent }) showHome()
        else showFolder(parent, folderContents(parent), folderScrollPositions[parent] ?: 0)
    }

    private fun showFolder(folder: String, items: List<MediaFile>, restoreScrollY: Int? = null) {
        val previousFolder = currentFolder
        if (previousFolder != null && previousFolder != folder) saveCurrentFolderScrollPosition()
        currentFolder = folder
        val directItems = items.filter { it.folder == folder }
        val sortedFolderItems = sortedItems(directItems, folder)
        val subfolderGroups = items.asSequence()
            .filter { it.folder.startsWith("$folder/") && it.folder.removePrefix("$folder/").isNotBlank() &&
                !it.folder.removePrefix("$folder/").contains('/') }
            .groupBy { it.folder.removePrefix("$folder/") }
            .toSortedMap(String.CASE_INSENSITIVE_ORDER)
        root.removeAllViews()
        root.setBackgroundColor(bg)
        applyScreenInsets(root)

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = LiquidGlass.panel(this@MainActivity, 26)
            elevation = LiquidGlass.elevation(this@MainActivity)
            clipToOutline = true
        }
        val back = ImageButton(this).apply {
            setImageResource(R.drawable.pl_ic_arrow_back)
            imageTintList = android.content.res.ColorStateList.valueOf(text)
            contentDescription = "Back to parent folder"
            background = LiquidGlass.controlButton(this@MainActivity)
            setPadding(dp(11), dp(11), dp(11), dp(11))
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        head.addView(back, LinearLayout.LayoutParams(dp(46), dp(44)).apply { marginEnd = dp(10) })
        back.setOnClickListener { navigateBackFromFolder(folder) }
        val titleBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBlock.addView(label(folder.substringAfterLast('/'), 18, text, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        titleBlock.addView(label("${items.size} videos", 12, muted, false))
        head.addView(titleBlock, LinearLayout.LayoutParams(0, -2, 1f))
        val viewButton = button(if (isGrid) "Grid" else "List", false).apply {
            background = LiquidGlass.button(this@MainActivity, false)
            setTextColor(this@MainActivity.text)
        }
        viewButton.contentDescription = "Switch folder grid or list view"
        head.addView(viewButton, LinearLayout.LayoutParams(dp(60), dp(42)).apply { marginEnd = dp(6) })
        val sortButton = button("Sort", false)
        sortButton.contentDescription = "Sort videos"
        head.addView(sortButton, LinearLayout.LayoutParams(dp(58), dp(42)))
        sortButton.setOnClickListener { showSortMenu(folder, sortedFolderItems) }
        viewButton.setOnClickListener {
            val previousScroll = folderScrollView?.scrollY ?: 0
            isGrid = !isGrid
            getSharedPreferences("clean_player_preferences", MODE_PRIVATE)
                .edit().putBoolean("grid_view", isGrid).apply()
            showFolder(folder, items, previousScroll)
        }
        root.addView(head, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(14), dp(10), dp(14), dp(10))
        })

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(24))
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        folderScrollView = scroll
        val savedScrollY = restoreScrollY ?: getSharedPreferences("clean_player_browse_state", MODE_PRIVATE)
            .getInt("scroll_" + Uri.encode(folder), 0)
        if (savedScrollY > 0) scroll.post { scroll.scrollTo(0, savedScrollY) }

        if (subfolderGroups.isEmpty() && sortedFolderItems.isEmpty()) {
            content.addView(glassEmptyState("This folder is empty", "There are no playable videos in this folder."),
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
            return
        }

        if (subfolderGroups.isNotEmpty()) {
            content.addView(label("FOLDERS", 12, muted, true))
            if (isGrid) {
                val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
                subfolderGroups.forEach { (childName, childItems) ->
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(9), dp(12), dp(9), dp(12))
                        background = LiquidGlass.panel(this@MainActivity, 22)
                        elevation = LiquidGlass.elevation(this@MainActivity)
                        clipToOutline = true
                    }
                    val preview = folderThumbnail(childItems)
                    if (preview != null) card.addView(preview, LinearLayout.LayoutParams(-1, dp(94)))
                    else card.addView(mediaTypePlaceholder(), LinearLayout.LayoutParams(-1, dp(94)))
                    val childFolder = "$folder/$childName"
                    card.addView(label(childName, 15, text, true).apply { gravity = Gravity.CENTER; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
                    if (folderHasNewVideos(childFolder)) card.addView(newBadge())
                    card.addView(label("${childItems.size} videos", 12, muted, false).apply { gravity = Gravity.CENTER })
                    card.setOnClickListener { showFolder(childFolder, folderContents(childFolder)) }
                    val params = GridLayout.LayoutParams().apply {
                        width = 0
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    }
                    grid.addView(card, params)
                }
                content.addView(grid)
            } else {
                subfolderGroups.forEach { (childName, childItems) ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(10), dp(9), dp(10), dp(9))
                        background = LiquidGlass.panel(this@MainActivity, 20)
                        elevation = LiquidGlass.elevation(this@MainActivity)
                        clipToOutline = true
                    }
                    val preview = folderThumbnail(childItems)
                    if (preview != null) row.addView(preview, LinearLayout.LayoutParams(dp(88), dp(66)).apply { marginEnd = dp(12) })
                    else row.addView(mediaTypePlaceholder(), LinearLayout.LayoutParams(dp(88), dp(66)))
                    val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    val childFolder = "$folder/$childName"
                    details.addView(label(childName, 15, text, true))
                    if (folderHasNewVideos(childFolder)) details.addView(newBadge())
                    details.addView(label("${childItems.size} videos", 12, muted, false))
                    row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
                    row.setOnClickListener { showFolder(childFolder, folderContents(childFolder)) }
                    content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                }
            }
        }

        if (sortedFolderItems.isNotEmpty()) {
            content.addView(label("VIDEOS", 12, muted, true).apply {
                setPadding(0, dp(if (subfolderGroups.isEmpty()) 0 else 12), 0, dp(4))
            })
            if (isGrid) {
                val grid = GridLayout(this).apply { columnCount = 2; useDefaultMargins = false }
                sortedFolderItems.forEachIndexed { index, file ->
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(9), dp(9), dp(9), dp(11))
                        background = LiquidGlass.panel(this@MainActivity, 24)
                        elevation = LiquidGlass.elevation(this@MainActivity)
                        clipToOutline = true
                    }
                    val preview = mediaThumbnail(file)
                    if (preview != null) card.addView(preview, LinearLayout.LayoutParams(-1, dp(124)))
                    else card.addView(mediaTypePlaceholder(), LinearLayout.LayoutParams(-1, dp(124)))
                    if (file.isNew) card.addView(label("NEW", 10, 0xFF111111.toInt(), true).apply {
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        background = GradientDrawable().apply { setColor(0xFFFFD54F.toInt()); cornerRadius = dp(8).toFloat() }
                    }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
                    card.addView(label(file.name, 14, text, true).apply {
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setPadding(dp(2), dp(7), dp(2), 0)
                    })
                    card.addView(label(formatDuration(file.duration), 12, muted, true).apply {
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        background = LiquidGlass.button(this@MainActivity, false)
                    }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(5) })
                    card.setOnClickListener { playItems(sortedFolderItems, index) }
                    val params = GridLayout.LayoutParams().apply {
                        width = 0
                        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                        setMargins(dp(4), dp(4), dp(4), dp(4))
                    }
                    grid.addView(card, params)
                }
                content.addView(grid)
            } else {
                sortedFolderItems.forEachIndexed { index, file ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(11), dp(10), dp(11), dp(10))
                        background = LiquidGlass.panel(this@MainActivity, 22)
                        elevation = LiquidGlass.elevation(this@MainActivity)
                        clipToOutline = true
                    }
                    val preview = mediaThumbnail(file)
                    if (preview != null) row.addView(preview, LinearLayout.LayoutParams(dp(104), dp(68)).apply { marginEnd = dp(12) })
                    else row.addView(mediaTypePlaceholder(), LinearLayout.LayoutParams(dp(104), dp(68)))
                    val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    if (file.isNew) details.addView(label("NEW", 10, 0xFF111111.toInt(), true).apply {
                        setPadding(dp(7), dp(3), dp(7), dp(3))
                        background = GradientDrawable().apply { setColor(0xFFFFD54F.toInt()); cornerRadius = dp(8).toFloat() }
                    }, LinearLayout.LayoutParams(-2, -2))
                    details.addView(label(file.name, 15, text, true).apply {
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    })
                    details.addView(label(formatDuration(file.duration), 12, muted, true).apply {
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        background = LiquidGlass.button(this@MainActivity, false)
                    }, LinearLayout.LayoutParams(-2, -2))
                    row.addView(details, LinearLayout.LayoutParams(0, -2, 1f))
                    content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
                    row.setOnClickListener { playItems(sortedFolderItems, index) }
                }
            }
        }
    }

    private fun glassEmptyState(title: String, message: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(28), dp(22), dp(28))
            background = LiquidGlass.panel(this@MainActivity, 26)
            elevation = LiquidGlass.elevation(this@MainActivity)
            val symbol = ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.pl_ic_play_arrow)
                imageTintList = android.content.res.ColorStateList.valueOf(text)
                contentDescription = "Video library"
                scaleType = ImageView.ScaleType.CENTER_INSIDE
            }
            addView(symbol, LinearLayout.LayoutParams(dp(42), dp(42)).apply { bottomMargin = dp(13) })
            addView(label(title, 17, text, true).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            addView(label(message, 13, muted, false).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                maxLines = 3
                setPadding(0, dp(7), 0, 0)
            })
        }

    private fun mediaTypePlaceholder(): FrameLayout = FrameLayout(this).apply {
        background = LiquidGlass.thumbnail(this@MainActivity, 18)
        val symbol = ImageView(this@MainActivity).apply {
            setImageResource(R.drawable.pl_ic_play_arrow)
            imageTintList = android.content.res.ColorStateList.valueOf(text)
            contentDescription = "Video"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
        addView(symbol, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER))
    }

    private fun folderThumbnail(items: List<MediaFile>): ImageView? {
        val firstVideo = items.firstOrNull() ?: return null
        return mediaThumbnail(firstVideo)
    }

    private fun mediaThumbnail(file: MediaFile): ImageView? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val bitmap: Bitmap = contentResolver.loadThumbnail(file.uri, Size(dp(220), dp(140)), null)
            ImageView(this).apply {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = LiquidGlass.thumbnail(this@MainActivity, 16)
                clipToOutline = true
                contentDescription = "Media thumbnail for ${file.name}"
            }
        } catch (_: Exception) { null }
    }

    private fun cancelSeekPreviewRequests(clearBitmap: Boolean = true) {
        framePreviewRequest.incrementAndGet()
        framePreviewFuture?.cancel(true)
        framePreviewFuture = null
        framePreviewThrottleRunnable?.let { mainHandler.removeCallbacks(it) }
        framePreviewThrottleRunnable = null
        if (clearBitmap) playerSeekBar?.setPreviewFrame(null)
    }

    private fun requestSeekPreviewFrame(positionMs: Long) {
        val requestId = framePreviewRequest.incrementAndGet()
        framePreviewFuture?.cancel(true)
        framePreviewThrottleRunnable?.let { mainHandler.removeCallbacks(it) }

        val now = SystemClock.elapsedRealtime()
        val delayMs = if (lastLiveSeekAt == 0L) 0L else (200L - (now - lastLiveSeekAt)).coerceAtLeast(0L)
        val request = Runnable {
            framePreviewThrottleRunnable = null
            if (requestId != framePreviewRequest.get()) return@Runnable
            lastLiveSeekAt = SystemClock.elapsedRealtime()
            val activeIndex = player?.currentMediaItemIndex?.takeIf { it >= 0 } ?: currentIndex
            val file = queue.getOrNull(activeIndex) ?: return@Runnable
            try {
                framePreviewFuture = framePreviewExecutor.submit {
                    val retriever = MediaMetadataRetriever()
                    var frame: Bitmap? = null
                    try {
                        retriever.setDataSource(this@MainActivity, file.uri)
                        frame = retriever.getFrameAtTime(
                            positionMs.coerceAtLeast(0L) * 1_000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        )
                    } catch (_: Exception) {
                        // Frame extraction is best-effort; playback and seeking remain available.
                    } finally {
                        try { retriever.release() } catch (_: Exception) { }
                    }
                    val result = frame
                    if (requestId == framePreviewRequest.get() && result != null) {
                        mainHandler.post {
                            if (requestId == framePreviewRequest.get() && showingPlayer) playerSeekBar?.setPreviewFrame(result)
                            else if (!result.isRecycled) result.recycle()
                        }
                    } else if (result != null && !result.isRecycled) result.recycle()
                }
            } catch (_: Exception) { }
        }
        framePreviewThrottleRunnable = request
        if (delayMs > 0L) mainHandler.postDelayed(request, delayMs) else request.run()
    }

    private fun markCurrentVideoAsPlayed() {
        val activeIndex = player?.currentMediaItemIndex?.takeIf { it >= 0 } ?: currentIndex
        val opened = queue.getOrNull(activeIndex) ?: return
        getSharedPreferences("clean_player_new_videos", MODE_PRIVATE)
            .edit().putBoolean("opened_" + Uri.encode(opened.uri.toString()) + "_" + opened.dateAdded, true).apply()
        for (fileIndex in files.indices) {
            if (files[fileIndex].uri == opened.uri) files[fileIndex] = files[fileIndex].copy(isNew = false)
        }
    }

    private fun playbackPositionKey(file: MediaFile): String =
        "position_${Uri.encode(file.uri.toString())}"

    private fun playbackPositionIsNearEnd(positionMs: Long, durationMs: Long): Boolean {
        if (durationMs <= 0L) return false
        val completionWindow = minOf(5_000L, (durationMs / 20L).coerceAtLeast(1L))
        return positionMs >= durationMs - completionWindow
    }

    private fun savedPlaybackPosition(file: MediaFile): Long? {
        val prefs = getSharedPreferences("clean_player_playback_positions", MODE_PRIVATE)
        val key = playbackPositionKey(file)
        if (!prefs.contains(key)) return null
        val saved = prefs.getLong(key, 0L).coerceAtLeast(0L)
        if (playbackPositionIsNearEnd(saved, file.duration)) {
            prefs.edit().remove(key).apply()
            return null
        }
        return saved
    }

    private fun saveCurrentPlaybackPosition() {
        val exo = player ?: return
        val file = queue.getOrNull(exo.currentMediaItemIndex) ?: return
        val position = try { exo.currentPosition.coerceAtLeast(0L) } catch (_: Exception) { return }
        val duration = try { exo.duration.takeIf { it > 0L } ?: file.duration } catch (_: Exception) { file.duration }
        if (position == 0L && exo.playWhenReady && exo.playbackState != Player.STATE_ENDED) return
        val prefs = getSharedPreferences("clean_player_playback_positions", MODE_PRIVATE)
        val editor = prefs.edit()
        if (exo.playbackState == Player.STATE_ENDED || playbackPositionIsNearEnd(position, duration)) {
            editor.remove(playbackPositionKey(file))
        } else {
            editor.putLong(playbackPositionKey(file), position)
        }
        editor.apply()
    }

    private fun playItems(items: List<MediaFile>, index: Int) {
        saveCurrentPlaybackPosition()
        originatingFolder = currentFolder
        originatingScrollY = folderScrollView?.scrollY ?: 0
        saveCurrentFolderScrollPosition()
        val browseItems = currentFolder?.let { folderContents(it) } ?: files.toList()
        originatingItems = browseItems.toList()
        mainHandler.removeCallbacks(playbackPositionSaveRunnable)
        queue.clear(); queue.addAll(items); currentIndex = index
        currentPlayerTitle = queue.getOrNull(index)?.name ?: "Now playing"
        rotationManuallySelected = false
        playerOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val exo = buildPlayerSafely()
        player?.release(); player = exo
        try { if (SPEED_LABEL_LIVE_ENABLED) playerSpeedLabel?.text = "1X"; exo.setPlaybackParameters(androidx.media3.common.PlaybackParameters(1f)) } catch (_: Exception) { }
        val initialFile = queue.getOrNull(index)
        val restoredPosition = initialFile?.let { savedPlaybackPosition(it) }
        exo.setMediaItems(queue.map { MediaItem.fromUri(it.uri) }, index, restoredPosition ?: 0L)
        exo.prepare()
        exo.playWhenReady = restoredPosition == null
        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentIndex = exo.currentMediaItemIndex
                if (exo.isPlaying) markCurrentVideoAsPlayed()
                currentPlayerTitle = queue.getOrNull(currentIndex)?.name ?: currentPlayerTitle
                playerExpandedOptionsRow?.visibility = View.GONE
                playerExpandButton?.rotation = 0f
                playerExpandButton?.contentDescription = "Expand playback options"
                playerOptionsScroll?.smoothScrollTo(0, 0)
                resetVideoZoom()
                applySavedAspectRatio()
                updatePlayerTitle()
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) markCurrentVideoAsPlayed()
                updatePlayerTitle()
            }
            override fun onTracksChanged(tracks: Tracks) {
                if (SUBTITLE_FILE_ENABLED) selectExternalSubtitleTrack(exo)
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (REPLAY_AT_END_ENABLED && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                    handlePlaybackEnded(exo)
                }
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (REPLAY_AT_END_ENABLED && playbackState == Player.STATE_ENDED) handlePlaybackEnded(exo)
            }
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                applyVideoDefaultOrientation(videoSize)
            }
        })
        showPlayer()
        mainHandler.postDelayed(playbackPositionSaveRunnable, 1_000L)
    }

    private fun showPlayer() {
        showingPlayer = true
        manualOrientationOverride = null
        manualOverrideBaselineDegrees = OrientationEventListener.ORIENTATION_UNKNOWN
        rotationManuallySelected = false
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        playerOrientation = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyImmersiveMode()
        root.removeAllViews()
        root.setPadding(0, 0, 0, 0)
        root.setBackgroundColor(bg)

        val pv = (if (PINCH_ZOOM_ENABLED) {
            LayoutInflater.from(this).inflate(R.layout.player_view_texture, root, false) as PlayerView
        } else PlayerView(this)).apply {
            useController = false
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            player = this@MainActivity.player
            setBackgroundColor(bg)
            keepScreenOn = true
        }
        playerView = pv
        videoTransformView = if (PINCH_ZOOM_ENABLED) pv.videoSurfaceView as? TextureView else null
        videoTransformView?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            try { if (ASPECT_RATIO_V21_ENABLED && isOriginalAspectRatioSelected()) applyOriginalPixelScale() } catch (_: Exception) { }
        }
        pv.clipChildren = false
        pv.clipToPadding = false
        resetVideoZoom()
        applySavedAspectRatio()
        if (SUBTITLE_SIZE_ENABLED) {
            try {
                val savedSize = getSharedPreferences("clean_player_subtitles", MODE_PRIVATE).getString("text_size", "Medium") ?: "Medium"
                applySubtitleTextSize(savedSize, false)
            } catch (_: Exception) { }
        }
        root.addView(pv, LinearLayout.LayoutParams(-1, -1))

        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                togglePlayerControls()
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                val direction = if (e.x < pv.width / 2f) -10_000L else 10_000L
                seekBy(direction)
                showSeekFeedback(if (direction < 0) "−10 sec" else "+10 sec")
                return true
            }
        })
        val scaleDetector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                if (!PINCH_ZOOM_ENABLED || playerOptionsOpen) return false
                videoPinching = true
                gestureMode = 3
                return true
            }
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (!PINCH_ZOOM_ENABLED || playerOptionsOpen) return false
                try {
                    val texture = videoTransformView ?: return false
                    val nextScale = (videoZoomScale * detector.scaleFactor).coerceIn(0.25f, 4f)
                    val factor = nextScale / videoZoomScale
                    videoZoomMatrix.postScale(factor, factor, detector.focusX, detector.focusY)
                    videoZoomScale = nextScale
                    applyVideoZoomTransform()
                    showVideoZoomLabel()
                    return true
                } catch (_: Exception) { return false }
            }
        })
        val gestureSurface = View(this).apply {
            isClickable = true
            setOnTouchListener { view, event ->
                try {
                try {
                    if (PINCH_ZOOM_ENABLED) scaleDetector.onTouchEvent(event)
                } catch (_: Exception) { }
                if (playerControlsLocked || playerOptionsOpen) {
                    cancelLongPress2x()
                    return@setOnTouchListener true
                }
                if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN || event.pointerCount >= 2) {
                    cancelLongPress2x()
                    videoPinching = true
                    gestureMode = 3
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    return@setOnTouchListener true
                }
                if (videoPinching) {
                    if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                        videoPinching = false
                        gestureMode = 0
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                        scheduleZoomLabelHide()
                    }
                    return@setOnTouchListener true
                }
                if (!(videoZoomScale > 1f && gestureMode == 4)) gestureDetector.onTouchEvent(event)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        dragStartX = event.x
                        dragStartY = event.y
                        panLastX = event.x
                        panLastY = event.y
                        initialBrightness = readCurrentBrightnessPercent()
                        dragStartPosition = player?.currentPosition ?: 0L
                        dragTargetPosition = dragStartPosition
                        gestureMode = 0
                        if (LONG_PRESS_2X_V21_ENABLED) scheduleLongPress2x()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.x - dragStartX
                        val dy = event.y - dragStartY
                        if (kotlin.math.abs(dx) > android.view.ViewConfiguration.get(this@MainActivity).scaledTouchSlop || kotlin.math.abs(dy) > android.view.ViewConfiguration.get(this@MainActivity).scaledTouchSlop) cancelLongPress2x()
                        if (gestureMode == 0 && videoZoomScale > 1f &&
                            (kotlin.math.abs(dx) > dp(6) || kotlin.math.abs(dy) > dp(6))) {
                            gestureMode = 4
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        if (gestureMode == 0 && (kotlin.math.abs(dx) > dp(12) || kotlin.math.abs(dy) > dp(12))) {
                            gestureMode = if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) 1 else 2
                            if (gestureMode == 1) {
                                dragStartPosition = player?.currentPosition ?: 0L
                            } else {
                                val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                initialVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                            }
                        }
                        if (gestureMode == 4) {
                            videoZoomMatrix.postTranslate(event.x - panLastX, event.y - panLastY)
                            panLastX = event.x
                            panLastY = event.y
                            applyVideoZoomTransform()
                            showVideoZoomLabel()
                        } else if (gestureMode == 1) {
                            val delta = (dx / pv.width.coerceAtLeast(1).toFloat() * 60_000L).toLong()
                            val duration = player?.duration?.takeIf { it > 0 } ?: Long.MAX_VALUE
                            dragTargetPosition = (dragStartPosition + delta).coerceIn(0L, duration)
                            val seconds = delta / 1000L
                            playerSeekIndicator?.text = "${formatDuration(dragTargetPosition)}   ${if (seconds >= 0) "+" else ""}${seconds}s"
                            playerSeekIndicator?.textSize = 14f
                            playerSeekIndicator?.visibility = View.VISIBLE
                        } else if (gestureMode == 2) {
                            val fraction = (-dy / pv.height.coerceAtLeast(1).toFloat()).coerceIn(-1f, 1f)
                            if (dragStartX < pv.width / 2f) {
                                val brightnessPercent = (initialBrightness + (fraction * 100f).roundToInt()).coerceIn(1, 100)
                                window.attributes = window.attributes.apply { screenBrightness = brightnessPercent / 100f }
                                playerSeekIndicator?.text = "Brightness $brightnessPercent%"
                            } else {
                                val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val volume = (initialVolume + (fraction * maxVolume).toInt()).coerceIn(0, maxVolume)
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0)
                                if (volume > 0) lastAudibleVolume = volume
                                playerMuteButton?.setImageResource(if (NEW_PLAYER_UI_ENABLED) { if (volume == 0) R.drawable.pl_ic_volume_off else R.drawable.pl_ic_volume_up } else { if (volume == 0) R.drawable.ic_player_mute else R.drawable.ic_player_volume })
                                playerMuteButton?.contentDescription = if (volume == 0) "Unmute audio" else "Mute audio"
                                if (VOLUME_PERCENT_INDICATOR_ENABLED) {
                                    val volumePercent = if (maxVolume > 0) (volume * 100f / maxVolume).toInt() else 0
                                    playerSeekIndicator?.text = "Volume $volumePercent%"
                                } else {
                                    playerSeekIndicator?.text = "Volume $volume / $maxVolume"
                                }
                            }
                            playerSeekIndicator?.visibility = View.VISIBLE
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        cancelLongPress2x()
                        if (gestureMode == 1 && event.actionMasked == MotionEvent.ACTION_UP) {
                            val finalDelta = ((event.x - dragStartX) / pv.width.coerceAtLeast(1).toFloat() * 60_000L).toLong()
                            val duration = player?.duration?.takeIf { it > 0 } ?: Long.MAX_VALUE
                            dragTargetPosition = (dragStartPosition + finalDelta).coerceIn(0L, duration)
                            player?.let { exo ->
                                exo.setSeekParameters(SeekParameters.EXACT)
                                exo.seekTo(dragTargetPosition)
                            }
                            showSeekFeedback(formatPlayerTime(dragTargetPosition))
                        } else if (gestureMode == 2) {
                            hideSeekFeedback()
                        } else if (gestureMode == 4) {
                            scheduleZoomLabelHide()
                        }
                        if (gestureMode != 1) playerSeekIndicator?.textSize = 14f
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                        gestureMode = 0
                    }
                }
                true
                } catch (_: Exception) {
                    cancelLongPress2x()
                    gestureMode = 0
                    videoPinching = false
                    true
                }
            }
        }
        pv.addView(gestureSurface, FrameLayout.LayoutParams(-1, -1))

        if (NEW_PLAYER_UI_ENABLED) {
            try {
                buildNewPlayerUi(pv)
                return
            } catch (_: Exception) {
                // The isolated v3 overlay must never interrupt playback; remove partial views and fall back.
                playerTopBar?.let { pv.removeView(it) }
                playerControls?.let { pv.removeView(it) }
                playerTopBar = null
                playerControls = null
                playerSeekBar = null
                // Never attach legacy controls if the isolated overlay cannot be built.
                return
            }
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            background = if (PLAYER_FULLSCREEN_OVERLAY_ENABLED) {
                GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0xE6000000.toInt(), 0x00000000)
                )
            } else {
                android.graphics.drawable.ColorDrawable(LiquidGlass.color(this@MainActivity, R.color.player_overlay))
            }
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(8), dp(6), dp(8), dp(2))
        }
        val close = playerOverlayButton(R.drawable.ic_player_back)
        toolbar.addView(close, LinearLayout.LayoutParams(dp(48), dp(48)))
        close.setOnClickListener { returnToOriginatingFolder() }
        val now = label(currentPlayerTitle, 15, text, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        playerTitleView = now
        toolbar.addView(now, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(toolbar, LinearLayout.LayoutParams(-1, -2))
        playerToolbar = toolbar

        val quickOptions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(8), 0, dp(8), 0)
            clipChildren = false
            clipToPadding = false
        }
        val audioTrack = playerOverlayButton(R.drawable.ic_player_audio).apply {
            contentDescription = "Select audio track"
            setOnClickListener { showAudioTrackMenu(this); showPlayerControls() }
        }
        val subtitleTrack = playerOverlayButton(R.drawable.ic_player_subtitles).apply {
            contentDescription = "Select subtitles"
            setOnClickListener { showSubtitleTrackMenu(this); showPlayerControls() }
        }
        val aspect = playerOverlayButton(R.drawable.ic_player_aspect).apply {
            contentDescription = "Aspect ratio"
            setOnClickListener { showAspectRatioMenu(this); showPlayerControls() }
        }
        val mute = if (MUTE_BUTTON_ENABLED) {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (currentVolume > 0) lastAudibleVolume = currentVolume
            playerOverlayButton(if (currentVolume == 0) R.drawable.ic_player_mute else R.drawable.ic_player_volume).apply {
                contentDescription = if (currentVolume == 0) "Unmute audio" else "Mute audio"
                setOnClickListener {
                    try {
                        val manager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                        val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        if (current > 0) {
                            lastAudibleVolume = current
                            manager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                        } else {
                            val restore = lastAudibleVolume.takeIf { it > 0 } ?: (maximum / 2).coerceAtLeast(1)
                            manager.setStreamVolume(AudioManager.STREAM_MUSIC, restore.coerceAtMost(maximum), 0)
                        }
                        val muted = manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                        setImageResource(if (muted) R.drawable.ic_player_mute else R.drawable.ic_player_volume)
                        contentDescription = if (muted) "Unmute audio" else "Mute audio"
                        showPlayerControls()
                        scheduleControlsHide()
                    } catch (_: Exception) { }
                }
            }
        } else null
        playerMuteButton = mute
        val rotate = playerOverlayButton(R.drawable.ic_player_rotate).apply {
            contentDescription = "Rotate screen"
            setOnClickListener {
                try {
                    toggleManualPlayerOrientation()
                    showPlayerControls()
                    scheduleControlsHide()
                } catch (_: Exception) { }
            }
        }
        rotationButton = rotate

        val expandedOptions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            visibility = View.GONE
            alpha = 1f
        }
        val speed = label("1X", 14, text, true).apply {
            gravity = Gravity.CENTER
            minWidth = dp(48)
            contentDescription = "Playback speed"
            isClickable = true
            isFocusable = true
            setPadding(dp(12), 0, dp(12), 0)
            setOnClickListener { showPlaybackSpeedMenu(this) }
        }
        playerSpeedLabel = speed
        expandedOptions.addView(speed, LinearLayout.LayoutParams(dp(54), dp(48)))
        val optionsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipChildren = false
            clipToPadding = false
            setPadding(0, 0, 0, 0)
        }
        val expand = playerOverlayButton(R.drawable.ic_player_chevron).apply {
            contentDescription = "Expand playback options"
            setOnClickListener {
                try {
                    if (!PLAYER_TOP_OPTIONS_LAYOUT_ENABLED || !PLAYER_INLINE_OPTIONS_ENABLED) return@setOnClickListener
                    val expanded = expandedOptions.visibility != View.VISIBLE
                    if (expanded) {
                        expandedOptions.alpha = 0f
                        expandedOptions.visibility = View.VISIBLE
                        if (PLAYER_SMOOTH_UI_ENABLED && !suppressPlayerAnimations) {
                            expandedOptions.animate().alpha(1f).setDuration(150L).start()
                        } else expandedOptions.alpha = 1f
                    } else {
                        expandedOptions.visibility = View.GONE
                    }
                    rotation = if (expanded) 180f else 0f
                    contentDescription = if (expanded) "Collapse playback options" else "Expand playback options"
                    optionsScroll.post {
                        if (expanded) optionsScroll.fullScroll(View.FOCUS_RIGHT)
                        else optionsScroll.smoothScrollTo(0, 0)
                    }
                    showPlayerControls()
                    scheduleControlsHide()
                } catch (_: Exception) { }
            }
        }
        listOf(audioTrack, subtitleTrack, aspect, mute).forEach { button ->
            if (button != null) quickOptions.addView(button, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        if (PLAYER_TOP_OPTIONS_LAYOUT_ENABLED && PLAYER_INLINE_OPTIONS_ENABLED) {
            quickOptions.addView(expandedOptions, LinearLayout.LayoutParams(-2, dp(48)))
        }
        quickOptions.addView(expand, LinearLayout.LayoutParams(dp(48), dp(48)))
        optionsScroll.addView(quickOptions, ViewGroup.LayoutParams(-2, dp(48)))
        playerOptionsScroll = optionsScroll
        top.addView(optionsScroll, LinearLayout.LayoutParams(-1, dp(48)))
        playerExpandedOptionsRow = expandedOptions
        playerExpandButton = expand
        playerTopBar = top
        pv.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))

        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00000000, 0xBF000000.toInt())
            )
        }
        val seekBar = PlayerSeekBar(
            this,
            { millis -> formatPlayerTime(millis) },
            { target ->
                try {
                    val exo = player ?: return@PlayerSeekBar
                    exo.setSeekParameters(SeekParameters.EXACT)
                    exo.seekTo(target)
                } catch (_: Exception) { }
            },
            { interacting ->
                try {
                    val exo = player
                    if (interacting) {
                        cancelSeekPreviewRequests()
                        controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
                        seekWasPlaying = exo?.playWhenReady == true
                        exo?.pause()
                        if (LIVE_SCRUBBING_ENABLED) exo?.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        showPlayerControls()
                    } else {
                        cancelSeekPreviewRequests()
                        if (LIVE_SCRUBBING_ENABLED) exo?.setSeekParameters(SeekParameters.EXACT)
                        if (seekWasPlaying) exo?.play()
                        seekWasPlaying = false
                        scheduleControlsHide()
                    }
                } catch (_: Exception) { }
            },
            { target ->
                try {
                    val exo = player ?: return@PlayerSeekBar
                    val uri = exo.currentMediaItem?.localConfiguration?.uri
                    val online = uri?.scheme.equals("http", true) || uri?.scheme.equals("https", true)
                    if (!online) requestSeekPreviewFrame(target)
                } catch (_: Exception) { }
            }
        )
        playerSeekBar = seekBar
        bottomPanel.addView(seekBar, LinearLayout.LayoutParams(-1, dp(52)))

        val controls = FrameLayout(this).apply {
            setPadding(dp(8), dp(7), dp(8), dp(12))
        }
        val prev = playerOverlayButton(R.drawable.ic_player_previous)
        val back = playerOverlayButton(R.drawable.ic_player_rewind)
        val toggle = playerOverlayButton(if (player?.isPlaying == true) R.drawable.ic_player_pause else R.drawable.ic_player_play)
        val forward = playerOverlayButton(R.drawable.ic_player_forward)
        val next = playerOverlayButton(R.drawable.ic_player_next)
        playPauseButton = toggle
        val centerControls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        listOf(prev, back, toggle, forward, next).forEach { control ->
            val mainButton = control === toggle
            centerControls.addView(control, LinearLayout.LayoutParams(dp(if (mainButton) 56 else 48), dp(if (mainButton) 56 else 48)).apply {
                setMargins(dp(3), 0, dp(3), 0)
            })
        }
        if (BOTTOM_ROTATION_BUTTON_ENABLED) {
            controls.addView(
                rotate,
                FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START or Gravity.CENTER_VERTICAL).apply {
                    leftMargin = dp(0)
                }
            )
        }
        playerControlFrame = controls
        playerCenterControls = centerControls
        try { controls.addView(centerControls, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)) } catch (_: Exception) { }
        prev.setOnClickListener { player?.seekToPreviousMediaItem(); scheduleControlsHide() }
        back.setOnClickListener { seekBy(-10_000L); showSeekFeedback("−10 sec"); scheduleControlsHide() }
        toggle.setOnClickListener {
            player?.let {
                if (it.isPlaying) it.pause() else {
                    if (REPLAY_AT_END_ENABLED && playbackIsAtEnd(it)) it.seekTo(0L)
                    it.play()
                }
            }
            updatePlayerTitle()
            scheduleControlsHide()
        }
        forward.setOnClickListener { seekBy(10_000L); showSeekFeedback("+10 sec"); scheduleControlsHide() }
        next.setOnClickListener { player?.seekToNextMediaItem(); scheduleControlsHide() }
        bottomPanel.addView(controls, LinearLayout.LayoutParams(-1, -2))
        playerControls = bottomPanel
        pv.addView(bottomPanel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

        val indicator = label("", 14, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                setColor(0xBF000000.toInt())
                cornerRadius = dp(24).toFloat()
            }
            visibility = View.GONE
        }
        playerSeekIndicator = indicator
        pv.addView(indicator, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        val holdIndicator = label("2×", 12, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply { setColor(0xBF000000.toInt()); cornerRadius = dp(14).toFloat() }
            visibility = View.GONE
            elevation = dp(8).toFloat()
        }
        longPress2xIndicator = holdIndicator
        pv.addView(holdIndicator, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        val zoomIndicator = label("100%", 12, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(5), dp(9), dp(5))
            background = GradientDrawable().apply {
                setColor(0xBF000000.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0x55FFFFFF)
            }
            visibility = View.GONE
            elevation = dp(8).toFloat()
        }
        zoomLabel = zoomIndicator
        pv.addView(zoomIndicator, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))


        ViewCompat.setOnApplyWindowInsetsListener(pv) { _, insets ->
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val gestureBottom = insets.getInsets(WindowInsetsCompat.Type.systemGestures()).bottom
            top.setPadding(maxOf(cutout.left, bars.left), maxOf(cutout.top, bars.top), maxOf(cutout.right, bars.right), 0)
            toolbar.setPadding(dp(8), dp(6), dp(8), dp(2))
            quickOptions.setPadding(dp(12), 0, dp(12), 0)
            controls.setPadding(dp(8), dp(7), dp(8), dp(12))
            bottomPanel.setPadding(0, 0, 0, maxOf(gestureBottom, bars.bottom, cutout.bottom))
            insets
        }
        ViewCompat.requestApplyInsets(pv)
        applyPlayerLayoutMetrics(resources.configuration.orientation)
        updatePlayerTitle()
        showPlayerControls()
        scheduleControlsHide()
    }

    /**
     * Main, search and folder surfaces draw edge-to-edge, but keep interactive content
     * inside the status bar, navigation bar and display cutout safe areas.
     */
    private fun savePlayerScreenshot(source: View) {
        if (Build.VERSION.SDK_INT < 29 || source.width <= 0 || source.height <= 0) {
            Toast.makeText(this, "Screenshot not available", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val bitmap = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            val location = IntArray(2)
            source.getLocationInWindow(location)
            val rect = android.graphics.Rect(location[0], location[1], location[0] + source.width, location[1] + source.height)
            PixelCopy.request(window, rect, bitmap, { result ->
                if (result != PixelCopy.SUCCESS) {
                    bitmap.recycle()
                    Toast.makeText(this, "Screenshot not available", Toast.LENGTH_SHORT).show()
                    return@request
                }
                var uri: Uri? = null
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "CleanPlayer_${System.currentTimeMillis()}.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CleanPlayer")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    val output = uri?.let { contentResolver.openOutputStream(it) }
                    if (output == null) throw IllegalStateException("MediaStore output unavailable")
                    output.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
                    contentResolver.update(uri!!, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                    Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    uri?.let { contentResolver.delete(it, null, null) }
                    Toast.makeText(this, "Screenshot not available", Toast.LENGTH_SHORT).show()
                } finally {
                    bitmap.recycle()
                }
            }, mainHandler)
        } catch (_: Exception) {
            Toast.makeText(this, "Screenshot not available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun enterPlayerPictureInPicture(pv: PlayerView) {
        if (!NEW_PLAYER_PIP_ENABLED || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            if (player == null || isFinishing) return
            val params = android.app.PictureInPictureParams.Builder()
                .setAspectRatio(android.util.Rational(16, 9))
                .build()
            if (!enterPictureInPictureMode(params)) {
                Toast.makeText(this, "Picture-in-picture is unavailable", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Picture-in-picture is unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        try {
            if (isInPictureInPictureMode) {
                playerTopBar?.visibility = View.GONE
                playerControls?.visibility = View.GONE
                controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
            } else if (showingPlayer) {
                playerTopBar?.visibility = View.VISIBLE
                playerControls?.visibility = View.VISIBLE
                showPlayerControls()
                scheduleControlsHide()
            }
        } catch (_: Exception) { }
    }

    /**
     * V3 controls are isolated from the legacy controls and reuse the existing ExoPlayer,
     * track menus, seeking callbacks, rotation and playback state.     */
    private fun buildNewPlayerUi(pv: PlayerView) {
        val seek = PlayerSeekBar(
            this,
            { millis -> formatPlayerTime(millis) },
            { target ->
                try {
                    val exo = player ?: return@PlayerSeekBar
                    exo.setSeekParameters(SeekParameters.EXACT)
                    exo.seekTo(target)
                } catch (_: Exception) { }
            },
            { interacting ->
                try {
                    val exo = player
                    if (interacting) {
                        framePreviewRequest.incrementAndGet()
                        playerSeekBar?.setPreviewFrame(null)
                        controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
                        seekWasPlaying = exo?.playWhenReady == true
                        exo?.pause()
                        if (LIVE_SCRUBBING_ENABLED) exo?.setSeekParameters(SeekParameters.CLOSEST_SYNC)
                        showPlayerControls()
                    } else {
                        cancelSeekPreviewRequests()
                        if (LIVE_SCRUBBING_ENABLED) exo?.setSeekParameters(SeekParameters.EXACT)
                        if (seekWasPlaying) exo?.play()
                        seekWasPlaying = false
                        scheduleControlsHide()
                    }
                } catch (_: Exception) { }
            },
            { target ->
                try {
                    val exo = player ?: return@PlayerSeekBar
                    val uri = exo.currentMediaItem?.localConfiguration?.uri
                    val online = uri?.scheme.equals("http", true) || uri?.scheme.equals("https", true)
                    if (!online) requestSeekPreviewFrame(target)
                } catch (_: Exception) { }
            },
            leftInsetRatio = 0.095f,
            rightInsetRatio = 0.064f
        )
        playerSeekBar = seek

        var overlayResult: NewPlayerOverlay.Result? = null
        val ui = NewPlayerOverlay(
            this,
            currentPlayerTitle,
            seek,
            onBack = { returnToOriginatingFolder() },
            onMute = { button ->
                try {
                    val manager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val maximum = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    if (current > 0) {
                        lastAudibleVolume = current
                        manager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                    } else {
                        val restore = lastAudibleVolume.takeIf { it > 0 } ?: (maximum / 2).coerceAtLeast(1)
                        manager.setStreamVolume(AudioManager.STREAM_MUSIC, restore.coerceAtMost(maximum), 0)
                    }
                    val muted = manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
                    button.setImageResource(if (muted) R.drawable.pl_ic_volume_off else R.drawable.pl_ic_volume_up)
                    button.contentDescription = if (muted) "Unmute audio" else "Mute audio"
                    showPlayerControls(); scheduleControlsHide()
                } catch (_: Exception) { }
            },
            onRotate = { button ->
                try {
                    toggleManualPlayerOrientation()
                    showPlayerControls(); scheduleControlsHide()
                } catch (_: Exception) { }
            },
            onAudio = { showAudioTrackMenu(it); showPlayerControls() },
            onSubtitles = { anchor ->
                try {
                    showSubtitleTrackMenu(anchor)
                    val active = player?.currentTracks?.groups?.any { group ->
                        group.type == C.TRACK_TYPE_TEXT && (0 until group.length).any { group.isTrackSelected(it) }
                    } == true
                    (anchor as? ImageButton)?.imageTintList = android.content.res.ColorStateList.valueOf(
                        if (active) LiquidGlass.color(this, R.color.player_primary) else LiquidGlass.color(this, R.color.player_primary)
                    )
                    showPlayerControls()
                } catch (_: Exception) { }
            },
            onSpeed = { showPlaybackSpeedMenu(it); showPlayerControls() },
            onFlip = {
                try {
                    playerVideoFlipped = !playerVideoFlipped
                    videoTransformView?.scaleX = if (playerVideoFlipped) -1f else 1f
                    showPlayerControls(); scheduleControlsHide()
                } catch (_: Exception) { }
            },
            onRepeat = { button ->
                try {
                    val exo = player
                    if (exo != null) {
                        exo.repeatMode = if (exo.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ONE
                        button.setImageResource(if (exo.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.pl_ic_repeat_one else R.drawable.pl_ic_repeat)
                        button.imageTintList = android.content.res.ColorStateList.valueOf(if (exo.repeatMode == Player.REPEAT_MODE_ONE) LiquidGlass.color(this, R.color.player_primary) else text)
                        showPlayerControls(); scheduleControlsHide()
                    }
                } catch (_: Exception) { }
            },
            onLock = { button ->
                try {
                    overlayResult?.let { result ->
                        playerControlsLocked = !playerControlsLocked
                        button.setImageResource(if (playerControlsLocked) R.drawable.pl_ic_lock_outline else R.drawable.pl_ic_lock_open)
                        button.imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                        button.setBackgroundColor(Color.TRANSPARENT)
                        if (playerControlsLocked) {
                            controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
                            result.topLayer.visibility = View.GONE
                            for (index in 0 until result.bottomLayer.childCount) {
                                val child = result.bottomLayer.getChildAt(index)
                                if (child !== result.controlRow) child.visibility = View.GONE
                            }
                            for (index in 0 until result.controlRow.childCount) {
                                val child = result.controlRow.getChildAt(index)
                                child.visibility = if (child === button) View.VISIBLE else View.INVISIBLE
                            }
                        } else {
                            result.topLayer.visibility = View.VISIBLE
                            for (index in 0 until result.bottomLayer.childCount) result.bottomLayer.getChildAt(index).visibility = View.VISIBLE
                            for (index in 0 until result.controlRow.childCount) result.controlRow.getChildAt(index).visibility = View.VISIBLE
                            showPlayerControls(); scheduleControlsHide()
                        }
                    }
                } catch (_: Exception) { }
            },
            onPrevious = { player?.seekToPreviousMediaItem(); scheduleControlsHide() },
            onBack10 = { seekBy(-10_000L); showSeekFeedback("−10 sec"); scheduleControlsHide() },
            onPlayPause = { button ->
                try {
                    player?.let {
                        if (it.isPlaying) it.pause() else {
                            if (REPLAY_AT_END_ENABLED && playbackIsAtEnd(it)) it.seekTo(0L)
                            it.play()
                        }
                    }
                    updatePlayerTitle(); scheduleControlsHide()
                } catch (_: Exception) { }
            },
            onForward10 = { seekBy(10_000L); showSeekFeedback("+10 sec"); scheduleControlsHide() },
            onNext = { player?.seekToNextMediaItem(); scheduleControlsHide() },
            onAspect = { showAspectRatioMenu(it); showPlayerControls() }
        ).build()

        overlayResult = ui
        playerTitleView = ui.titleView
        playerTopBar = ui.topLayer
        playerControls = ui.bottomLayer
        playPauseButton = ui.playButton
        playerMuteButton = ui.muteButton
        try {
            val initialVolume = (getSystemService(Context.AUDIO_SERVICE) as AudioManager).getStreamVolume(AudioManager.STREAM_MUSIC)
            ui.muteButton.setImageResource(if (initialVolume == 0) R.drawable.pl_ic_volume_off else R.drawable.pl_ic_volume_up)
        } catch (_: Exception) { }
        rotationButton = ui.rotationButton
        repeatButton = ui.repeatButton
        pv.addView(ui.topLayer, FrameLayout.LayoutParams(-1, -1))
        pv.addView(ui.bottomLayer, FrameLayout.LayoutParams(-1, -1))

        val indicator = label("", 14, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply {
                setColor(0xBF000000.toInt())
                cornerRadius = dp(24).toFloat()
            }
            visibility = View.GONE
        }
        playerSeekIndicator = indicator
        pv.addView(indicator, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        val holdIndicator = label("2×", 12, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                setColor(0xBF000000.toInt())
                cornerRadius = dp(14).toFloat()
            }
            visibility = View.GONE
            elevation = dp(8).toFloat()
        }
        longPress2xIndicator = holdIndicator
        pv.addView(holdIndicator, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        val zoomIndicator = label("100%", 12, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(5), dp(9), dp(5))
            background = GradientDrawable().apply {
                setColor(0xBF000000.toInt())
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), 0x55FFFFFF)
            }
            visibility = View.GONE
            elevation = dp(8).toFloat()
        }
        zoomLabel = zoomIndicator
        pv.addView(zoomIndicator, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))

        ViewCompat.setOnApplyWindowInsetsListener(pv) { _, insets ->
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val gestureBottom = insets.getInsets(WindowInsetsCompat.Type.systemGestures()).bottom
            val safeLeft = maxOf(cutout.left, bars.left)
            val safeTop = maxOf(cutout.top, bars.top)
            val safeRight = maxOf(cutout.right, bars.right)
            val safeBottom = maxOf(gestureBottom, bars.bottom, cutout.bottom)
            ui.topLayer.setPadding(safeLeft, safeTop, safeRight, 0)
            ui.bottomLayer.setPadding(safeLeft, 0, safeRight, safeBottom)
            insets
        }
        ViewCompat.requestApplyInsets(pv)
        updatePlayerTitle()
        showPlayerControls()
        scheduleControlsHide()
    }

    private fun showAudioTrackMenu(anchor: View) {
        val exo = player ?: return
        val options = mutableListOf<Pair<String, (() -> Unit)?>>()
        try {
            val groups = exo.currentTracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
            val count = groups.sumOf { it.length }
            if (count == 0) options.add("No audio" to null)
            var ordinal = 0
            groups.forEach { group ->
                for (i in 0 until group.length) {
                    ordinal++
                    val format = group.getTrackFormat(i)
                    val languageCode = format.language?.takeIf { it.isNotBlank() }
                    val language = languageCode?.let {
                        try { Locale.forLanguageTag(it).getDisplayLanguage(Locale.getDefault()).ifBlank { it } }
                        catch (_: Exception) { it }
                    } ?: ("Track " + ordinal)
                    val details = listOfNotNull(
                        format.label?.takeIf { it.isNotBlank() },
                        format.sampleMimeType?.substringAfter('/')?.uppercase(Locale.ROOT),
                        when (format.channelCount) {
                            1 -> "Mono"
                            2 -> "Stereo"
                            6 -> "5.1"
                            8 -> "7.1"
                            else -> if (format.channelCount > 0) format.channelCount.toString() + "ch" else null
                        }
                    ).distinct().joinToString(" ")
                    val selected = group.isTrackSelected(i)
                    val title = (if (selected) "✓ " else "") + language +
                        (if (details.isNotBlank()) " - " + details else "")
                    options.add(title to {
                        try {
                            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(i)))
                                .build()
                            if (AUDIO_TRACK_SESSION_MEMORY_ENABLED) preferredAudioLanguage = languageCode
                        } catch (_: Exception) {
                            Toast.makeText(this, "Unable to switch audio track", Toast.LENGTH_SHORT).show()
                        }
                    })
                }
            }
        } catch (_: Exception) {
            options.clear()
            options.add("Audio tracks unavailable" to null)
        }
        if (OVERLAY_ROW_FIX_V21_ENABLED) showPlayerPopup(anchor, options.map { it.first }, options.map { it.second }, compact = true, onSelect = { }, keepOnScreen = true)
        else showPlayerPopup(anchor, options.map { it.first }, options.map { it.second }, compact = true) { }
    }

    private fun showSubtitleTrackMenu(anchor: View) {
        val exo = player ?: return
        val options = mutableListOf<Pair<String, (() -> Unit)?>>()
        options.add("Off" to {
            try {
                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
            } catch (_: Exception) { }
        })
        try {
            exo.currentTracks.groups.forEach { group ->
                if (group.type == C.TRACK_TYPE_TEXT) {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val language = format.language?.takeIf { it.isNotBlank() } ?: "Unknown language"
                        val codec = format.sampleMimeType?.substringAfter('/') ?: "Subtitle"
                        val selected = group.isTrackSelected(i)
                        val title = "${if (selected) "✓ " else ""}$language · $codec"
                        options.add(title to {
                            try {
                                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(i)))
                                    .build()
                            } catch (_: Exception) { }
                        })
                    }
                }
            }
        } catch (_: Exception) { }
        if (SUBTITLE_SIZE_ENABLED) {
            try {
                val savedSize = getSharedPreferences("clean_player_subtitles", MODE_PRIVATE).getString("text_size", "Medium") ?: "Medium"
                listOf("Small", "Medium", "Large").forEach { size ->
                    options.add("${if (savedSize == size) "✓ " else ""}$size subtitle text" to {
                        applySubtitleTextSize(size)
                    })
                }
            } catch (_: Exception) { }
        }
        options.add("Load from storage" to {
            if (SUBTITLE_FILE_ENABLED) {
                try {
                    subtitleFilePicker.launch(arrayOf("*/*"))
                } catch (_: Exception) {
                    Toast.makeText(this, "Couldn't open subtitle files", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Subtitle file loading is unavailable", Toast.LENGTH_SHORT).show()
            }
        })
        if (OVERLAY_ROW_FIX_V21_ENABLED) showPlayerPopup(anchor, options.map { it.first }, options.map { it.second }, compact = true, onSelect = { }, keepOnScreen = true)
        else showPlayerPopup(anchor, options.map { it.first }, options.map { it.second }, compact = true) { }
    }

    private fun applySubtitleFile(uri: Uri) {
        try {
            val exo = player ?: throw IllegalStateException("Player unavailable")
            val displayName = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment.orEmpty()
            val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val mimeType = when (extension) {
                "srt" -> MimeTypes.APPLICATION_SUBRIP
                "vtt" -> MimeTypes.TEXT_VTT
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                else -> {
                    Toast.makeText(this, "Choose an SRT, VTT, ASS or SSA file", Toast.LENGTH_SHORT).show()
                    return
                }
            }

            try {
                contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Some document providers grant temporary access only; continue with the granted URI.
            }

            val itemIndex = exo.currentMediaItemIndex
            val currentItem = exo.currentMediaItem ?: throw IllegalStateException("No active video")
            val position = exo.currentPosition
            val shouldPlay = exo.playWhenReady
            val subtitle = MediaItem.SubtitleConfiguration.Builder(uri)
                .setId("clean-player-external-subtitle")
                .setMimeType(mimeType)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val updatedItem = currentItem.buildUpon()
                .setSubtitleConfigurations(listOf(subtitle))
                .build()

            exo.replaceMediaItem(itemIndex, updatedItem)
            exo.seekTo(itemIndex, position)
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .build()
            exo.playWhenReady = shouldPlay
            Toast.makeText(this, "Subtitle loaded", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Couldn't load subtitle; video continues", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleRepeatOne() {
        if (!REPEAT_ONE_ENABLED) return
        try {
            val exo = player ?: return
            val repeatOne = exo.repeatMode != Player.REPEAT_MODE_ONE
            exo.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            repeatButton?.contentDescription = if (repeatOne) "Turn repeat one off" else "Repeat current video"
            repeatButton?.imageTintList = android.content.res.ColorStateList.valueOf(
                if (repeatOne) accent else LiquidGlass.color(this, R.color.player_primary)
            )
            Toast.makeText(this, if (repeatOne) "Repeat one on" else "Repeat off", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to change repeat mode", Toast.LENGTH_SHORT).show()
        }
    }
    private fun capturePlayerScreenshot() {
        if (!SCREENSHOT_ENABLED) return
        try {
            if (Build.VERSION.SDK_INT < 29) {
                Toast.makeText(this, "Screenshot saving requires Android 10 or later", Toast.LENGTH_SHORT).show()
                return
            }
            val surface = playerView?.videoSurfaceView as? SurfaceView
                ?: throw IllegalStateException("Video surface unavailable")
            if (surface.width <= 0 || surface.height <= 0) throw IllegalStateException("Video frame unavailable")
            val bitmap = Bitmap.createBitmap(surface.width, surface.height, Bitmap.Config.ARGB_8888)
            PixelCopy.request(surface, bitmap, { result ->
                try {
                    if (result != PixelCopy.SUCCESS) {
                        bitmap.recycle()
                        Toast.makeText(this, "Screenshot capture failed", Toast.LENGTH_SHORT).show()
                        return@request
                    }
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "CleanPlayer_${System.currentTimeMillis()}.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CleanPlayer")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw IllegalStateException("Could not create image")
                    contentResolver.openOutputStream(uri)?.use { output ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) throw IllegalStateException("Image encoding failed")
                    } ?: throw IllegalStateException("Could not write image")
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    contentResolver.update(uri, values, null, null)
                    bitmap.recycle()
                    Toast.makeText(this, "Screenshot saved to Pictures/CleanPlayer", Toast.LENGTH_SHORT).show()
                } catch (_: Exception) {
                    try { bitmap.recycle() } catch (_: Exception) { }
                    Toast.makeText(this, "Couldn't save screenshot", Toast.LENGTH_SHORT).show()
                }
            }, mainHandler)
        } catch (_: Exception) {
            Toast.makeText(this, "Screenshot unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyVideoZoomTransform() {
        try {
            val texture = videoTransformView ?: return
            val width = texture.width.toFloat()
            val height = texture.height.toFloat()
            if (width <= 0f || height <= 0f) return

            val bounds = RectF(0f, 0f, width, height)
            videoZoomMatrix.mapRect(bounds)
            val dx = when {
                bounds.width() <= width -> width / 2f - bounds.centerX()
                bounds.left > 0f -> -bounds.left
                bounds.right < width -> width - bounds.right
                else -> 0f
            }
            val dy = when {
                bounds.height() <= height -> height / 2f - bounds.centerY()
                bounds.top > 0f -> -bounds.top
                bounds.bottom < height -> height - bounds.bottom
                else -> 0f
            }
            videoZoomMatrix.postTranslate(dx, dy)
            texture.setTransform(videoZoomMatrix)
            texture.invalidate()
        } catch (_: Exception) { }
    }

    private fun reapplyVideoZoomAfterLayout() {
        val scale = videoZoomScale.coerceIn(0.25f, 4f)
        val texture = videoTransformView ?: return
        texture.post {
            try {
                if (texture.width <= 0 || texture.height <= 0) return@post
                videoZoomMatrix.reset()
                videoZoomMatrix.setScale(scale, scale, texture.width / 2f, texture.height / 2f)
                videoZoomScale = scale
                applyVideoZoomTransform()
                if (scale != 1f) showVideoZoomLabel()
            } catch (_: Exception) { }
        }
    }

    private fun showVideoZoomLabel() {
        try {
            val view = zoomLabel ?: return
            zoomLabelHideRunnable?.let { mainHandler.removeCallbacks(it) }
            view.text = "${(videoZoomScale * 100f).toInt()}%"
            view.visibility = View.VISIBLE
            view.alpha = 1f
        } catch (_: Exception) { }
    }

    private fun scheduleZoomLabelHide() {
        try {
            zoomLabelHideRunnable?.let { mainHandler.removeCallbacks(it) }
            val hide = Runnable {
                try { zoomLabel?.animate()?.alpha(0f)?.setDuration(180L)?.withEndAction { zoomLabel?.visibility = View.GONE }?.start() }
                catch (_: Exception) { zoomLabel?.visibility = View.GONE }
            }
            zoomLabelHideRunnable = hide
            mainHandler.postDelayed(hide, 900L)
        } catch (_: Exception) { }
    }

    private fun resetVideoZoom() {
        try {
            videoZoomScale = 1f
            playerVideoFlipped = false
            videoTransformView?.scaleX = 1f
            videoZoomMatrix.reset()
            videoPinching = false
            gestureMode = 0
            videoTransformView?.setTransform(videoZoomMatrix)
            zoomLabel?.visibility = View.GONE
            zoomLabel?.alpha = 1f
            zoomLabelHideRunnable?.let { mainHandler.removeCallbacks(it) }
            zoomLabelHideRunnable = null
        } catch (_: Exception) { }
    }

    private fun applySubtitleTextSize(size: String, persist: Boolean = true) {
        if (!SUBTITLE_SIZE_ENABLED) return
        try {
            val subtitleView = playerView?.subtitleView ?: return
            val sizeSp = when (size) {
                "Small" -> 14f
                "Large" -> 22f
                else -> 18f
            }
            subtitleView.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sizeSp)
            if (persist) {
                getSharedPreferences("clean_player_subtitles", MODE_PRIVATE)
                    .edit().putString("text_size", size).apply()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Couldn't change subtitle size", Toast.LENGTH_SHORT).show()
        }
    }

    private fun selectExternalSubtitleTrack(exo: ExoPlayer) {
        try {
            exo.currentTracks.groups.forEach { group ->
                if (group.type == C.TRACK_TYPE_TEXT) {
                    for (i in 0 until group.length) {
                        if (group.getTrackFormat(i).id == "clean-player-external-subtitle" && !group.isTrackSelected(i)) {
                            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(i)))
                                .build()
                            return
                        }
                    }
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Couldn't activate subtitle; video continues", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showPlaybackSpeedMenu(anchor: View) {
        val exo = player ?: return
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val current = exo.playbackParameters.speed
        val labels = speeds.map { speed ->
            val name = if (speed == speed.toInt().toFloat()) "${speed.toInt()}X" else "${speed}X"
            "${if (kotlin.math.abs(current - speed) < 0.01f) "✓ " else ""}$name"
        }
        val actions = speeds.map { speed ->
            {
                try {
                    exo.setPlaybackParameters(androidx.media3.common.PlaybackParameters(speed))
                    if (SPEED_LABEL_LIVE_ENABLED) playerSpeedLabel?.text = if (speed == speed.toInt().toFloat()) speed.toInt().toString() + "X" else speed.toString() + "X"
                } catch (_: Exception) {
                    Toast.makeText(this, "Unable to change playback speed", Toast.LENGTH_SHORT).show()
                }
            }
        }
        showPlayerPopup(anchor, labels, actions, compact = true, keepOnScreen = true, alignRight = false) { }
    }

    private fun applyAspectRatioSelection(label: String) {
        try {
            val view = playerView ?: return
            // Clear any previous pinch/pan/flip transform before changing the
            // renderer's resize policy. A Size selection is not a zoom gesture.
            resetVideoZoom()
            val mode = when (label) {
                "Fill" -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                "Zoom" -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
            view.resizeMode = mode
            val contentFrame = view.findViewById<androidx.media3.ui.AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
            when (label) {
                "16:9" -> contentFrame?.setAspectRatio(16f / 9f)
                "4:3" -> contentFrame?.setAspectRatio(4f / 3f)
                else -> contentFrame?.setAspectRatio(0f)
            }
            view.requestLayout()
            if (ASPECT_RATIO_V21_ENABLED && label == "Original") applyOriginalPixelScale()
            // Request layout immediately so the selected resize mode takes effect
            // on this selection, without carrying the previous pinch/pan state.
            view.requestLayout()
        } catch (_: Exception) { }
    }

    private fun isOriginalAspectRatioSelected(): Boolean = try {
        val uri = queue.getOrNull(currentIndex)?.uri ?: player?.currentMediaItem?.localConfiguration?.uri
        val key = uri?.toString() ?: "default"
        getSharedPreferences("clean_player_aspect_ratio", MODE_PRIVATE).getString(key, "Original") == "Original"
    } catch (_: Exception) { false }

    private fun applyOriginalPixelScale() {
        try {
            val videoSize = player?.videoSize ?: return
            if (videoSize.width <= 0 || videoSize.height <= 0 || !isOriginalAspectRatioSelected()) return

            // Use decoded source dimensions, including non-square pixels and
            // metadata rotation. FIT letterboxes without stretching or cropping.
            val ratio = effectiveVideoAspectRatio(videoSize) ?: return

            val contentFrame = playerView?.findViewById<androidx.media3.ui.AspectRatioFrameLayout>(
                androidx.media3.ui.R.id.exo_content_frame
            )
            playerView?.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            contentFrame?.setAspectRatio(ratio)

            videoZoomScale = 1f
            videoZoomMatrix.reset()
            videoTransformView?.let { texture ->
                texture.post { try { applyVideoZoomTransform() } catch (_: Exception) { } }
            }
        } catch (_: Exception) { }
    }

    private fun applySavedAspectRatio() {
        try {
            val uri = queue.getOrNull(currentIndex)?.uri ?: player?.currentMediaItem?.localConfiguration?.uri
            val key = uri?.toString() ?: "default"
            val selected = getSharedPreferences("clean_player_aspect_ratio", MODE_PRIVATE).getString(key, "Original") ?: "Original"
            applyAspectRatioSelection(selected)
        } catch (_: Exception) { }
    }

    private fun showAspectRatioMenu(anchor: View) {
        val choices = if (ASPECT_RATIO_V21_ENABLED) listOf("Fit", "Fill", "Zoom", "16:9", "4:3", "Original") else listOf("Fit", "Fill", "Zoom", "16:9", "4:3")
        val prefs = getSharedPreferences("clean_player_aspect_ratio", MODE_PRIVATE)
        val uri = queue.getOrNull(currentIndex)?.uri ?: player?.currentMediaItem?.localConfiguration?.uri
        val key = uri?.toString() ?: "default"
        val current = prefs.getString(key, "Original") ?: "Original"
        val rows = choices.map { choice ->
            "${if (choice == current) "✓ " else ""}$choice" to {
                try {
                    // Persist first because Original mode checks the saved selection.
                    // The old order therefore skipped applying Original on the first tap.
                    prefs.edit().putString(key, choice).apply()
                    applyAspectRatioSelection(choice)
                } catch (_: Exception) { }
            }
        }
        if (ASPECT_RATIO_V21_ENABLED) showPlayerPopup(anchor, rows.map { it.first }, rows.map { it.second }, onSelect = { }, compact = true, keepOnScreen = true)
        else showPlayerPopup(anchor, rows.map { it.first }, rows.map { it.second }) { }
    }

    private fun showPlayerPopup(
        anchor: View,
        labels: List<String>,
        actions: List<(() -> Unit)?>?,
        compact: Boolean = false,
        keepOnScreen: Boolean = false,
        alignRight: Boolean = compact,
        onSelect: (String) -> Unit
    ) {
        try {
            controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
            controlsHideRunnable = null
            val previousPopup = playerOptionsPopup
            replacingPlayerPopup = true
            if (previousPopup?.isShowing == true) previousPopup.dismiss()
            replacingPlayerPopup = false

            val content = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(if (compact) dp(3) else dp(8), if (compact) dp(2) else dp(6),
                    if (compact) dp(3) else dp(8), if (compact) dp(2) else dp(6))
                background = LiquidGlass.panel(this@MainActivity, 16)
            }
            labels.forEachIndexed { index, labelText ->
                val item = TextView(this).apply {
                    val selected = labelText.startsWith("✓ ")
                    val displayText = labelText.removePrefix("✓ ")
                    text = if (selected) android.text.SpannableString("✓  $displayText").apply {
                        setSpan(android.text.style.ForegroundColorSpan(LiquidGlass.color(this@MainActivity, R.color.player_primary)),
                            0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    } else displayText
                    textSize = if (compact) 13f else 14f
                    setTextColor(LiquidGlass.color(this@MainActivity, R.color.player_primary))
                    gravity = Gravity.CENTER_VERTICAL
                    val icon = when (displayText) {
                        "Audio" -> R.drawable.ic_player_audio
                        "Subtitles", "Off", "Load from storage" -> R.drawable.ic_player_subtitles
                        "Aspect ratio", "Fit", "Fill", "Zoom", "16:9", "4:3", "Original" -> R.drawable.ic_player_aspect
                        else -> 0
                    }
                    if (icon != 0) {
                        setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
                        compoundDrawablePadding = dp(if (compact) 6 else 12)
                    }
                    setPadding(if (compact) dp(8) else dp(14), if (compact) dp(2) else dp(10),
                        if (compact) dp(8) else dp(18), if (compact) dp(2) else dp(10))
                    minHeight = dp(if (compact) 32 else 48)
                    isClickable = true
                    isFocusable = true
                    if (PLAYER_NO_YELLOW_ENABLED) {
                        try {
                            background = android.graphics.drawable.RippleDrawable(
                                android.content.res.ColorStateList.valueOf(0x33FFFFFF),
                                null,
                                android.graphics.drawable.ColorDrawable(0xFFFFFFFF.toInt())
                            )
                        } catch (_: Exception) { }
                    }
                    setOnClickListener {
                        val clickedPopup = playerOptionsPopup
                        try {
                            if (PLAYER_MENU_FIX_ENABLED) {
                                try { actions?.getOrNull(index)?.invoke() } catch (_: Exception) {
                                    Toast.makeText(this@MainActivity, "Unable to apply this option", Toast.LENGTH_SHORT).show()
                                }
                                onSelect(labelText)
                            } else {
                                actions?.getOrNull(index)?.invoke()
                                onSelect(labelText)
                            }
                        } catch (_: Exception) {
                            Toast.makeText(this@MainActivity, "Unable to apply this option", Toast.LENGTH_SHORT).show()
                        }
                        if (playerOptionsPopup === clickedPopup) clickedPopup?.dismiss()
                    }
                }
                content.addView(item, LinearLayout.LayoutParams(if (compact) -2 else -1, -2))
            }

            val maxPopupWidth = dp(if (compact) 180 else 280)
            content.measure(
                View.MeasureSpec.makeMeasureSpec(maxPopupWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            val desiredHeight = minOf(content.measuredHeight, resources.displayMetrics.heightPixels - dp(48)).coerceAtLeast(dp(1))
            val popupScroll = ScrollView(this).apply {
                isFillViewport = false
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                addView(content, ViewGroup.LayoutParams(if (compact) -2 else -1, -2))
            }
            val popupWidth = if (compact) {
                minOf(content.measuredWidth.coerceAtLeast(dp(96)), dp(180), resources.displayMetrics.widthPixels - dp(24))
            } else minOf(dp(280), resources.displayMetrics.widthPixels - dp(24))
            val popup = PopupWindow(popupScroll, popupWidth, desiredHeight, true).apply {
                isOutsideTouchable = true
                setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
                elevation = dp(10).toFloat()
                setOnDismissListener {
                    if (!replacingPlayerPopup) {
                        playerOptionsOpen = false
                        if (playerOptionsPopup === this) {
                            playerOptionsPopup = null
                            playerOptionsPopupAnchor = null
                            playerOptionsPopupWidth = 0
                            playerOptionsPopupDesiredHeight = 0
                        }
                        scheduleControlsHide()
                    }
                }
            }
            playerOptionsPopup = popup
            playerOptionsPopupAnchor = anchor
            playerOptionsPopupWidth = popupWidth
            playerOptionsPopupDesiredHeight = desiredHeight
            playerOptionsPopupAlignRight = alignRight
            playerOptionsOpen = true

            content.alpha = if (PLAYER_SMOOTH_UI_ENABLED && !suppressPlayerAnimations) 0f else 1f
            content.scaleX = if (PLAYER_SMOOTH_UI_ENABLED && !suppressPlayerAnimations) 0.96f else 1f
            content.scaleY = if (PLAYER_SMOOTH_UI_ENABLED && !suppressPlayerAnimations) 0.96f else 1f
            positionPlayerPopup(anchor, popup, popupWidth, desiredHeight, alignRight, keepOnScreen)
            if (PLAYER_SMOOTH_UI_ENABLED && !suppressPlayerAnimations) {
                content.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150L).start()
            }
        } catch (_: Exception) {
            playerOptionsOpen = false
            playerOptionsPopup = null
            playerOptionsPopupAnchor = null        }
    }

    private fun positionPlayerPopup(
        anchor: View,
        popup: PopupWindow,
        width: Int,
        desiredHeight: Int,
        alignRight: Boolean,
        keepOnScreen: Boolean
    ) {
        if (!anchor.isAttachedToWindow) return
        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val frame = android.graphics.Rect()
        anchor.rootView.getWindowVisibleDisplayFrame(frame)
        if (frame.width() <= 0 || frame.height() <= 0) {
            frame.set(0, 0, resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
        }
        val seekLocation = IntArray(2)
        val seekTop = playerSeekBar?.takeIf { it.isShown }?.let { seek ->
            seek.getLocationOnScreen(seekLocation)
            seekLocation[1]
        } ?: frame.bottom
        val safeTop = frame.top + dp(8)
        val safeBottom = minOf(frame.bottom - dp(8), seekTop - dp(8)).coerceAtLeast(safeTop + dp(1))
        val belowY = location[1] + anchor.height + dp(4)
        val belowAvailable = (safeBottom - belowY).coerceAtLeast(0)
        val aboveAvailable = (location[1] - safeTop - dp(4)).coerceAtLeast(0)
        val shouldOpenAbove = keepOnScreen &&
            belowAvailable < minOf(desiredHeight, dp(72)) && aboveAvailable > belowAvailable
        val y = if (shouldOpenAbove) {
            (location[1] - minOf(desiredHeight, aboveAvailable) - dp(4)).coerceAtLeast(safeTop)
        } else belowY
        val availableHeight = if (shouldOpenAbove) aboveAvailable else belowAvailable
        val height = minOf(desiredHeight, availableHeight).coerceAtLeast(dp(1))
        val minX = frame.left + dp(8)
        val maxX = (frame.right - width - dp(8)).coerceAtLeast(minX)
        val preferredX = if (alignRight) location[0] + anchor.width - width else location[0]
        val x = preferredX.coerceIn(minX, maxX)
        if (popup.isShowing) popup.update(x, y, width, height)
        else popup.showAtLocation(anchor, Gravity.TOP or Gravity.LEFT, x, y)
    }

    private fun repositionPlayerPopupAfterLayout() {
        val popup = playerOptionsPopup ?: return
        val anchor = playerOptionsPopupAnchor ?: return
        if (!popup.isShowing || !anchor.isAttachedToWindow) return
        positionPlayerPopup(anchor, popup, playerOptionsPopupWidth, playerOptionsPopupDesiredHeight,
            playerOptionsPopupAlignRight, true)
    }

    private fun scheduleLongPress2x() {
        if (!LONG_PRESS_2X_V21_ENABLED || playerControlsLocked || playerOptionsOpen) return
        cancelLongPress2x()
        val task = Runnable {
            try {
                if (!showingPlayer || playerControlsLocked || playerOptionsOpen || videoPinching || gestureMode != 0) return@Runnable
                val exo = player ?: return@Runnable
                val previous = exo.playbackParameters
                longPress2xPreviousParameters = previous
                exo.setPlaybackParameters(androidx.media3.common.PlaybackParameters(2f, previous.pitch))
                longPress2xActive = true
                longPress2xIndicator?.visibility = View.VISIBLE
            } catch (_: Exception) {
                cancelLongPress2x()
            }
        }
        longPress2xRunnable = task
        mainHandler.postDelayed(task, 400L)
    }

    private fun cancelLongPress2x() {
        try {
            longPress2xRunnable?.let { mainHandler.removeCallbacks(it) }
            longPress2xRunnable = null
            if (longPress2xActive) {
                val previous = longPress2xPreviousParameters
                if (previous != null) player?.setPlaybackParameters(previous)
            }
            longPress2xActive = false
            longPress2xPreviousParameters = null
            longPress2xIndicator?.visibility = View.GONE
        } catch (_: Exception) {
            longPress2xActive = false
            longPress2xPreviousParameters = null
            longPress2xIndicator?.visibility = View.GONE
        }
    }
    private fun applyScreenInsets(view: View) {
        ViewCompat.setOnApplyWindowInsetsListener(view) { target, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            target.setPadding(
                0,
                maxOf(bars.top, cutout.top),
                0,
                maxOf(bars.bottom, cutout.bottom)
            )
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }

    private fun applyImmersiveMode() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun seekBy(deltaMs: Long) {
        player?.let { exo ->
            val duration = exo.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            exo.seekTo((exo.currentPosition + deltaMs).coerceIn(0L, duration))
        }
    }

    private fun showSeekFeedback(message: String, fadeAfterMs: Long = 0L) {
        if (message.isBlank()) return
        val indicator = playerSeekIndicator ?: return
        seekFeedbackHideRunnable?.let { mainHandler.removeCallbacks(it) }
        indicator.animate().cancel()
        indicator.alpha = 1f
        indicator.text = message
        indicator.visibility = View.VISIBLE
        indicator.textSize = 14f
        val hide = Runnable {
            indicator.animate().cancel()
            indicator.animate()
                .alpha(0f)
                .setDuration(1_000L)
                .withEndAction {
                    indicator.visibility = View.GONE
                    indicator.alpha = 1f
                    indicator.textSize = 14f
                }
                .start()
            seekFeedbackHideRunnable = null
        }
        seekFeedbackHideRunnable = hide
        mainHandler.postDelayed(hide, fadeAfterMs.coerceAtLeast(0L))
    }

    private fun hideSeekFeedback() {
        seekFeedbackHideRunnable?.let { mainHandler.removeCallbacks(it) }
        seekFeedbackHideRunnable = null
        playerSeekIndicator?.let { indicator ->
            indicator.animate().cancel()
            indicator.visibility = View.GONE
            indicator.alpha = 1f
            indicator.textSize = 14f
        }
    }

    private fun togglePlayerControls() {
        if (playerControls?.visibility == View.VISIBLE) {
            hidePlayerControls()
            controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
        } else {
            showPlayerControls()
            scheduleControlsHide()
        }
    }

    private fun animatePlayerControl(view: View?, visible: Boolean, onHidden: (() -> Unit)? = null) {
        if (view == null) {
            onHidden?.invoke()
            return
        }
        try {
            view.animate().cancel()
            if (PLAYER_SMOOTH_UI_ENABLED && !suppressPlayerAnimations) {
                if (visible) {
                    if (view.visibility != View.VISIBLE) view.alpha = 0f
                    view.visibility = View.VISIBLE
                    view.animate().alpha(1f).setDuration(200L).start()
                } else if (view.visibility == View.VISIBLE) {
                    view.animate().alpha(0f).setDuration(200L).withEndAction {
                        view.visibility = View.GONE
                        view.alpha = 1f
                        onHidden?.invoke()
                    }.start()
                } else {
                    onHidden?.invoke()
                }
            } else {
                view.alpha = 1f
                view.visibility = if (visible) View.VISIBLE else View.GONE
                onHidden?.invoke()
            }
        } catch (_: Exception) {
            view.alpha = 1f
            view.visibility = if (visible) View.VISIBLE else View.GONE
            onHidden?.invoke()
        }
    }

    private fun showPlayerControls() {
        if (playerControlsLocked) return
        animatePlayerControl(playerControls, true)
        animatePlayerControl(playerTopBar, true)
        startSeekBarUpdates()
    }

    private fun hidePlayerControls() {
        animatePlayerControl(playerControls, false) { stopSeekBarUpdates() }
        animatePlayerControl(playerTopBar, false)
    }

    private fun startSeekBarUpdates() {
        stopSeekBarUpdates()
        val update = object : Runnable {
            override fun run() {
                if (!showingPlayer || playerControls?.visibility != View.VISIBLE) {
                    seekBarUpdateRunnable = null
                    return
                }
                val exo = player
                val duration = exo?.duration?.takeIf { it > 0L } ?: 0L
                val uri = exo?.currentMediaItem?.localConfiguration?.uri
                val isOnline = uri?.scheme.equals("http", true) || uri?.scheme.equals("https", true)
                playerSeekBar?.update(
                    exo?.currentPosition ?: 0L,
                    duration,
                    if (isOnline) exo?.bufferedPosition ?: 0L else 0L
                )
                mainHandler.postDelayed(this, 250L)
            }
        }
        seekBarUpdateRunnable = update
        mainHandler.post(update)
    }

    private fun stopSeekBarUpdates() {
        seekBarUpdateRunnable?.let { mainHandler.removeCallbacks(it) }
        seekBarUpdateRunnable = null
    }

    private fun scheduleControlsHide() {
        if (playerOptionsOpen) return
        controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
        if (REPLAY_AT_END_ENABLED && player?.let { playbackIsAtEnd(it) } == true) {
            showPlayerControls()
            return
        }
        val hide = Runnable { hidePlayerControls() }
        controlsHideRunnable = hide
        mainHandler.postDelayed(hide, 3_000L)
    }

    private fun applyPlayerLayoutMetrics(orientation: Int) {
        if (NEW_PLAYER_UI_ENABLED) { playerTopBar?.requestLayout(); playerControls?.requestLayout(); return }
        if (!LANDSCAPE_COMPACT_CONTROLS_ENABLED) return
        val landscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        val rowHeight = dp(if (landscape) 40 else 48)

        playerToolbar?.let { toolbar ->
            toolbar.layoutParams = (toolbar.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(-1, -2)).apply { height = if (landscape) rowHeight else -2 }
            toolbar.getChildAt(0)?.let { close ->
                close.layoutParams = (close.layoutParams as? LinearLayout.LayoutParams
                    ?: LinearLayout.LayoutParams(dp(48), dp(48))).apply {
                    width = dp(48)
                    height = rowHeight
                }
            }
        }

        playerOptionsScroll?.let { scroll ->
            scroll.layoutParams = (scroll.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(-1, rowHeight)).apply { height = rowHeight }
            val row = scroll.getChildAt(0) as? LinearLayout
            row?.let { options ->
                options.layoutParams = FrameLayout.LayoutParams(-2, rowHeight)
                for (index in 0 until options.childCount) {
                    val child = options.getChildAt(index)
                    val width = if (child === playerExpandedOptionsRow) -2 else dp(48)
                    child.layoutParams = LinearLayout.LayoutParams(width, rowHeight)
                    if (child is ImageButton) {
                        val inset = if (landscape) dp(8) else dp(10)
                        child.setPadding(inset, inset, inset, inset)
                    }
                    if (child === playerExpandedOptionsRow && child is LinearLayout) {
                        for (extraIndex in 0 until child.childCount) {
                            val extra = child.getChildAt(extraIndex)
                            val extraWidth = if (extra is TextView && extra !is ImageButton) dp(54) else dp(48)
                            extra.layoutParams = LinearLayout.LayoutParams(extraWidth, rowHeight)
                            if (extra is ImageButton) {
                                val inset = if (landscape) dp(8) else dp(10)
                                extra.setPadding(inset, inset, inset, inset)
                            }
                        }
                    }
                }
            }
        }

        playerSeekBar?.let { seek ->
            seek.layoutParams = (seek.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(-1, dp(52))).apply {
                height = dp(if (landscape) 32 else 52)
            }
        }

        playerControlFrame?.let { frame ->
            frame.layoutParams = (frame.layoutParams as? LinearLayout.LayoutParams
                ?: LinearLayout.LayoutParams(-1, -2)).apply {
                height = if (landscape) dp(48) else -2
            }
            val vertical = if (landscape) 0 else dp(7)
            val bottom = if (landscape) 0 else dp(12)
            frame.setPadding(dp(8), vertical, dp(8), bottom)
        }

        playerCenterControls?.let { group ->
            for (index in 0 until group.childCount) {
                val child = group.getChildAt(index)
                val isPlayPause = child === playPauseButton
                val size = if (landscape) 48 else if (isPlayPause) 56 else 48
                child.layoutParams = (child.layoutParams as? LinearLayout.LayoutParams
                    ?: LinearLayout.LayoutParams(dp(size), dp(size))).apply {
                    width = dp(size)
                    height = dp(size)
                    val margin = dp(if (landscape) 1 else 3)
                    setMargins(margin, 0, margin, 0)
                }
                if (isPlayPause) {
                    val inset = dp(if (landscape) 8 else 10)
                    child.setPadding(inset, inset, inset, inset)
                }
            }
        }
        rotationButton?.let { rotate ->
            rotate.layoutParams = (rotate.layoutParams as? FrameLayout.LayoutParams
                ?: FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START or Gravity.CENTER_VERTICAL)).apply {
                width = dp(48)
                height = dp(48)
            }
        }
        playerTopBar?.requestLayout()
        playerControls?.requestLayout()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        suppressPlayerAnimations = true
        if (showingPlayer) {
            applyImmersiveMode()
            playerView?.let {
                ViewCompat.requestApplyInsets(it)
                it.requestLayout()
            }
            reapplyVideoZoomAfterLayout()
            applyPlayerLayoutMetrics(newConfig.orientation)
            playerSeekBar?.invalidate()
            playerControls?.requestLayout()
            // Re-measure the active anchor after rotation and keep its popup attached.
            playerView?.post {
                playerTopBar?.post { repositionPlayerPopupAfterLayout() }
            }
        }
        playerView?.post { suppressPlayerAnimations = false }
    }

    private fun applyPlayerOrientation(orientation: Int) {
        if (!showingPlayer && orientation != ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) return
        playerOrientation = orientation
        requestedOrientation = orientation
        rotationButton?.contentDescription = if (orientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
            "Rotate to landscape" else "Rotate to portrait"
        playerView?.let {
            it.requestLayout()
            ViewCompat.requestApplyInsets(it)
        }
        playerSeekBar?.invalidate()
        playerControls?.requestLayout()
    }

    private fun effectiveVideoAspectRatio(videoSize: androidx.media3.common.VideoSize): Float? {
        if (videoSize.width <= 0 || videoSize.height <= 0) return null
        val pixelRatio = videoSize.pixelWidthHeightRatio.takeIf { it > 0f && it.isFinite() } ?: 1f
        val sourceWidth = videoSize.width.toFloat() * pixelRatio
        val sourceHeight = videoSize.height.toFloat()
        val rotation = ((videoSize.unappliedRotationDegrees % 360) + 360) % 360
        val ratio = if (rotation == 90 || rotation == 270) sourceHeight / sourceWidth
            else sourceWidth / sourceHeight
        return ratio.takeIf { it > 0f && it.isFinite() }
    }

    private fun applyVideoDefaultOrientation(videoSize: androidx.media3.common.VideoSize) {
        if (!showingPlayer) return
        val ratio = effectiveVideoAspectRatio(videoSize) ?: return
        val uri = queue.getOrNull(currentIndex)?.uri ?: player?.currentMediaItem?.localConfiguration?.uri
        val key = uri?.toString() ?: "default"
        val selection = getSharedPreferences("clean_player_aspect_ratio", MODE_PRIVATE)
            .getString(key, "Fit") ?: "Fit"

        // Keep the activity sensor-rotatable. Explicitly size FIT/Original content from
        // decoded dimensions, pixel aspect ratio and unapplied rotation metadata so the
        // displayed video remains correct regardless of the phone's current orientation.
        if (selection == "Fit") {
            playerView?.resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
            playerView?.findViewById<androidx.media3.ui.AspectRatioFrameLayout>(
                androidx.media3.ui.R.id.exo_content_frame
            )?.setAspectRatio(ratio)
        }
        playerView?.requestLayout()
        videoTransformView?.post {
            if (selection == "Original" && ASPECT_RATIO_V21_ENABLED) applyOriginalPixelScale()
            else applyVideoZoomTransform()
        }
    }

    private fun playerOverlayButton(icon: Int): ImageButton = ImageButton(this).apply {
        try {
            if (PLAYER_VECTOR_ICONS_ENABLED && PLAYER_ICON_REFRESH_ENABLED) {
                setImageResource(icon)
                imageTintList = android.content.res.ColorStateList.valueOf(LiquidGlass.color(this@MainActivity, R.color.player_primary))
            }
        } catch (_: Exception) { }
        contentDescription = "Player control"
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(dp(10), dp(10), dp(10), dp(10))
        background = LiquidGlass.playerIconButton(this@MainActivity)
        minimumHeight = 0
        minimumWidth = 0
        elevation = 0f
        stateListAnimator = null
    }

    private fun updatePlayerTitle() {
        playerTitleView?.text = currentPlayerTitle
        val activePlayer = player
        try {
            playPauseButton?.setImageResource(when {
                activePlayer?.isPlaying == true -> if (NEW_PLAYER_UI_ENABLED) R.drawable.pl_ic_pause else R.drawable.ic_player_pause
                REPLAY_AT_END_ENABLED && activePlayer != null && playbackIsAtEnd(activePlayer) -> if (NEW_PLAYER_UI_ENABLED) R.drawable.pl_ic_replay else R.drawable.ic_player_replay
                else -> if (NEW_PLAYER_UI_ENABLED) R.drawable.pl_ic_play_arrow else R.drawable.ic_player_play
            })
        } catch (_: Exception) { }
    }

    private fun buildPlayerSafely(): ExoPlayer = try {
        if (REPLAY_AT_END_ENABLED) ExoPlayer.Builder(this).setPauseAtEndOfMediaItems(true).build()
        else ExoPlayer.Builder(this).build()
    } catch (_: Exception) {
        ExoPlayer.Builder(this).build()
    }

    private fun playbackIsAtEnd(exo: ExoPlayer): Boolean = try {
        val duration = exo.duration
        duration > 0L && exo.currentPosition >= duration - 250L && !exo.isPlaying
    } catch (_: Exception) { false }

    private fun handlePlaybackEnded(exo: ExoPlayer) {
        try {
            if (player !== exo || !REPLAY_AT_END_ENABLED) return
            showPlayerControls()
            updatePlayerTitle()
            controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
            controlsHideRunnable = null
        } catch (_: Exception) {
            // Playback remains available if end-of-item UI updates fail.
        }
    }

    private fun button(caption: String, primary: Boolean): Button = Button(this).apply {
        text = caption; textSize = if (primary) 18f else 13f; isAllCaps = false
        setTextColor(this@MainActivity.text)
        background = LiquidGlass.button(this@MainActivity, primary)
        minHeight = 0; minimumHeight = 0; minWidth = 0; minimumWidth = 0
        stateListAnimator = null
    }

    private fun label(value: String, size: Int, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun formatPlayerTime(ms: Long): String {
        val seconds = ms.coerceAtLeast(0L) / 1000L
        val hours = seconds / 3600L
        val minutes = (seconds % 3600L) / 60L
        val remainder = seconds % 60L
        return if (hours > 0L) String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, remainder)
        else String.format(Locale.getDefault(), "%02d:%02d", minutes, remainder)
    }

    private fun formatDuration(ms: Long): String {
        val seconds = ms / 1000
        return String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        saveCurrentPlaybackPosition()
        mainHandler.removeCallbacks(playbackPositionSaveRunnable)
        cancelLongPress2x()
        controlsHideRunnable?.let { mainHandler.removeCallbacks(it) }
        seekFeedbackHideRunnable?.let { mainHandler.removeCallbacks(it) }
        seekFeedbackHideRunnable = null
        playerSeekIndicator?.animate()?.cancel()
        stopSeekBarUpdates()
        cancelSeekPreviewRequests()
        framePreviewExecutor.shutdownNow()
        player?.release(); player = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (showingPlayer && playerControlsLocked) { Toast.makeText(this, "Locked", Toast.LENGTH_SHORT).show() }
        else if (showingPlayer) {
            returnToOriginatingFolder()
        } else if (currentFolder != null) { navigateBackFromFolder(currentFolder!!) } else super.onBackPressed()
    }
}