package com.fitnessapp.core.data.repository

import android.content.Context
import android.net.Uri
import com.fitnessapp.core.data.db.BodyPhotoEntity
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.model.BodyPhoto
import com.fitnessapp.core.domain.repository.PhotoRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

internal class PhotoRepositoryImpl @Inject constructor(
    db: FitnessDatabase,
    @ApplicationContext private val context: Context,
) : PhotoRepository {

    private val dao = db.photoDao()

    override fun observePhotos(): Flow<List<BodyPhoto>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun add(uri: String, takenAt: Long, sessionId: String?, zoomRatio: Float) {
        dao.upsert(
            BodyPhotoEntity(
                id = UUID.randomUUID().toString(),
                uri = uri,
                takenAt = takenAt,
                sessionId = sessionId,
                zoomRatio = zoomRatio,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    override suspend fun delete(photo: BodyPhoto) {
        dao.softDelete(photo.id, System.currentTimeMillis())
        // The app created the image, so it may delete it without asking; if the user already
        // removed or moved it in the gallery there's nothing left to do.
        withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.delete(Uri.parse(photo.uri), null, null) }
        }
    }
}
