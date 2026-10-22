package com.fitnessapp.core.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.fitnessapp.core.data.db.BodyPhotoEntity
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.model.BodyPhoto
import com.fitnessapp.core.domain.model.PhoneTilt
import com.fitnessapp.core.domain.repository.PhotoRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

internal class PhotoRepositoryImpl @Inject constructor(
    db: FitnessDatabase,
    @ApplicationContext private val context: Context,
) : PhotoRepository {

    private val dao = db.photoDao()

    override fun observePhotos(): Flow<List<BodyPhoto>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    override suspend fun add(uri: String, takenAt: Long, sessionId: String?, zoomRatio: Float, tilt: PhoneTilt?) {
        dao.upsert(
            BodyPhotoEntity(
                id = UUID.randomUUID().toString(),
                uri = uri,
                takenAt = takenAt,
                sessionId = sessionId,
                zoomRatio = zoomRatio,
                tiltPitch = tilt?.pitch,
                tiltRoll = tilt?.roll,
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

    override suspend fun restoreFromFiles(): Int = withContext(Dispatchers.IO) {
        val files = File(context.filesDir, RESTORE_DIR).listFiles { file -> file.extension == "jpg" }
            ?: return@withContext 0
        val resolver = context.contentResolver
        var restored = 0
        for (file in files) {
            val photo = dao.get(file.nameWithoutExtension) ?: continue
            // Saved the way the camera screen saves a new photo, under the name it had.
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "fitness_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(photo.takenAt)))
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/FitnessApp")
                put(MediaStore.Images.Media.DATE_TAKEN, photo.takenAt)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: continue
            val copied = runCatching {
                resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out) } }
            }.isSuccess
            if (!copied) {
                resolver.delete(uri, null, null)
                continue
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            dao.setUri(photo.id, uri.toString(), System.currentTimeMillis())
            file.delete()
            restored++
        }
        restored
    }

    private companion object {
        const val RESTORE_DIR = "photo-restore"
    }
}
