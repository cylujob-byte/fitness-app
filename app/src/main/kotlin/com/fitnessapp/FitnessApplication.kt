package com.fitnessapp

import android.app.Application
import com.fitnessapp.core.domain.repository.ExerciseRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FitnessApplication : Application() {

    @Inject lateinit var exerciseRepository: ExerciseRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch { exerciseRepository.ensureSeeded() }
    }
}
