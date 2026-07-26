package com.oridex.agent.agent

object SafetyPolicy {
    private val highImpactLabel = Regex(
        pattern = """
            (?ix)
            \b(send|submit|post|publish|buy|purchase|pay|delete|remove|share|
            subscribe|unsubscribe|install|allow|grant|transfer|withdraw|book|
            order|confirm|save)\b
            |
            (보내기|전송|제출|게시|발행|구매|결제|주문|삭제|제거|공유|구독|
            구독\s*취소|설치|허용|권한|송금|이체|출금|예약|신청|확정|저장)
        """.trimIndent(),
    )

    fun evaluate(
        action: AgentAction,
        snapshot: ScreenSnapshot,
    ): SafetyDecision {
        if (action.action == "type_text") {
            val node = snapshot.nodes.firstOrNull { it.id == action.targetNodeId }
                ?: return SafetyDecision.Block("입력 대상이 현재 화면에 없습니다.")
            if (!node.editable) {
                return SafetyDecision.Block("선택한 요소는 편집 가능한 입력칸이 아닙니다.")
            }
            if (node.password) {
                return SafetyDecision.Block("비밀번호 필드에는 자동 입력하지 않습니다.")
            }
        }

        if (action.action == "tap") {
            val node = snapshot.nodes.firstOrNull { it.id == action.targetNodeId }
                ?: return SafetyDecision.Block("탭 대상이 현재 화면에 없습니다.")
            val label = listOf(
                node.text,
                node.contentDescription,
                node.viewId,
                action.summary,
            )
                .joinToString(" ")
            if (highImpactLabel.containsMatchIn(label)) {
                return SafetyDecision.Confirm(
                    "외부 효과가 있을 수 있는 '${label.ifBlank { "버튼" }}' 동작입니다.",
                )
            }
        }

        return SafetyDecision.Allow
    }
}
