package com.fitnessapp.ui.photos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fitnessapp.core.domain.model.BodyPhoto
import com.fitnessapp.core.domain.model.PhoneTilt
import com.fitnessapp.core.domain.repository.PhotoRepository
import com.fitnessapp.ui.navigation.PhotoCaptureRoute
import com.fitnessapp.ui.navigation.PhotoCompareRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PhotosViewModel @Inject constructor(
    photoRepository: PhotoRepository,
) : ViewModel() {
    /** Newest first; null while loading. */
    val photos: StateFlow<List<BodyPhoto>?> = photoRepository.observePhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

data class PhotoCaptureUiState(
    /** False until the photos have loaded, so "no photo yet" isn't mistaken for "still loading". */
    val loaded: Boolean = false,
    /** The latest photo, overlaid on the preview to line up with; its zoom is the starting zoom. */
    val ghost: BodyPhoto? = null,
)

@HiltViewModel
class PhotoCaptureViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val photoRepository: PhotoRepository,
) : ViewModel() {

    private val sessionId = savedStateHandle.toRoute<PhotoCaptureRoute>().sessionId

    val uiState: StateFlow<PhotoCaptureUiState> = photoRepository.observePhotos()
        .map { PhotoCaptureUiState(loaded = true, ghost = it.firstOrNull()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotoCaptureUiState())

    fun save(uri: String, zoomRatio: Float, tilt: PhoneTilt?, onSaved: () -> Unit) {
        viewModelScope.launch {
            photoRepository.add(uri, System.currentTimeMillis(), sessionId, zoomRatio, tilt)
            onSaved()
        }
    }
}

data class PhotoCompareUiState(
    /** Oldest first. */
    val photos: List<BodyPhoto> = emptyList(),
    val before: BodyPhoto? = null,
    val after: BodyPhoto? = null,
)

@HiltViewModel
class PhotoCompareViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val photoRepository: PhotoRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<PhotoCompareRoute>()
    private val beforeId = savedStateHandle.getStateFlow(KEY_BEFORE, route.beforeId)
    private val afterId = savedStateHandle.getStateFlow(KEY_AFTER, route.afterId)

    val uiState: StateFlow<PhotoCompareUiState> = combine(
        photoRepository.observePhotos(),
        beforeId,
        afterId,
    ) { photos, beforeId, afterId ->
        val ordered = photos.reversed()
        PhotoCompareUiState(
            photos = ordered,
            before = ordered.firstOrNull { it.id == beforeId } ?: ordered.firstOrNull(),
            after = ordered.firstOrNull { it.id == afterId } ?: ordered.lastOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotoCompareUiState())

    fun setBefore(photo: BodyPhoto) {
        savedStateHandle[KEY_BEFORE] = photo.id
    }

    fun setAfter(photo: BodyPhoto) {
        savedStateHandle[KEY_AFTER] = photo.id
    }

    fun delete(photo: BodyPhoto) {
        viewModelScope.launch { photoRepository.delete(photo) }
    }

    private companion object {
        const val KEY_BEFORE = "before"
        const val KEY_AFTER = "after"
    }
}
