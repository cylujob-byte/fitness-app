package com.fitnessapp.core.data.di

import android.content.Context
import androidx.room.Room
import com.fitnessapp.core.data.db.ExerciseDao
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.SetupDao
import com.fitnessapp.core.data.health.HealthConnectRepository
import com.fitnessapp.core.data.health.WorkoutHealthSyncImpl
import com.fitnessapp.core.data.repository.BodyWeightRepositoryImpl
import com.fitnessapp.core.data.repository.ExerciseRepositoryImpl
import com.fitnessapp.core.data.repository.PhotoRepositoryImpl
import com.fitnessapp.core.data.repository.ProgramRepositoryImpl
import com.fitnessapp.core.data.repository.WeeklyReviewRepositoryImpl
import com.fitnessapp.core.data.repository.WorkoutRepositoryImpl
import com.fitnessapp.core.domain.repository.BodyWeightRepository
import com.fitnessapp.core.domain.repository.ExerciseRepository
import com.fitnessapp.core.domain.repository.HealthRepository
import com.fitnessapp.core.domain.repository.PhotoRepository
import com.fitnessapp.core.domain.repository.ProgramRepository
import com.fitnessapp.core.domain.repository.WeeklyReviewRepository
import com.fitnessapp.core.domain.repository.WorkoutHealthSync
import com.fitnessapp.core.domain.repository.WorkoutRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FitnessDatabase =
        Room.databaseBuilder(context, FitnessDatabase::class.java, FitnessDatabase.NAME).build()

    @Provides
    fun provideExerciseDao(db: FitnessDatabase): ExerciseDao = db.exerciseDao()

    @Provides
    fun provideSetupDao(db: FitnessDatabase): SetupDao = db.setupDao()
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindExerciseRepository(impl: ExerciseRepositoryImpl): ExerciseRepository

    @Binds
    @Singleton
    abstract fun bindWorkoutRepository(impl: WorkoutRepositoryImpl): WorkoutRepository

    @Binds
    @Singleton
    abstract fun bindProgramRepository(impl: ProgramRepositoryImpl): ProgramRepository

    @Binds
    @Singleton
    abstract fun bindHealthRepository(impl: HealthConnectRepository): HealthRepository

    @Binds
    @Singleton
    abstract fun bindPhotoRepository(impl: PhotoRepositoryImpl): PhotoRepository

    @Binds
    @Singleton
    abstract fun bindBodyWeightRepository(impl: BodyWeightRepositoryImpl): BodyWeightRepository

    @Binds
    @Singleton
    abstract fun bindWorkoutHealthSync(impl: WorkoutHealthSyncImpl): WorkoutHealthSync

    @Binds
    @Singleton
    abstract fun bindWeeklyReviewRepository(impl: WeeklyReviewRepositoryImpl): WeeklyReviewRepository
}
