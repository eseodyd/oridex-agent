package com.oridex.agent.agent

import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyPolicyTest {
    @Test
    fun `send button requires confirmation`() {
        val snapshot = snapshot(
            UiNodeDto(
                id = "0/1",
                text = "보내기",
                contentDescription = "",
                viewId = "send_button",
                className = "android.widget.Button",
                bounds = RectDto(0, 0, 100, 100),
                clickable = true,
                editable = false,
                scrollable = false,
                enabled = true,
                password = false,
            ),
        )

        val decision = SafetyPolicy.evaluate(
            AgentAction(
                action = "tap",
                targetNodeId = "0/1",
                summary = "메시지를 보냅니다.",
            ),
            snapshot,
        )

        assertTrue(decision is SafetyDecision.Confirm)
    }

    @Test
    fun `password text entry is blocked`() {
        val snapshot = snapshot(
            UiNodeDto(
                id = "0/2",
                text = "[REDACTED]",
                contentDescription = "password",
                viewId = "password",
                className = "android.widget.EditText",
                bounds = RectDto(0, 0, 100, 100),
                clickable = true,
                editable = true,
                scrollable = false,
                enabled = true,
                password = true,
            ),
        )

        val decision = SafetyPolicy.evaluate(
            AgentAction(
                action = "type_text",
                targetNodeId = "0/2",
                text = "secret",
                summary = "비밀번호를 입력합니다.",
            ),
            snapshot,
        )

        assertTrue(decision is SafetyDecision.Block)
    }

    @Test
    fun `scroll is allowed`() {
        val decision = SafetyPolicy.evaluate(
            AgentAction(
                action = "scroll",
                direction = "down",
                summary = "아래로 스크롤합니다.",
            ),
            snapshot(),
        )

        assertTrue(decision is SafetyDecision.Allow)
    }

    private fun snapshot(vararg nodes: UiNodeDto) = ScreenSnapshot(
        packageName = "example.app",
        width = 1080,
        height = 2400,
        nodes = nodes.toList(),
    )
}
