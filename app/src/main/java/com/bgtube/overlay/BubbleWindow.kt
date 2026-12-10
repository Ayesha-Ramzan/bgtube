package com.bgtube.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast

/**
 * The floating icon and its short messages, as overlay windows. Main thread only. Every window call
 * is guarded: the user can revoke "draw over other apps" at any moment.
 */
internal class BubbleWindow(private val context: Context, private val onTap: () -> Unit) {

    private val windows = context.getSystemService(WindowManager::class.java)
    private val prefs = context.getSharedPreferences("overlay_bubble", Context.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val size = dp(56)

    private var bubble: View? = null
    private var message: View? = null
    private val removeMessage = Runnable { hideMessage() }

    private val params = overlayParams(size, size).apply { gravity = Gravity.TOP or Gravity.START }

    fun show() {
        if (bubble != null) return
        place()
        val view = createBubble()
        if (add(view, params)) bubble = view
    }

    fun hide() {
        bubble?.let(::remove)
        bubble = null
    }

    fun setBusy(busy: Boolean) {
        bubble?.alpha = if (busy) 0.5f else 1f
    }

    /** Re-applies the remembered spot, e.g. after a rotation. */
    fun reposition() {
        val view = bubble ?: return
        place()
        update(view)
    }

    /** Drawn as our own window: Android drops background toasts when notifications are off. */
    fun showMessage(text: String) {
        hideMessage()
        val view = TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(0xEE222222.toInt())
                cornerRadius = dp(12).toFloat()
            }
        }
        val messageParams = overlayParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        if (add(view, messageParams)) {
            message = view
            handler.postDelayed(removeMessage, MESSAGE_MS)
        } else {
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
        }
    }

    fun dispose() {
        hide()
        hideMessage()
    }

    private fun hideMessage() {
        handler.removeCallbacks(removeMessage)
        message?.let(::remove)
        message = null
    }

    @SuppressLint("ClickableViewAccessibility") // performClick is called for taps.
    private fun createBubble(): View = ImageView(context).apply {
        setImageResource(android.R.drawable.ic_media_play)
        scaleType = ImageView.ScaleType.CENTER
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFFC62828.toInt())
        }
        contentDescription = "Open this video in BGTube"
        setOnClickListener { onTap() }

        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    dragging = dragging || BubblePlacement.isDrag(dx, dy, slop)
                    if (dragging) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        update(view)
                    }
                }
                MotionEvent.ACTION_UP -> if (dragging) settle(view) else view.performClick()
                MotionEvent.ACTION_CANCEL -> if (dragging) settle(view)
            }
            true
        }
    }

    private fun settle(view: View) {
        val metrics = context.resources.displayMetrics
        val position = BubblePlacement.snap(params.x, params.y, metrics.widthPixels, metrics.heightPixels, size)
        prefs.edit()
            .putBoolean(KEY_RIGHT, position.onRight)
            .putFloat(KEY_Y, position.yFraction)
            .apply()
        place()
        update(view)
    }

    private fun place() {
        val position = BubblePosition(
            onRight = prefs.getBoolean(KEY_RIGHT, BubblePlacement.DEFAULT.onRight),
            yFraction = prefs.getFloat(KEY_Y, BubblePlacement.DEFAULT.yFraction),
        )
        val metrics = context.resources.displayMetrics
        val point = BubblePlacement.toPixels(position, metrics.widthPixels, metrics.heightPixels, size)
        params.x = point.x
        params.y = point.y
    }

    private fun overlayParams(width: Int, height: Int) = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Not focusable: the app underneath keeps the keyboard and back button.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    )

    private fun add(view: View, layout: WindowManager.LayoutParams): Boolean = try {
        windows.addView(view, layout)
        true
    } catch (e: RuntimeException) {
        // BadTokenException/SecurityException: permission revoked between check and call.
        false
    }

    private fun update(view: View) {
        // The bubble can be hidden mid-drag (video paused); a removed view must not be updated.
        if (view === bubble && view.isAttachedToWindow) windows.updateViewLayout(view, params)
    }

    private fun remove(view: View) {
        try {
            windows.removeView(view)
        } catch (e: IllegalArgumentException) {
            // The system already took the window away.
        }
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    private companion object {
        const val KEY_RIGHT = "on_right"
        const val KEY_Y = "y_fraction"
        const val MESSAGE_MS = 3_500L
    }
}
