package com.cornerpad.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.hypot

class CornerPadAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var cursorView: CursorPointerView? = null
    private var cursorParams: WindowManager.LayoutParams? = null
    private var padContainer: LinearLayout? = null
    private var padParams: WindowManager.LayoutParams? = null
    private var isMinimized = false

    private var screenWidth = 1080
    private var screenHeight = 2200
    private var cursorX = 360f
    private var cursorY = 640f

    // Synced from your CornerPad calibration settings
    private val cursorSpeed = 2.15f
    private val scrollSpeed = 2.20f
    private val padSizeDp = 188

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        updateScreenBounds()
        cursorX = screenWidth * 0.45f
        cursorY = screenHeight * 0.35f
        attachCursorOverlay()
        attachCornerTrackpad()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Gesture-only control; no private text or passwords are read
    }

    override fun onInterrupt() {
        removeOverlays()
    }

    override fun onDestroy() {
        removeOverlays()
        super.onDestroy()
    }

    private fun updateScreenBounds() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenWidth = bounds.width()
            screenHeight = bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            screenWidth = metrics.widthPixels
            screenHeight = metrics.heightPixels
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun attachCursorOverlay() {
        val sizePx = dp(28)
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cursorX.toInt()
            y = cursorY.toInt()
        }

        val view = CursorPointerView(this, Color.parseColor("#FFFFFF"))
        cursorParams = params
        cursorView = view
        windowManager.addView(view, params)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachCornerTrackpad() {
        val padPx = dp(padSizeDp)
        val params = WindowManager.LayoutParams(
            padPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dp(14)
            y = dp(24)
        }
        padParams = params

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EB0F172A"))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(2), Color.parseColor("#00CDAC"))
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val title = TextView(this).apply {
            text = "CORNER PAD"
            textSize = 10f
            setTextColor(Color.parseColor("#00CDAC"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val bodyWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val minBtn = TextView(this).apply {
            text = "Hide"
            textSize = 10f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1E293B"))
                cornerRadius = dp(8).toFloat()
            }
            setOnClickListener {
                isMinimized = !isMinimized
                bodyWrapper.visibility = if (isMinimized) View.GONE else View.VISIBLE
                cursorView?.visibility = if (isMinimized) View.GONE else View.VISIBLE
                text = if (isMinimized) "Open" else "Hide"
                params.width = if (isMinimized) WindowManager.LayoutParams.WRAP_CONTENT else padPx
                windowManager.updateViewLayout(container, params)
            }
        }

        topRow.addView(title)
        topRow.addView(minBtn)

        val touchArea = TextView(this).apply {
            text = "1-finger: Move / Tap\n2-finger: Scroll"
            textSize = 11f
            setTextColor(Color.parseColor("#94A3B8"))
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(12), dp(6), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF0B1120"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#334155"))
            }
        }

        var mode = 0
        var lastX = 0f
        var lastY = 0f
        var lastTwoY = 0f
        var movedDist = 0f
        var scrollAccum = 0f

        touchArea.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    mode = 1
                    lastX = event.x
                    lastY = event.y
                    movedDist = 0f
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (event.pointerCount >= 2) {
                        mode = 2
                        lastTwoY = (event.getY(0) + event.getY(1)) / 2f
                        scrollAccum = 0f
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (event.pointerCount == 1 && mode == 1) {
                        val dx = (event.x - lastX) * cursorSpeed
                        val dy = (event.y - lastY) * cursorSpeed
                        movedDist += hypot((event.x - lastX).toDouble(), (event.y - lastY).toDouble()).toFloat()
                        lastX = event.x
                        lastY = event.y
                        moveCursor(dx, dy)
                    } else if (event.pointerCount >= 2) {
                        mode = 2
                        val avgY = (event.getY(0) + event.getY(1)) / 2f
                        val deltaY = (avgY - lastTwoY) * scrollSpeed
                        lastTwoY = avgY
                        scrollAccum += deltaY
                        if (abs(scrollAccum) > dp(26)) {
                            performSystemScroll(scrollAccum)
                            scrollAccum = 0f
                        }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (mode == 1 && movedDist < dp(10)) {
                        performSystemTap(cursorX, cursorY, durationMs = 55L)
                    }
                    mode = 0
                }
                MotionEvent.ACTION_CANCEL -> mode = 0
            }
            true
        }

        fun makeActionButton(label: String, accent: Boolean = false, onClick: () -> Unit): Button {
            return Button(this).apply {
                text = label
                textSize = 10f
                isAllCaps = false
                setTextColor(Color.parseColor(if (accent) "#082026" else "#F8FAFC"))
                setPadding(dp(2), dp(4), dp(2), dp(4))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(if (accent) "#00CDAC" else "#131F36"))
                    cornerRadius = dp(10).toFloat()
                    if (!accent) setStroke(dp(1), Color.parseColor("#334155"))
                }
                setOnClickListener { onClick() }
            }
        }

        val clickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, 0)
        }

        val btnLp = LinearLayout.LayoutParams(0, dp(34), 1f).apply {
            setMargins(dp(2), 0, dp(2), 0)
        }

        clickRow.addView(makeActionButton("L-Click", accent = true) {
            performSystemTap(cursorX, cursorY, durationMs = 55L)
        }, btnLp)
        clickRow.addView(makeActionButton("Hold") {
            performSystemTap(cursorX, cursorY, durationMs = 550L)
        }, btnLp)

        navRow.addView(makeActionButton("Back") {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }, btnLp)
        navRow.addView(makeActionButton("Home") {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }, btnLp)
        navRow.addView(makeActionButton("Apps") {
            performGlobalAction(GLOBAL_ACTION_RECENTS)
        }, btnLp)

        bodyWrapper.addView(
            touchArea,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(92)
            ).apply { topMargin = dp(8) }
        )
        bodyWrapper.addView(clickRow)
        bodyWrapper.addView(navRow)

        container.addView(topRow)
        container.addView(bodyWrapper)

        padContainer = container
        windowManager.addView(container, params)
    }

    private fun moveCursor(dx: Float, dy: Float) {
        cursorX = (cursorX + dx).coerceIn(4f, (screenWidth - 8).toFloat())
        cursorY = (cursorY + dy).coerceIn(4f, (screenHeight - 8).toFloat())
        val params = cursorParams ?: return
        val view = cursorView ?: return
        params.x = cursorX.toInt()
        params.y = cursorY.toInt()
        windowManager.updateViewLayout(view, params)
    }

    private fun performSystemTap(x: Float, y: Float, durationMs: Long) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun performSystemScroll(deltaY: Float) {
        val startX = screenWidth * 0.5f
        val startY = screenHeight * 0.52f
        val swipeDistance = (deltaY * 3.2f).coerceIn(-screenHeight * 0.35f, screenHeight * 0.35f)
        val endY = (startY + swipeDistance).coerceIn(120f, screenHeight - 120f)
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(startX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 140L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGesture(gesture, null, null)
    }

    private fun removeOverlays() {
        cursorView?.let { runCatching { windowManager.removeView(it) } }
        padContainer?.let { runCatching { windowManager.removeView(it) } }
        cursorView = null
        padContainer = null
    }

    private class CursorPointerView(
        context: Context,
        private val fillColor: Int
    ) : View(context) {
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0B1120")
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
            strokeJoin = Paint.Join.ROUND
        }
        private val arrowPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            arrowPath.reset()
            arrowPath.moveTo(w * 0.12f, h * 0.08f)
            arrowPath.lineTo(w * 0.78f, h * 0.54f)
            arrowPath.lineTo(w * 0.50f, h * 0.60f)
            arrowPath.lineTo(w * 0.66f, h * 0.90f)
            arrowPath.lineTo(w * 0.52f, h * 0.95f)
            arrowPath.lineTo(w * 0.36f, h * 0.65f)
            arrowPath.lineTo(w * 0.12f, h * 0.80f)
            arrowPath.close()
            canvas.drawPath(arrowPath, fillPaint)
            canvas.drawPath(arrowPath, strokePaint)
        }
    }
}
