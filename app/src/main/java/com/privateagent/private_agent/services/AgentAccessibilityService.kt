package com.privateagent.private_agent.services

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.graphics.scale
import com.privateagent.private_agent.data.model.ScreenNode
import com.privateagent.private_agent.data.model.TaskStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

class AgentAccessibilityService : AccessibilityService() {

    private var recordingMacro = false
    private val recordedSteps = mutableListOf<TaskStep>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!recordingMacro || event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg == packageName) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                val src = event.source ?: return
                val bounds = Rect()
                src.getBoundsInScreen(bounds)
                val label = (src.text ?: src.contentDescription ?: src.viewIdResourceName ?: "").toString()
                recordedSteps.add(
                    TaskStep(
                        action = "click",
                        target = label.ifBlank { null },
                        x = bounds.centerX(),
                        y = bounds.centerY(),
                        packageName = pkg,
                        thought = "Recorded click on $label"
                    )
                )
            }
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                val typed = event.text.joinToString(" ").trim()
                if (typed.isNotBlank()) {
                    recordedSteps.add(
                        TaskStep(
                            action = "type",
                            text = typed,
                            packageName = pkg,
                            thought = "Recorded typing"
                        )
                    )
                }
            }
            else -> Unit
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onDestroy() {
        if (instanceRef?.get() === this) {
            instanceRef = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun startMacroRecording() {
        recordedSteps.clear()
        recordingMacro = true
    }

    fun stopMacroRecording(): List<TaskStep> {
        recordingMacro = false
        val copy = recordedSteps.toList()
        recordedSteps.clear()
        return copy
    }

    fun dumpScreenNodes(): List<ScreenNode> {
        val root = rootInActiveWindow ?: return emptyList()
        val nodes = mutableListOf<ScreenNode>()
        collectNodes(root, nodes, 0)
        return nodes
    }

    fun dumpScreenSummary(maxNodes: Int = 60): String {
        val nodes = dumpScreenNodes()
            .filter { it.label.isNotBlank() || it.clickable || it.editable || it.scrollable }
            .take(maxNodes)
        if (nodes.isEmpty()) return "Screen hierarchy unavailable or empty."
        val pkg = rootInActiveWindow?.packageName?.toString() ?: "unknown"
        val sb = StringBuilder("Active app: $pkg\n")
        nodes.forEachIndexed { idx, n ->
            val flags = buildList {
                if (n.clickable) add("click")
                if (n.editable) add("edit")
                if (n.scrollable) add("scroll")
            }.joinToString(",")
            sb.append("[$idx] \"${n.label.take(48)}\" ($flags) @(${n.centerX},${n.centerY})\n")
        }
        return sb.toString()
    }

    suspend fun captureScreenBitmap(maxDim: Int = 1024): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { cont ->
            runCatching {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            val bmp = runCatching {
                                val hwBuffer = screenshot.hardwareBuffer
                                try {
                                    val wrapped = Bitmap.wrapHardwareBuffer(hwBuffer, screenshot.colorSpace)
                                    val soft = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                                    wrapped?.recycle()
                                    soft?.let { scaleDown(it, maxDim) }
                                } finally {
                                    hwBuffer.close()
                                }
                            }.getOrNull()
                            if (cont.isActive) cont.resume(bmp)
                        }

                        override fun onFailure(errorCode: Int) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                )
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).coerceAtLeast(1)
        val out = src.scale(
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1)
        )
        if (out !== src) src.recycle()
        return out
    }

    fun clickAt(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 80)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun clickByText(query: String): Boolean {
        val match = dumpScreenNodes().firstOrNull {
            it.label.contains(query, ignoreCase = true)
        } ?: return false
        return clickAt(match.centerX.toFloat(), match.centerY.toFloat())
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long = 320L): Boolean {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun scroll(direction: String): Boolean {
        val dm = resources.displayMetrics
        val cx = dm.widthPixels / 2f
        val h = dm.heightPixels.toFloat()
        return when (direction.lowercase()) {
            "up" -> swipe(cx, h * 0.30f, cx, h * 0.78f)
            "left" -> swipe(dm.widthPixels * 0.80f, h / 2f, dm.widthPixels * 0.20f, h / 2f)
            "right" -> swipe(dm.widthPixels * 0.20f, h / 2f, dm.widthPixels * 0.80f, h / 2f)
            else -> swipe(cx, h * 0.78f, cx, h * 0.30f)
        }
    }

    fun typeIntoFocused(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findEditableNode(root) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun pressBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)
    fun pressHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun pressRecents(): Boolean = performGlobalAction(GLOBAL_ACTION_RECENTS)
    fun openNotifications(): Boolean = performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)

    private fun collectNodes(node: AccessibilityNodeInfo?, out: MutableList<ScreenNode>, depth: Int) {
        if (node == null || depth > 18 || out.size >= 140) return
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val viewId = node.viewIdResourceName.orEmpty()
        if (text.isNotBlank() || desc.isNotBlank() || node.isClickable || node.isEditable || node.isScrollable) {
            out.add(
                ScreenNode(
                    text = text,
                    contentDescription = desc,
                    className = node.className?.toString().orEmpty(),
                    viewId = viewId,
                    clickable = node.isClickable,
                    editable = node.isEditable,
                    scrollable = node.isScrollable,
                    left = rect.left,
                    top = rect.top,
                    right = rect.right,
                    bottom = rect.bottom
                )
            )
        }
        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), out, depth + 1)
        }
    }

    private fun findEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isFocused) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditableNode(child)
            if (found != null) return found
        }
        if (node.isEditable) return node
        return null
    }

    companion object {
        private var instanceRef: WeakReference<AgentAccessibilityService>? = null
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun instance(): AgentAccessibilityService? = instanceRef?.get()
    }
}
