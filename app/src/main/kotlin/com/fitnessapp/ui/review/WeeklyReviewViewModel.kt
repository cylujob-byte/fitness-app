package com.fitnessapp.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitnessapp.ai.CoachEngine
import com.fitnessapp.ai.CoachStatus
import com.fitnessapp.core.domain.calc.ReviewText
import com.fitnessapp.core.domain.calc.WeeklyStats
import com.fitnessapp.core.domain.repository.SavedReview
import com.fitnessapp.core.domain.repository.WeeklyReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class WeeklyReviewUiState(
    val weekStart: LocalDate,
    val isCurrentWeek: Boolean,
    /** Null while loading. */
    val stats: WeeklyStats? = null,
    /** Null while it's being checked. */
    val coach: CoachStatus? = null,
    val downloadedBytes: Long? = null,
    /** The reply so far while the model is writing. */
    val draft: String? = null,
    val error: String? = null,
)

@HiltViewModel
class WeeklyReviewViewModel @Inject constructor(
    private val repository: WeeklyReviewRepository,
    private val coach: CoachEngine,
) : ViewModel() {

    private val currentWeek = WeeklyStats.weekStartOf(LocalDate.now())

    private val _state = MutableStateFlow(WeeklyReviewUiState(currentWeek, isCurrentWeek = true))
    val state: StateFlow<WeeklyReviewUiState> = _state.asStateFlow()

    private val week = MutableStateFlow(currentWeek)

    @OptIn(ExperimentalCoroutinesApi::class)
    val saved: StateFlow<SavedReview?> = week.flatMapLatest { repository.observeSaved(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var job: Job? = null

    init {
        load()
        viewModelScope.launch { _state.update { it.copy(coach = coach.status()) } }
    }

    /** [delta] weeks earlier (negative) or later; never past the current week. */
    fun moveWeek(delta: Long) {
        val target = week.value.plusWeeks(delta)
        if (target.isAfter(currentWeek)) return
        job?.cancel()
        week.value = target
        _state.update { WeeklyReviewUiState(target, isCurrentWeek = target == currentWeek, coach = it.coach) }
        load()
    }

    private fun load() {
        val target = week.value
        viewModelScope.launch {
            val stats = repository.stats(target)
            _state.update { if (it.weekStart == target) it.copy(stats = stats) else it }
        }
    }

    fun downloadModel() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(coach = CoachStatus.DOWNLOADING, downloadedBytes = 0, error = null) }
            try {
                coach.download().collect { bytes -> _state.update { it.copy(downloadedBytes = bytes) } }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = "模型下載失敗：${e.message}") }
            }
            _state.update { it.copy(coach = coach.status(), downloadedBytes = null) }
        }
    }

    /** Writes the week's review with the model, or with the template when the model can't be used. */
    fun generate() {
        val target = week.value
        job?.cancel()
        job = viewModelScope.launch {
            // Recomputed so a workout finished since the screen opened is included.
            val stats = repository.stats(target)
            _state.update { it.copy(stats = stats, error = null) }
            if (stats.sessions.isEmpty()) return@launch

            val status = coach.status()
            _state.update { it.copy(coach = status) }
            val written: ReviewText? = if (status == CoachStatus.AVAILABLE) {
                try {
                    var reply = ""
                    _state.update { it.copy(draft = "") }
                    coach.generate(stats.prompt(inProgress = target == currentWeek)).collect { text ->
                        reply = text
                        _state.update { it.copy(draft = text) }
                    }
                    ReviewText.parse(reply).takeIf { it.summary.isNotBlank() }
                } catch (e: CancellationException) {
                    _state.update { it.copy(draft = null) }
                    throw e
                } catch (e: Exception) {
                    _state.update { it.copy(error = "AI 產生失敗，改用固定句型：${e.message}") }
                    null
                }
            } else {
                null
            }
            repository.save(target, written ?: stats.templateReview(), byAi = written != null)
            _state.update { it.copy(draft = null) }
        }
    }
}
