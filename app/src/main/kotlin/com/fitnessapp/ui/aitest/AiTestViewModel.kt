package com.fitnessapp.ui.aitest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Candidate
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ModelStatus { CHECKING, UNAVAILABLE, DOWNLOADABLE, DOWNLOADING, AVAILABLE }

data class AiTestUiState(
    val status: ModelStatus = ModelStatus.CHECKING,
    val modelName: String? = null,
    val tokenLimit: Int? = null,
    val downloadedBytes: Long? = null,
    val prompt: String = SAMPLE_PROMPT,
    val promptTokens: Int? = null,
    val generating: Boolean = false,
    val output: String = "",
    val elapsedMillis: Long? = null,
    /** True when the reply stopped at the output limit instead of finishing. */
    val truncated: Boolean = false,
    val error: String? = null,
)

/**
 * Throwaway screen to find out, on the real phone, whether Gemini Nano is usable and how well
 * it writes a weekly review in Traditional Chinese, before the weekly review is designed.
 */
@HiltViewModel
class AiTestViewModel @Inject constructor() : ViewModel() {

    private val model = Generation.getClient()

    private val _state = MutableStateFlow(AiTestUiState())
    val state: StateFlow<AiTestUiState> = _state.asStateFlow()

    private var generation: Job? = null

    init {
        refreshStatus()
    }

    fun refreshStatus() = launchCatching {
        val status = when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> ModelStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> ModelStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> ModelStatus.DOWNLOADING
            else -> ModelStatus.UNAVAILABLE
        }
        _state.update { it.copy(status = status, error = null) }
        if (status == ModelStatus.AVAILABLE) loadModelInfo()
    }

    private suspend fun loadModelInfo() {
        _state.update { it.copy(modelName = model.getBaseModelName(), tokenLimit = model.getTokenLimit()) }
    }

    fun download() = launchCatching {
        model.download().collect { download ->
            when (download) {
                is DownloadStatus.DownloadStarted ->
                    _state.update { it.copy(status = ModelStatus.DOWNLOADING, downloadedBytes = 0) }
                is DownloadStatus.DownloadProgress ->
                    _state.update { it.copy(status = ModelStatus.DOWNLOADING, downloadedBytes = download.totalBytesDownloaded) }
                is DownloadStatus.DownloadCompleted -> Unit
                is DownloadStatus.DownloadFailed -> _state.update { it.copy(error = describe(download.e)) }
            }
        }
        // The completed event doesn't reliably arrive, and the status can lag behind the
        // download, so wait for the model to report itself ready.
        while (_state.value.error == null && model.checkStatus() != FeatureStatus.AVAILABLE) delay(1_000)
        if (_state.value.error == null) {
            _state.update { it.copy(status = ModelStatus.AVAILABLE, downloadedBytes = null) }
            loadModelInfo()
        }
    }

    fun setPrompt(prompt: String) = _state.update { it.copy(prompt = prompt, promptTokens = null) }

    fun resetPrompt() = setPrompt(SAMPLE_PROMPT)

    fun generate() {
        generation?.cancel()
        generation = launchCatching {
            val request = generateContentRequest(TextPart(_state.value.prompt)) {
                temperature = 0.3f
                maxOutputTokens = MAX_OUTPUT_TOKENS
            }
            _state.update { it.copy(generating = true, output = "", elapsedMillis = null, truncated = false, error = null) }
            val started = System.currentTimeMillis()
            try {
                _state.update { it.copy(promptTokens = model.countTokens(request).totalTokens) }
                model.generateContentStream(request).collect { chunk ->
                    val candidate = chunk.candidates.firstOrNull() ?: return@collect
                    _state.update {
                        it.copy(
                            output = it.output + candidate.text,
                            truncated = it.truncated || candidate.finishReason == Candidate.FinishReason.MAX_TOKENS,
                        )
                    }
                }
            } finally {
                _state.update { it.copy(generating = false, elapsedMillis = System.currentTimeMillis() - started) }
            }
        }
    }

    private fun launchCatching(block: suspend () -> Unit): Job = viewModelScope.launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Anything here is a finding, e.g. AICore missing on this device.
            _state.update { it.copy(error = describe(e)) }
        }
    }

    private fun describe(e: Exception) =
        if (e is GenAiException) "錯誤代碼 ${e.errorCode}：${e.message}" else "${e::class.simpleName}：${e.message}"

    override fun onCleared() {
        model.close()
    }

    private companion object {
        const val MAX_OUTPUT_TOKENS = 512
    }
}

/** A made-up week in the shape the app would hand the model: numbers already computed. */
private val SAMPLE_PROMPT = """
你是重量訓練教練。根據下面這一週的訓練數據，用繁體中文寫一段 100 字以內的總結，再列出 2 到 3 點下週的具體建議。只能使用下面提供的數字，不要自己編造數據。

【本週 10/5–10/11】
訓練 3 次，共 3 小時 25 分（上週 4 次）
- 週一 胸+三頭
- 週三 背+二頭
- 週六 肩
腿這週沒有練。
總訓練量 18,450 kg，比上週少 12%

【各動作最佳組，e1RM 與上週比較】
- 槓鈴臥推 80kg×8，e1RM 100，比上週 +2.5
- 上斜啞鈴臥推 30kg×10，e1RM 40，持平（連續 3 週）
- 滑輪下拉 60kg×10，e1RM 80，比上週 −2.5
- 肩推 40kg×8，e1RM 50，新紀錄

【身體狀態】
體重 72.4 kg，比上週 −0.3 kg
平均睡眠 6 小時 10 分（平常 7 小時）
準備度：良好 1 天、普通 1 天、偏差 1 天

【我寫的感受】
- 週三：睡不好，下拉沒力
- 週六：右肩推的時候有點卡
""".trimIndent()
