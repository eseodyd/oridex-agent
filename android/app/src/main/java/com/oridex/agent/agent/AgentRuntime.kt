package com.oridex.agent.agent

import com.oridex.agent.accessibility.AgentAccessibilityService
import com.oridex.agent.network.PlannerClient
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AgentRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val service = AtomicReference<AgentAccessibilityService?>()
    private val _state = MutableStateFlow(AgentUiState())
    private var runningJob: Job? = null

    val state: StateFlow<AgentUiState> = _state.asStateFlow()

    val isServiceConnected: Boolean
        get() = service.get() != null

    fun bindService(accessibilityService: AgentAccessibilityService) {
        service.set(accessibilityService)
    }

    fun unbindService(accessibilityService: AgentAccessibilityService) {
        service.compareAndSet(accessibilityService, null)
        stop("접근성 서비스 연결이 해제되었습니다.")
    }

    fun start(
        goal: String,
        endpoint: String,
        token: String,
    ) {
        if (runningJob?.isActive == true) {
            stop("새 명령으로 교체합니다.")
        }
        val accessibilityService = service.get()
        if (accessibilityService == null) {
            publish(AgentUiState(error = "접근성 서비스가 연결되지 않았습니다."))
            return
        }

        runningJob = scope.launch {
            runAgent(accessibilityService, goal.trim(), endpoint, token)
        }
    }

    fun stop(reason: String = "중지되었습니다.") {
        runningJob?.cancel(CancellationException(reason))
        runningJob = null
        service.get()?.overlayController?.hideAll()
        publish(AgentUiState(running = false, status = reason))
    }

    private suspend fun runAgent(
        initialService: AgentAccessibilityService,
        goal: String,
        endpoint: String,
        token: String,
    ) {
        val planner = PlannerClient(endpoint, token)
        val sessionId = UUID.randomUUID().toString()
        val history = mutableListOf<HistoryItemDto>()
        val installedApps = withContext(Dispatchers.Main) {
            initialService.installedApps()
        }

        publish(AgentUiState(running = true, status = "명령을 분석합니다.", step = 0))

        try {
            for (step in 0 until MAX_STEPS) {
                val activeService = service.get()
                    ?: throw IllegalStateException("접근성 서비스 연결이 끊겼습니다.")
                val snapshot = withContext(Dispatchers.Main) {
                    activeService.captureSnapshot()
                }

                publish(
                    AgentUiState(
                        running = true,
                        status = "${step + 1}단계 화면을 확인합니다.",
                        step = step + 1,
                    ),
                )

                val action = planner.nextAction(
                    PlanRequestDto(
                        sessionId = sessionId,
                        goal = goal,
                        step = step,
                        screen = snapshot,
                        installedApps = installedApps,
                        history = history.takeLast(MAX_HISTORY),
                    ),
                )

                publish(
                    AgentUiState(
                        running = true,
                        status = action.summary,
                        step = step + 1,
                    ),
                )

                when (action.action) {
                    "finish" -> {
                        finish(action.finalMessage ?: action.summary)
                        return
                    }
                    "fail" -> {
                        fail(action.finalMessage ?: action.summary)
                        return
                    }
                }

                when (val decision = SafetyPolicy.evaluate(action, snapshot)) {
                    SafetyDecision.Allow -> Unit
                    is SafetyDecision.Block -> {
                        fail(decision.reason)
                        return
                    }
                    is SafetyDecision.Confirm -> {
                        val approved = activeService.overlayController.requestConfirmation(
                            "${action.summary}\n${decision.reason}",
                        )
                        if (!approved) {
                            fail("사용자가 위험 가능성이 있는 행동을 거부했습니다.")
                            return
                        }
                    }
                }

                val result = withContext(Dispatchers.Main) {
                    activeService.execute(action)
                }
                history += HistoryItemDto(
                    step = step,
                    action = action.action,
                    summary = action.summary,
                    result = result,
                )

                delay(if (action.action == "wait") WAIT_DELAY_MS else UI_SETTLE_DELAY_MS)
            }

            fail("최대 실행 단계($MAX_STEPS)에 도달해 안전하게 중지했습니다.")
        } catch (cancelled: CancellationException) {
            publish(
                AgentUiState(
                    running = false,
                    status = cancelled.message ?: "중지되었습니다.",
                ),
            )
        } catch (error: Exception) {
            fail(error.message ?: "에이전트 실행 중 오류가 발생했습니다.")
        } finally {
            service.get()?.overlayController?.hideAll()
            runningJob = null
        }
    }

    private fun finish(message: String) {
        publish(AgentUiState(running = false, status = message))
    }

    private fun fail(message: String) {
        publish(
            AgentUiState(
                running = false,
                status = message,
                error = message,
            ),
        )
    }

    private fun publish(newState: AgentUiState) {
        _state.value = newState
        if (newState.running) {
            service.get()?.overlayController?.showRunning(newState.status)
        }
    }

    private const val MAX_STEPS = 20
    private const val MAX_HISTORY = 20
    private const val UI_SETTLE_DELAY_MS = 800L
    private const val WAIT_DELAY_MS = 1_800L
}
