package com.oridex.agent

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.oridex.agent.agent.AgentRuntime
import com.oridex.agent.data.AppPreferences
import com.oridex.agent.databinding.ActivityMainBinding
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var preferences: AppPreferences

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS,
            )
            matches?.firstOrNull()?.let { binding.goal.setText(it) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = AppPreferences(this)

        binding.serverUrl.setText(preferences.serverUrl)
        binding.serverToken.setText(preferences.serverToken)

        binding.enableAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.voiceInput.setOnClickListener { startVoiceInput() }
        binding.startAgent.setOnClickListener { startAgent() }
        binding.stopAgent.setOnClickListener {
            AgentRuntime.stop("앱에서 중지했습니다.")
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                AgentRuntime.state.collect { state ->
                    binding.status.text = buildString {
                        append(state.status)
                        if (state.running) append("\n현재 ${state.step}단계")
                    }
                    binding.startAgent.isEnabled = !state.running
                    binding.stopAgent.isEnabled = state.running
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        binding.enableAccessibility.text = if (AgentRuntime.isServiceConnected) {
            getString(R.string.accessibility_connected)
        } else {
            getString(R.string.enable_accessibility)
        }
    }

    private fun startAgent() {
        val goal = binding.goal.text?.toString().orEmpty().trim()
        val serverUrl = binding.serverUrl.text?.toString().orEmpty().trim()
        val token = binding.serverToken.text?.toString().orEmpty()

        when {
            !AgentRuntime.isServiceConnected -> {
                toast(R.string.accessibility_required)
                return
            }
            goal.isBlank() -> {
                toast(R.string.goal_required)
                return
            }
            serverUrl.isBlank() -> {
                toast(R.string.server_required)
                return
            }
        }

        preferences.serverUrl = serverUrl
        preferences.serverToken = token
        AgentRuntime.start(goal, serverUrl, token)
    }

    private fun startVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.KOREA.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, "휴대폰에서 실행할 명령을 말해주세요.")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            toast(R.string.voice_unavailable)
        }
    }

    private fun toast(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
