package com.oridex.agent.agent

import kotlinx.serialization.Serializable

@Serializable
data class RectDto(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

@Serializable
data class UiNodeDto(
    val id: String,
    val text: String,
    val contentDescription: String,
    val viewId: String,
    val className: String,
    val bounds: RectDto,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val enabled: Boolean,
    val password: Boolean,
)

@Serializable
data class ScreenSnapshot(
    val packageName: String,
    val width: Int,
    val height: Int,
    val nodes: List<UiNodeDto>,
)

@Serializable
data class InstalledAppDto(
    val label: String,
    val packageName: String,
)

@Serializable
data class HistoryItemDto(
    val step: Int,
    val action: String,
    val summary: String,
    val result: String,
)

@Serializable
data class PlanRequestDto(
    val sessionId: String,
    val goal: String,
    val step: Int,
    val screen: ScreenSnapshot,
    val installedApps: List<InstalledAppDto>,
    val history: List<HistoryItemDto>,
)

@Serializable
data class AgentAction(
    val action: String,
    val targetNodeId: String? = null,
    val text: String? = null,
    val packageName: String? = null,
    val direction: String? = null,
    val summary: String,
    val finalMessage: String? = null,
)

data class AgentUiState(
    val running: Boolean = false,
    val status: String = "대기 중",
    val step: Int = 0,
    val error: String? = null,
)

sealed interface SafetyDecision {
    data object Allow : SafetyDecision

    data class Confirm(val reason: String) : SafetyDecision

    data class Block(val reason: String) : SafetyDecision
}
