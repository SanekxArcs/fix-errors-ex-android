package com.sanekxarcs.fixerrors.service

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.sanekxarcs.fixerrors.R
import com.sanekxarcs.fixerrors.ai.AiClient
import com.sanekxarcs.fixerrors.ai.ModelOverride
import com.sanekxarcs.fixerrors.ai.Processor
import com.sanekxarcs.fixerrors.core.Actions
import com.sanekxarcs.fixerrors.core.TextOps
import com.sanekxarcs.fixerrors.data.Store
import com.sanekxarcs.fixerrors.data.Tokens
import com.sanekxarcs.fixerrors.ui.ActionsActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shows the floating button while a text field is focused, reads that field when
 * the button is used, and writes the result back. The text of a field is read
 * only at that moment; nothing is watched or logged while you type.
 */
class FixAccessibilityService : AccessibilityService() {

    /** The part of a text field an action works on. */
    class FieldTarget(val node: AccessibilityNodeInfo, val start: Int, val end: Int, val original: String)

    private class PendingRetry(val target: FieldTarget, val action: String, val context: String)

    private class ApplyOutcome(val replaced: Boolean, val error: String? = null)

    private enum class PillKind(val color: Int) {
        WORKING(0xFF2F2A5C.toInt()),
        SUCCESS(0xFF1B7A4E.toInt()),
        ERROR(0xFFB3261E.toInt()),
        INFO(0xFF3F3D4D.toInt()),
    }

    companion object {
        @Volatile
        var instance: FixAccessibilityService? = null
            private set

        fun isEnabled(context: Context): Boolean {
            val enabled = android.provider.Settings.Secure.getString(
                context.contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val me = ComponentName(context, FixAccessibilityService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager

    private var bubble: FrameLayout? = null
    private var bubbleIcon: ImageView? = null
    private var bubbleSpinner: ProgressBar? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var pill: TextView? = null

    private var job: Job? = null
    private var menuTarget: FieldTarget? = null
    private var pendingRetry: PendingRetry? = null

    private val focusCheck = Runnable { checkFocus() }
    private val hidePill = Runnable { removePill() }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    override fun onServiceConnected() {
        super.onServiceConnected()
        Store.init(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        instance = this
        // Settings changes (the button switch) take effect straight away.
        scope.launch { Store.version.collect { scheduleFocusCheck() } }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        scheduleFocusCheck()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
        removePill()
        hideBubble()
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    // ── Finding the text field ───────────────────────────────────────────────

    private fun scheduleFocusCheck() {
        handler.removeCallbacks(focusCheck)
        handler.postDelayed(focusCheck, 150)
    }

    private fun focusedNode(): AccessibilityNodeInfo? =
        runCatching { findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()

    private fun checkFocus() {
        if (instance !== this) return
        val node = focusedNode()
        val editable = node != null && node.isEditable && !node.isPassword && node.packageName?.toString() != packageName
        if (editable && Store.settings.bubbleEnabled) showBubble()
        else if (job?.isActive != true) hideBubble()
    }

    private fun fieldText(node: AccessibilityNodeInfo): String =
        if (node.isShowingHintText) "" else node.text?.toString().orEmpty()

    /** The selection of the focused field, or the whole field when nothing is selected. */
    private fun capture(allowWholeField: Boolean, quiet: Boolean = false): FieldTarget? {
        fun fail(message: String): FieldTarget? {
            if (!quiet) showPill(message, PillKind.ERROR, 5000)
            return null
        }
        val node = focusedNode()
        if (node == null || !node.isEditable) return fail("Tap into a text field first.")
        if (node.isPassword) return fail("Password fields are never read.")
        val full = fieldText(node)
        val start = minOf(node.textSelectionStart, node.textSelectionEnd)
        val end = maxOf(node.textSelectionStart, node.textSelectionEnd)
        if (start >= 0 && end > start && end <= full.length) {
            val selected = full.substring(start, end)
            if (selected.isNotBlank()) return FieldTarget(node, start, end, selected)
        }
        if (!allowWholeField) return fail("Nothing selected. Select some text, or turn on “Use the whole field” in the app settings.")
        if (full.isBlank()) return fail("That field is empty — nothing to fix.")
        return FieldTarget(node, 0, full.length, full)
    }

    // ── Floating button ──────────────────────────────────────────────────────

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        if (bubble != null) return
        val size = dp(48)
        val view = FrameLayout(this)
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF5B43E6.toInt())
            setStroke(dp(1), 0x55FFFFFF)
        }
        view.contentDescription = "Fix Errors AI. Tap to fix the text, hold for more actions."
        val icon = ImageView(this).apply { setImageResource(R.drawable.ic_bubble) }
        view.addView(icon, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER))
        val spinner = ProgressBar(this).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(Color.WHITE)
            visibility = View.GONE
        }
        view.addView(spinner, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))

        val metrics = resources.displayMetrics
        val params = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.TOP or Gravity.START
        val savedX = Store.bubbleX
        val savedY = Store.bubbleY
        params.x = (if (savedX >= 0) savedX else metrics.widthPixels - size - dp(10)).coerceIn(0, maxOf(0, metrics.widthPixels - size))
        params.y = (if (savedY >= 0) savedY else (metrics.heightPixels * 0.36f).toInt()).coerceIn(0, maxOf(0, metrics.heightPixels - size))

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var longPressed = false
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        val longPress = Runnable {
            if (!dragging) {
                longPressed = true
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                onBubbleLongPress()
            }
        }
        view.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    longPressed = false
                    handler.postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && !longPressed && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                        handler.removeCallbacks(longPress)
                    }
                    if (dragging) {
                        val screen = resources.displayMetrics
                        params.x = (startX + dx).coerceIn(0, maxOf(0, screen.widthPixels - size))
                        params.y = (startY + dy).coerceIn(0, maxOf(0, screen.heightPixels - size))
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    if (dragging) {
                        Store.bubbleX = params.x
                        Store.bubbleY = params.y
                    } else if (!longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                        onBubbleTap()
                    }
                }
            }
            true
        }

        if (runCatching { windowManager.addView(view, params) }.isSuccess) {
            bubble = view
            bubbleIcon = icon
            bubbleSpinner = spinner
            bubbleParams = params
            setWorking(job?.isActive == true)
        }
    }

    private fun hideBubble() {
        bubble?.let { view -> runCatching { windowManager.removeView(view) } }
        bubble = null
        bubbleIcon = null
        bubbleSpinner = null
        bubbleParams = null
    }

    private fun setWorking(working: Boolean) {
        bubbleIcon?.visibility = if (working) View.GONE else View.VISIBLE
        bubbleSpinner?.visibility = if (working) View.VISIBLE else View.GONE
    }

    // ── Status message next to the button ────────────────────────────────────

    private fun showPill(message: String, kind: PillKind, durationMs: Long, onTap: (() -> Unit)? = null) {
        if (instance !== this) return
        removePill()
        val metrics = resources.displayMetrics
        val view = TextView(this).apply {
            text = message
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            maxLines = 5
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = metrics.widthPixels - dp(32)
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(kind.color)
            }
        }
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (onTap == null) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            view.setOnClickListener {
                removePill()
                onTap()
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        // Under the button, or above it when the button sits low on the screen.
        val bubbleY = bubbleParams?.y ?: (metrics.heightPixels * 0.36f).toInt()
        params.y = if (bubbleY > metrics.heightPixels * 0.6f) maxOf(dp(32), bubbleY - dp(120)) else bubbleY + dp(56)
        if (runCatching { windowManager.addView(view, params) }.isSuccess) pill = view
        handler.removeCallbacks(hidePill)
        if (durationMs > 0) handler.postDelayed(hidePill, durationMs)
    }

    private fun removePill() {
        handler.removeCallbacks(hidePill)
        pill?.let { view -> runCatching { windowManager.removeView(view) } }
        pill = null
    }

    // ── Button gestures ──────────────────────────────────────────────────────

    /** Tap: fix spelling and grammar straight away. While working, tap cancels. */
    private fun onBubbleTap() {
        if (job?.isActive == true) {
            job?.cancel()
            return
        }
        val target = capture(Store.settings.autoSelectAll) ?: return
        launchAction(target, Actions.FIX_GRAMMAR, "", null)
    }

    /** Hold: open the full action menu for the field. */
    private fun onBubbleLongPress() {
        if (job?.isActive == true) return
        val target = capture(allowWholeField = true, quiet = true)
        menuTarget = target
        openSheet(if (target != null) ActionsActivity.MODE_MENU else ActionsActivity.MODE_REVIEW, target != null)
    }

    private fun openSheet(mode: String, hasTarget: Boolean) {
        val intent = Intent(this, ActionsActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(ActionsActivity.EXTRA_MODE, mode)
            .putExtra(ActionsActivity.EXTRA_SINK, if (hasTarget) ActionsActivity.SINK_FIELD else ActionsActivity.SINK_CLIPBOARD)
        runCatching { startActivity(intent) }
            .onFailure { showPill("Could not open the action menu.", PillKind.ERROR, 4000) }
    }

    // ── Called by the action panel ───────────────────────────────────────────

    /** The text the open action panel works on. */
    fun menuText(): String? = menuTarget?.original

    /** Runs an action on the field the menu was opened for, after the panel has closed. */
    fun runOnTarget(action: String, context: String) {
        val target = menuTarget
        if (target == null) {
            showPill("The text field is no longer available.", PillKind.ERROR, 4000)
            return
        }
        handler.postDelayed({ launchAction(target, action, context, null) }, 250)
    }

    fun hasPendingRetry(): Boolean = pendingRetry != null

    fun retryWith(override: ModelOverride) {
        val retry = pendingRetry
        if (retry == null) {
            showPill("This retry expired. Run the action again.", PillKind.ERROR, 4000)
            return
        }
        handler.postDelayed({ launchAction(retry.target, retry.action, retry.context, override) }, 250)
    }

    /** Writes a result the user reviewed and edited in the panel. */
    fun applyReviewed(sourceText: String, resultText: String, action: String, tokens: Tokens?, responseTimeMs: Long) {
        val target = menuTarget ?: return
        scope.launch {
            delay(300)
            finish(target, TextOps.matchEdgeWhitespace(target.original, resultText), action, tokens, responseTimeMs, sourceText)
        }
    }

    // ── Running an action ────────────────────────────────────────────────────

    private fun launchAction(target: FieldTarget, action: String, context: String, override: ModelOverride?) {
        job?.cancel()
        pendingRetry = null
        // Lazy, so `job` already points at this coroutine when its body starts.
        val launched = scope.launch(start = CoroutineStart.LAZY) {
            val mine = coroutineContext[Job]
            setWorking(true)
            try {
                if (action != Actions.TRANSLIT) {
                    showPill("Waiting for ${AiClient.firstProviderName(Store.settings, override)}…", PillKind.WORKING, 0)
                }
                val generated = Processor.generate(target.original, action, context, override) { fallback ->
                    handler.post { if (job === mine) showPill("Trying ${fallback.displayName} fallback…", PillKind.WORKING, 0) }
                }
                // A cancel that arrived with the answer still means "leave my text alone".
                ensureActive()
                finish(target, generated.text, action, generated.tokens, generated.responseTimeMs, target.original)
            } catch (error: CancellationException) {
                // Quiet when a newer request replaced this one.
                if (job === mine) showPill("Cancelled — your text was left unchanged.", PillKind.INFO, 3000)
                throw error
            } catch (error: Exception) {
                if (AiClient.isRetryable(error)) {
                    pendingRetry = PendingRetry(target, action, context)
                    showPill("${error.message}\nTap here to retry with another model.", PillKind.ERROR, 15000) {
                        openSheet(ActionsActivity.MODE_RETRY, true)
                    }
                } else {
                    showPill("Error: ${error.message}", PillKind.ERROR, 8000)
                }
            } finally {
                if (job === mine) {
                    setWorking(false)
                    scheduleFocusCheck()
                }
            }
        }
        job = launched
        launched.start()
    }

    private suspend fun finish(target: FieldTarget, fixed: String, action: String, tokens: Tokens?, responseTimeMs: Long, historyOriginal: String) {
        val outcome = applyText(target, fixed)
        Processor.record(historyOriginal, fixed, action, outcome.replaced, outcome.error, tokens, responseTimeMs)
        if (outcome.replaced) {
            val message = Processor.doneMessage(action, target.original, fixed)
            // A message that lists corrections needs longer on screen than a bare "Done!".
            showPill(message, PillKind.SUCCESS, if (message.length > 24) 7000 else 3500)
        } else {
            copyToClipboard(fixed)
            showPill("Not applied: ${outcome.error} The result was copied — paste it where you need it.", PillKind.ERROR, 9000)
        }
    }

    private fun applyText(target: FieldTarget, fixed: String): ApplyOutcome {
        val node = target.node
        if (!runCatching { node.refresh() }.getOrDefault(false)) return ApplyOutcome(false, "the text field is no longer available.")
        val current = fieldText(node)
        var start = target.start
        var end = target.end
        if (end > current.length || current.substring(start, end) != target.original) {
            // The field changed while the AI was working; replace only if the
            // original text can still be found in exactly one place.
            val first = if (target.original.isEmpty()) -1 else current.indexOf(target.original)
            if (first < 0 || current.indexOf(target.original, first + 1) >= 0) {
                return ApplyOutcome(false, "the text changed while the AI was working.")
            }
            start = first
            end = first + target.original.length
        }
        val updated = current.substring(0, start) + fixed + current.substring(end)
        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, updated)
        }
        var replaced = runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments) }.getOrDefault(false)
        if (!replaced) {
            // Some fields refuse "set text" but accept a paste over a selection.
            val selection = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, start)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, end)
            }
            val selected = runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selection) }.getOrDefault(false)
            if (selected) {
                copyToClipboard(fixed)
                replaced = runCatching { node.performAction(AccessibilityNodeInfo.ACTION_PASTE) }.getOrDefault(false)
            }
        }
        if (!replaced) return ApplyOutcome(false, "this field did not accept the text.")
        // Leave the cursor at the end of what was replaced.
        val cursor = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, start + fixed.length)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, start + fixed.length)
        }
        runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, cursor) }
        return ApplyOutcome(true)
    }

    private fun copyToClipboard(text: String) {
        runCatching {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Fix Errors AI", text))
        }
    }
}
