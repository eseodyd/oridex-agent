package com.oridex.agent.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.oridex.agent.agent.AgentAction
import com.oridex.agent.agent.AgentRuntime
import com.oridex.agent.agent.InstalledAppDto
import com.oridex.agent.agent.RectDto
import com.oridex.agent.agent.ScreenSnapshot
import com.oridex.agent.agent.UiNodeDto
import java.util.Locale

class AgentAccessibilityService : AccessibilityService() {
    lateinit var overlayController: AgentOverlayController
        private set

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayController = AgentOverlayController(this)
        current = this
        AgentRuntime.bindService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() {
        AgentRuntime.stop("접근성 서비스가 중단되었습니다.")
    }

    override fun onDestroy() {
        if (::overlayController.isInitialized) {
            overlayController.hideAll()
        }
        AgentRuntime.unbindService(this)
        if (current === this) current = null
        super.onDestroy()
    }

    fun captureSnapshot(): ScreenSnapshot {
        val metrics = resources.displayMetrics
        val root = rootInActiveWindow
        if (root == null) {
            return ScreenSnapshot(
                packageName = "",
                width = metrics.widthPixels,
                height = metrics.heightPixels,
                nodes = emptyList(),
            )
        }

        val nodes = ArrayList<UiNodeDto>(MAX_NODES)
        collectNodes(root, "0", 0, nodes)
        return ScreenSnapshot(
            packageName = root.packageName?.toString().orEmpty(),
            width = metrics.widthPixels,
            height = metrics.heightPixels,
            nodes = nodes,
        )
    }

    fun installedApps(): List<InstalledAppDto> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, 0)
        }

        return activities
            .map {
                InstalledAppDto(
                    label = sanitize(it.loadLabel(packageManager)?.toString()),
                    packageName = it.activityInfo.packageName,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
            .take(MAX_APPS)
    }

    fun execute(action: AgentAction): String {
        return when (action.action) {
            "open_app" -> openApp(action.packageName)
            "tap" -> tapNode(action.targetNodeId)
            "type_text" -> typeText(action.targetNodeId, action.text)
            "scroll" -> scroll(action.targetNodeId, action.direction)
            "back" -> globalAction(GLOBAL_ACTION_BACK, "뒤로가기를 실행했습니다.")
            "home" -> globalAction(GLOBAL_ACTION_HOME, "홈으로 이동했습니다.")
            "wait" -> "화면 변경을 기다립니다."
            else -> throw IllegalArgumentException("지원하지 않는 행동: ${action.action}")
        }
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        id: String,
        depth: Int,
        destination: MutableList<UiNodeDto>,
    ) {
        if (destination.size >= MAX_NODES || depth > MAX_DEPTH) return

        if (depth == 0 || node.isVisibleToUser) {
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val password = node.isPassword
            destination += UiNodeDto(
                id = id,
                text = if (password) "[REDACTED]" else sanitize(node.text?.toString()),
                contentDescription = sanitize(node.contentDescription?.toString()),
                viewId = sanitize(node.viewIdResourceName),
                className = sanitize(node.className?.toString()),
                bounds = RectDto(bounds.left, bounds.top, bounds.right, bounds.bottom),
                clickable = node.isClickable,
                editable = node.isEditable ||
                    node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT },
                scrollable = node.isScrollable,
                enabled = node.isEnabled,
                password = password,
            )
        }

        for (index in 0 until node.childCount) {
            if (destination.size >= MAX_NODES) return
            node.getChild(index)?.let { child ->
                collectNodes(child, "$id/$index", depth + 1, destination)
            }
        }
    }

    private fun openApp(packageName: String?): String {
        require(!packageName.isNullOrBlank()) { "실행할 패키지 이름이 없습니다." }
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: throw IllegalStateException("앱을 실행할 수 없습니다: $packageName")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launchIntent)
        return "$packageName 앱을 열었습니다."
    }

    private fun tapNode(nodeId: String?): String {
        val node = resolveNode(nodeId)
            ?: throw IllegalStateException("탭할 화면 요소를 찾지 못했습니다.")
        if (!node.isEnabled) {
            throw IllegalStateException("선택한 화면 요소가 비활성화되어 있습니다.")
        }

        var candidate: AccessibilityNodeInfo? = node
        repeat(MAX_PARENT_SEARCH) {
            if (candidate?.isClickable == true &&
                candidate?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
            ) {
                return "화면 요소를 눌렀습니다."
            }
            candidate = candidate?.parent
        }

        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.isEmpty) {
            throw IllegalStateException("화면 요소의 위치를 확인할 수 없습니다.")
        }
        val accepted = dispatchTap(bounds.centerX().toFloat(), bounds.centerY().toFloat())
        if (!accepted) throw IllegalStateException("탭 제스처가 거부되었습니다.")
        return "화면 요소 위치를 눌렀습니다."
    }

    private fun typeText(nodeId: String?, text: String?): String {
        require(text != null) { "입력할 텍스트가 없습니다." }
        val node = resolveNode(nodeId)
            ?: throw IllegalStateException("입력할 화면 요소를 찾지 못했습니다.")
        if (node.isPassword) {
            throw SecurityException("비밀번호 필드에는 자동 입력하지 않습니다.")
        }
        if (!node.isEditable &&
            node.actionList.none { it.id == AccessibilityNodeInfo.ACTION_SET_TEXT }
        ) {
            throw IllegalStateException("선택한 요소는 편집 가능한 입력칸이 아닙니다.")
        }

        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val arguments = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text.take(MAX_TEXT_LENGTH),
            )
        }
        if (!node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)) {
            throw IllegalStateException("텍스트 입력이 거부되었습니다.")
        }
        return "텍스트를 입력했습니다."
    }

    private fun scroll(nodeId: String?, direction: String?): String {
        val target = resolveNode(nodeId) ?: findFirstScrollable(rootInActiveWindow)
        val forward = direction != "up"
        val action = if (forward) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }
        if (target?.performAction(action) == true) {
            return if (forward) "아래로 스크롤했습니다." else "위로 스크롤했습니다."
        }

        val metrics = resources.displayMetrics
        val x = metrics.widthPixels * 0.5f
        val startY = if (forward) metrics.heightPixels * 0.75f else metrics.heightPixels * 0.3f
        val endY = if (forward) metrics.heightPixels * 0.3f else metrics.heightPixels * 0.75f
        val path = Path().apply {
            moveTo(x, startY)
            lineTo(x, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 400))
            .build()
        if (!dispatchGesture(gesture, null, null)) {
            throw IllegalStateException("스크롤 제스처가 거부되었습니다.")
        }
        return if (forward) "아래로 스크롤했습니다." else "위로 스크롤했습니다."
    }

    private fun resolveNode(nodeId: String?): AccessibilityNodeInfo? {
        if (nodeId.isNullOrBlank()) return null
        var node = rootInActiveWindow ?: return null
        val parts = nodeId.split("/")
        if (parts.firstOrNull() != "0") return null
        for (part in parts.drop(1)) {
            val index = part.toIntOrNull() ?: return null
            node = node.getChild(index) ?: return null
        }
        return node
    }

    private fun findFirstScrollable(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (node.isScrollable && node.isVisibleToUser) return node
            for (index in 0 until node.childCount) {
                node.getChild(index)?.let(queue::addLast)
            }
        }
        return null
    }

    private fun dispatchTap(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun globalAction(action: Int, successMessage: String): String {
        if (!performGlobalAction(action)) {
            throw IllegalStateException("Android 전역 동작이 거부되었습니다.")
        }
        return successMessage
    }

    private fun sanitize(value: String?): String =
        value.orEmpty()
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_NODE_TEXT)

    companion object {
        @Volatile
        var current: AgentAccessibilityService? = null
            private set

        private const val MAX_NODES = 220
        private const val MAX_APPS = 250
        private const val MAX_DEPTH = 20
        private const val MAX_PARENT_SEARCH = 8
        private const val MAX_NODE_TEXT = 300
        private const val MAX_TEXT_LENGTH = 1_000
    }
}
