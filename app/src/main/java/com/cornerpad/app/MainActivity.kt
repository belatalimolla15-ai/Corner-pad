package com.cornerpad.app

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var overlayStatusText: TextView
    private lateinit var accessStatusText: TextView
    private var autoPromptShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B1120"))
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }

        val heading = TextView(this).apply {
            text = "CornerPad PC Mouse"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }

        val subtitle = TextView(this).apply {
            text = "Allow Overlay + Accessibility access so the PC cursor can click any button and scroll inside every app on your phone."
            textSize = 14f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, dp(10), 0, dp(24))
        }

        overlayStatusText = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(8), 0, dp(8))
        }

        val overlayBtn = styledButton("1. Allow Display Over Other Apps") {
            openOverlayPermission()
        }

        accessStatusText = TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(20), 0, dp(8))
        }

        val accessBtn = styledButton("2. Turn On Full Mobile Control (Accessibility)") {
            openAccessibilityPermission()
        }

        val startHomeBtn = styledButton("Use Mouse Everywhere Now", secondary = true) {
            moveTaskToBack(true)
        }

        root.addView(heading)
        root.addView(subtitle)
        root.addView(overlayStatusText)
        root.addView(overlayBtn)
        root.addView(accessStatusText)
        root.addView(accessBtn)
        root.addView(
            startHomeBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(24) }
        )

        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        val hasOverlay = Settings.canDrawOverlays(this)
        val hasAccessibility = isAccessibilityEnabled()
        refreshPermissionStatus(hasOverlay, hasAccessibility)

        // Automatically prompt for required mobile control permissions right on app open
        if (!autoPromptShown) {
            autoPromptShown = true
            when {
                !hasOverlay -> showAutoPermissionDialog(
                    title = "Step 1 of 2: Allow Floating Overlay",
                    message = "CornerPad needs 'Display over other apps' permission so the PC cursor and corner trackpad stay visible on every screen.",
                    positiveLabel = "Allow Now"
                ) { openOverlayPermission() }

                !hasAccessibility -> showAutoPermissionDialog(
                    title = "Step 2 of 2: Allow Mobile Control",
                    message = "Turn on 'CornerPad PC Mouse' inside Android Accessibility Settings so the cursor can click buttons, long-press, and scroll across all apps.",
                    positiveLabel = "Open Accessibility"
                ) { openAccessibilityPermission() }
            }
        } else if (hasOverlay && !hasAccessibility) {
            // User just returned after granting Overlay -> immediately prompt Step 2
            showAutoPermissionDialog(
                title = "Step 2 of 2: Turn On Accessibility Control",
                message = "Overlay is ready! Now enable 'CornerPad PC Mouse' in Installed Apps / Downloaded Apps to click anywhere on your phone.",
                positiveLabel = "Enable Now"
            ) { openAccessibilityPermission() }
        }
    }

    private fun openOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun openAccessibilityPermission() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabledServices.contains(
            "$packageName/${CornerPadAccessibilityService::class.java.name}"
        ) || enabledServices.contains("$packageName/.CornerPadAccessibilityService")
    }

    private fun showAutoPermissionDialog(
        title: String,
        message: String,
        positiveLabel: String,
        onConfirm: () -> Unit
    ) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setCancelable(true)
            .setPositiveButton(positiveLabel) { _, _ -> onConfirm() }
            .setNegativeButton("Later", null)
            .show()
    }

    private fun refreshPermissionStatus(hasOverlay: Boolean, hasAccessibility: Boolean) {
        overlayStatusText.text = if (hasOverlay) {
            "1. Overlay Permission: Granted"
        } else {
            "1. Overlay Permission: Required"
        }
        overlayStatusText.setTextColor(
            Color.parseColor(if (hasOverlay) "#00CDAC" else "#F59E0B")
        )

        accessStatusText.text = if (hasAccessibility) {
            "2. Full Mobile Control (Accessibility): Active everywhere"
        } else {
            "2. Full Mobile Control (Accessibility): Off — enable CornerPad PC Mouse"
        }
        accessStatusText.setTextColor(
            Color.parseColor(if (hasAccessibility) "#00CDAC" else "#F59E0B")
        )
    }

    private fun styledButton(
        label: String,
        secondary: Boolean = false,
        onClick: () -> Unit
    ): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(if (secondary) "#E2E8F0" else "#082026"))
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (secondary) "#131F36" else "#00CDAC"))
                cornerRadius = dp(14).toFloat()
                if (secondary) {
                    setStroke(dp(1), Color.parseColor("#334155"))
                }
            }
            setOnClickListener { onClick() }
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()
}
