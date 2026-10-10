package com.fitnessapp.ai

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

enum class CoachStatus { UNAVAILABLE, DOWNLOADABLE, DOWNLOADING, AVAILABLE }

/** The on-device language model, behind an interface so it can be swapped or faked. */
interface CoachEngine {
    suspend fun status(): CoachStatus

    /** Downloads the model, emitting the bytes downloaded so far; completes once it is ready to use. */
    fun download(): Flow<Long>

    /** Emits the reply so far as it is written. */
    fun generate(prompt: String): Flow<String>
}

/** Gemini Nano through ML Kit's Prompt API: free, offline, and only on phones that ship AICore. */
@Singleton
class GeminiNanoCoach @Inject constructor() : CoachEngine {

    private val model by lazy { Generation.getClient() }

    override suspend fun status(): CoachStatus = try {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> CoachStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> CoachStatus.DOWNLOADABLE
            FeatureStatus.DOWNLOADING -> CoachStatus.DOWNLOADING
            else -> CoachStatus.UNAVAILABLE
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        CoachStatus.UNAVAILABLE
    }

    override fun download(): Flow<Long> = flow {
        model.download().collect { download ->
            when (download) {
                is DownloadStatus.DownloadProgress -> emit(download.totalBytesDownloaded)
                is DownloadStatus.DownloadFailed -> throw download.e
                else -> Unit
            }
        }
        // The completed event doesn't reliably arrive, and the status can lag behind the download.
        while (model.checkStatus() != FeatureStatus.AVAILABLE) delay(1_000)
    }

    override fun generate(prompt: String): Flow<String> = flow {
        val request = generateContentRequest(TextPart(prompt)) {
            temperature = 0.2f
            maxOutputTokens = MAX_OUTPUT_TOKENS
        }
        var reply = ""
        model.generateContentStream(request).collect { chunk ->
            reply += chunk.candidates.firstOrNull()?.text.orEmpty()
            emit(reply)
        }
    }

    private companion object {
        const val MAX_OUTPUT_TOKENS = 512
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class CoachModule {
    @Binds
    abstract fun bindCoachEngine(impl: GeminiNanoCoach): CoachEngine
}
