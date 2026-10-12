package com.fitnessapp

import android.app.Application
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.domain.repository.ExerciseRepository
import com.fitnessapp.core.domain.repository.PhotoRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class FitnessApplication : Application() {

    @Inject lateinit var exerciseRepository: ExerciseRepository
    @Inject lateinit var photoRepository: PhotoRepository

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The data was written by a newer build (an older one got installed over it). Nothing may
     * open the database then; [MainActivity] explains instead of showing the app.
     */
    var databaseTooNew = false
        private set

    override fun onCreate() {
        super.onCreate()
        databaseTooNew = FitnessDatabase.isNewerThanApp(this)
        if (!databaseTooNew) {
            appScope.launch { exerciseRepository.ensureSeeded() }
            appScope.launch { photoRepository.restoreFromFiles() }
        }
    }
}
