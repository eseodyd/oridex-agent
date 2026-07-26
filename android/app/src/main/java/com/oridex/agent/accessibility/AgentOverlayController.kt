package com.oridex.agent.accessibility

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.setPadding
import com.oridex.agent.R
import com.oridex.agent.agent.AgentRuntime
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

class AgentOverlayController(
    private val service: AgentAccessibilityService,
) {
    private val windowManager = service.getSystemService(WindowManager::class.java)
    private var statusView: LinearLayout? = null
    private var statusText: TextView? = null
    private var confirmationView: LinearLayout? = null

    fun showRunning(status: String) {
        service.mainExecutor.execute {
            if (confirmationView != null) return@execute
            if (statusView == null) {
                statusView = createStatusView().also {
                    windowManager.addView(it, statusLayoutParams())
                }
            }
            statusText?.text = status
        }
    }

    suspend fun requestConfirmation(message: String): Boolean = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            hideStatus()
            val view = createConfirmationView(
                message = message,
                onApprove = {
                    removeConfirmation()
                    if (continuation.isActive) continuation.resume(true)
                },
                onDeny = {
                    removeConfirmation()
                    if (continuation.isActive) continuation.resume(false)
                },
            )
            confirmationView = view
            windowManager.addView(view, confirmationLayoutParams())
            continuation.invokeOnCancellation { removeConfirmation() }
        }
    }

    fun hideAll() {
        service.mainExecutor.execute {
            hideStatus()
            removeConfirmation()
        }
    }

    private fun createStatusView(): LinearLayout {
        val container = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10))
            background = roundedBackground(Color.argb(242, 38, 45, 66), dp(14).toFloat())
        }
        statusText = TextView(service).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            text = service.getString(R.string.status_idle)
            maxLines = 2
        }
        val stop = Button(service).apply {
            text = service.getString(R.string.overlay_stop)
            isAllCaps = false
            setOnClickListener { AgentRuntime.stop("사용자가 중지했습니다.") }
        }
        container.addView(
            statusText,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        container.addView(
            stop,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        return container
    }

    private fun createConfirmationView(
        message: String,
        onApprove: () -> Unit,
        onDeny: () -> Unit,
    ): LinearLayout {
        return LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16))
            background = roundedBackground(Color.rgb(255, 250, 245), dp(16).toFloat())
            elevation = dp(8).toFloat()

            addView(TextView(service).apply {
                text = service.getString(R.string.confirmation_format, message)
                setTextColor(Color.rgb(35, 35, 40))
                textSize = 16f
            })

            addView(Button(service).apply {
                text = service.getString(R.string.approve)
                isAllCaps = false
                setOnClickListener { onApprove() }
            })

            addView(Button(service).apply {
                text = service.getString(R.string.deny)
                isAllCaps = false
                setTextColor(Color.rgb(179, 38, 30))
                setOnClickListener { onDeny() }
            })
        }
    }

    private fun statusLayoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP
        x = dp(8)
        y = dp(8)
    }

    private fun confirmationLayoutParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP
        x = dp(12)
        y = dp(28)
    }

    private fun hideStatus() {
        statusView?.let { safeRemove(it) }
        statusView = null
        statusText = null
    }

    private fun removeConfirmation() {
        confirmationView?.let { safeRemove(it) }
        confirmationView = null
    }

    private fun safeRemove(view: View) {
        runCatching {
            if (view.isAttachedToWindow) {
                windowManager.removeView(view)
            }
        }
    }

    private fun roundedBackground(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun dp(value: Int): Int =
        (value * service.resources.displayMetrics.density).toInt()
}
