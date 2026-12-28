package com.example.ui.create

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.AccuracyWarningCategory
import com.example.core.ai.AiClaimValidator
import com.example.core.ai.ImageBitmapLoader
import com.example.core.ai.PhotoImageException
import com.example.core.ai.PhotoImageStage
import com.example.core.ai.PostPilotAiService
import com.example.core.ai.ProductPhotoCacheManager
import com.example.core.ai.SupportedImageFormat
import com.example.core.data.PostPilotRepository
import com.example.core.data.UserFacingErrorMapper
import com.example.core.data.UserFriendlyErrorMessages
import com.example.core.localization.StudioStrings
import com.example.core.localization.englishStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.CampaignRequest
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.GeneratedPostResult
import com.example.core.model.PhotoAnalysisResult
import com.example.core.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONException

private const val STUDIO_LOG_TAG = "PostPilotStudio"
private const val KEY_SAVED_PHOTO_FILE_NAME = "saved_photo_cache_file_name"

enum class CreateStudioMode(val label: String) {
    POST("Post"),
    PHOTO("Photo"),
    CAMPAIGN("Campaign")
}

data class SelectedPhotoState(
    val fileName: String? = null,
    val filePath: String? = null,
    val format: SupportedImageFormat? = null,
    val version: Long = 0L,
    val isCopying: Boolean = false
) {
    val hasPhoto: Boolean get() = !fileName.isNullOrBlank() && !filePath.isNullOrBlank()
}

class CreateStudioViewModel(
    private val aiService: PostPilotAiService,
    private val repository: PostPilotRepository,
    initialStrings: StudioStrings = englishStudioStrings,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
    injectedCacheManager: ProductPhotoCacheManager? = null
) : ViewModel() {

    private var strings: StudioStrings = initialStrings
    private var cacheManager: ProductPhotoCacheManager? = injectedCacheManager
    private var photoSelectionGen: Long = 0L
    private var photoCopyJob: Job? = null
    private var photoAnalysisJob: Job? = null

    fun updateStrings(newStrings: StudioStrings) {
        strings = newStrings
    }

    private fun getOrCreateCacheManager(context: Context): ProductPhotoCacheManager {
        val existing = cacheManager
        if (existing != null) return existing
        return ProductPhotoCacheManager(context.applicationContext).also {
            cacheManager = it
        }
    }

    private val _selectedMode = MutableStateFlow(CreateStudioMode.POST)
    val selectedMode: StateFlow<CreateStudioMode> = _selectedMode.asStateFlow()

    private val _postState = MutableStateFlow<UiState<GeneratedPostResult?>>(UiState.Success(null))
    val postState: StateFlow<UiState<GeneratedPostResult?>> = _postState.asStateFlow()

    private val _photoState = MutableStateFlow<UiState<PhotoAnalysisResult?>>(UiState.Success(null))
    val photoState: StateFlow<UiState<PhotoAnalysisResult?>> = _photoState.asStateFlow()

    private val _selectedPhoto = MutableStateFlow(SelectedPhotoState())
    val selectedPhoto: StateFlow<SelectedPhotoState> = _selectedPhoto.asStateFlow()

    private val _photoErrorCanRetry = MutableStateFlow(true)
    val photoErrorCanRetry: StateFlow<Boolean> = _photoErrorCanRetry.asStateFlow()

    private val _campaignState = MutableStateFlow<UiState<GeneratedCampaignResult?>>(UiState.Success(null))
    val campaignState: StateFlow<UiState<GeneratedCampaignResult?>> = _campaignState.asStateFlow()

    private val _postAccuracyWarnings = MutableStateFlow<List<AccuracyWarningCategory>>(emptyList())
    val postAccuracyWarnings: StateFlow<List<AccuracyWarningCategory>> = _postAccuracyWarnings.asStateFlow()

    private val _photoAccuracyWarnings = MutableStateFlow<List<AccuracyWarningCategory>>(emptyList())
    val photoAccuracyWarnings: StateFlow<List<AccuracyWarningCategory>> = _photoAccuracyWarnings.asStateFlow()

    private val _campaignAccuracyWarnings = MutableStateFlow<List<AccuracyWarningCategory>>(emptyList())
    val campaignAccuracyWarnings: StateFlow<List<AccuracyWarningCategory>> = _campaignAccuracyWarnings.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _lastPostRequest = MutableStateFlow<com.example.core.model.ContentRequest?>(null)
    val lastPostRequest: StateFlow<com.example.core.model.ContentRequest?> = _lastPostRequest.asStateFlow()

    private val _lastCampaignRequest = MutableStateFlow<CampaignRequest?>(null)
    val lastCampaignRequest: StateFlow<CampaignRequest?> = _lastCampaignRequest.asStateFlow()

    private val _savedPostId = MutableStateFlow<String?>(null)
    val savedPostId: StateFlow<String?> = _savedPostId.asStateFlow()

    private val _postGenerationVersion = MutableStateFlow(0)
    val postGenerationVersion: StateFlow<Int> = _postGenerationVersion.asStateFlow()

    private val _photoGenerationVersion = MutableStateFlow(0)
    val photoGenerationVersion: StateFlow<Int> = _photoGenerationVersion.asStateFlow()

    private val _campaignGenerationVersion = MutableStateFlow(0)
    val campaignGenerationVersion: StateFlow<Int> = _campaignGenerationVersion.asStateFlow()

    private val _savedCampaignId = MutableStateFlow<String?>(null)
    val savedCampaignId: StateFlow<String?> = _savedCampaignId.asStateFlow()

    fun selectMode(mode: CreateStudioMode) {
        _selectedMode.value = mode
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun restorePhotoIfNeeded(context: Context) {
        val manager = getOrCreateCacheManager(context)
        val savedName = savedStateHandle.get<String>(KEY_SAVED_PHOTO_FILE_NAME)
        val current = _selectedPhoto.value

        if (current.hasPhoto) {
            val verified = manager.resolveIfAvailable(current.fileName)
            if (verified == null) {
                logPhotoStageError(PhotoImageStage.CACHE_UNAVAILABLE, IllegalStateException("Cache evicted"))
                handleMissingCachedPhoto(manager, current.fileName)
            }
            return
        }

        if (!savedName.isNullOrBlank()) {
            val restored = manager.resolveIfAvailable(savedName)
            if (restored != null) {
                _selectedPhoto.value = SelectedPhotoState(
                    fileName = restored.fileName,
                    filePath = restored.file.absolutePath,
                    format = restored.format,
                    version = current.version + 1L,
                    isCopying = false
                )
                manager.sweepOrphans(keepFileName = restored.fileName)
            } else {
                logPhotoStageError(PhotoImageStage.CACHE_UNAVAILABLE, IllegalStateException("Saved cache missing"))
                savedStateHandle[KEY_SAVED_PHOTO_FILE_NAME] = null
                _photoErrorCanRetry.value = false
                _photoState.value = UiState.Error(strings.errPhotoCacheUnavailable)
                manager.sweepOrphans(keepFileName = null)
            }
        } else {
            manager.sweepOrphans(keepFileName = null)
        }
    }

    fun onPhotoSelected(context: Context, sourceUri: Uri) {
        val manager = getOrCreateCacheManager(context)
        val previousFileName = _selectedPhoto.value.fileName
        val nextGen = ++photoSelectionGen
        photoCopyJob?.cancel()
        photoAnalysisJob?.cancel()

        _photoAccuracyWarnings.value = emptyList()
        _photoErrorCanRetry.value = true
        _selectedPhoto.value = _selectedPhoto.value.copy(isCopying = true)

        photoCopyJob = viewModelScope.launch {
            val copyResult = manager.copyFromContentUri(context.applicationContext, sourceUri)
            copyResult.onSuccess { entry ->
                if (nextGen != photoSelectionGen) {
                    // Superseded by a newer selection while copying; clean up immediately.
                    manager.scheduleDelete(entry.fileName)
                    return@launch
                }
                savedStateHandle[KEY_SAVED_PHOTO_FILE_NAME] = entry.fileName
                _selectedPhoto.value = SelectedPhotoState(
                    fileName = entry.fileName,
                    filePath = entry.file.absolutePath,
                    format = entry.format,
                    version = _selectedPhoto.value.version + 1L,
                    isCopying = false
                )
                _photoState.value = UiState.Success(null)
                // Safe deferred delete: if an older analysis is still reading previousFileName,
                // deletion waits until its reader releases.
                if (previousFileName != null && previousFileName != entry.fileName) {
                    manager.scheduleDelete(previousFileName)
                }
                manager.sweepOrphans(keepFileName = entry.fileName)
            }.onFailure { err ->
                if (nextGen != photoSelectionGen) return@launch
                val stage = (err as? PhotoImageException)?.stage ?: PhotoImageStage.ACCESS_FAILED
                logPhotoStageError(stage, err)
                _selectedPhoto.value = _selectedPhoto.value.copy(isCopying = false)
                _photoErrorCanRetry.value = stage != PhotoImageStage.UNSUPPORTED_FORMAT &&
                    stage != PhotoImageStage.CACHE_UNAVAILABLE
                _photoState.value = UiState.Error(mapPhotoStageError(stage))
            }
        }
    }

    fun clearSelectedPhoto(context: Context) {
        val manager = getOrCreateCacheManager(context)
        val oldFileName = _selectedPhoto.value.fileName
        photoSelectionGen += 1L
        photoCopyJob?.cancel()
        photoAnalysisJob?.cancel()
        savedStateHandle[KEY_SAVED_PHOTO_FILE_NAME] = null
        _selectedPhoto.value = SelectedPhotoState()
        _photoAccuracyWarnings.value = emptyList()
        _photoErrorCanRetry.value = true
        _photoState.value = UiState.Success(null)
        if (oldFileName != null) {
            manager.scheduleDelete(oldFileName)
        }
        manager.sweepOrphans(keepFileName = null)
    }

    fun generatePost(
        request: com.example.core.model.ContentRequest,
        brand: BrandProfile?
    ) {
        _lastPostRequest.value = request
        _savedPostId.value = null
        _postAccuracyWarnings.value = emptyList()
        _postState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiService.generatePost(request, brand)
                val sourceText = AiClaimValidator.buildSourceTextForPost(request, brand)
                _postAccuracyWarnings.value = AiClaimValidator.validatePost(result, sourceText)
                _postGenerationVersion.value += 1
                _postState.value = UiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _postState.value = UiState.Error(formatAiError(e, strings.actionPostGeneration))
            }
        }
    }

    fun updatePostDraft(updated: GeneratedPostResult) {
        _postState.value = UiState.Success(updated)
        _savedPostId.value = null
    }

    fun savePost(
        brandId: String?,
        request: com.example.core.model.ContentRequest,
        result: GeneratedPostResult
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            val saveResult = repository.saveGeneratedContent(
                brandId = brandId,
                request = request,
                result = result,
                status = "draft"
            )
            _isSaving.value = false
            saveResult.onSuccess { docId ->
                _savedPostId.value = docId
                _feedbackMessage.value = strings.msgPostSaved
            }.onFailure { err ->
                val friendly = UserFacingErrorMapper.resolve(
                    error = err,
                    messages = studioErrorMessages(strings.actionPostGeneration),
                    fallback = strings.errSavePostFmt.format(strings.unknownErrorFallback),
                    logTag = STUDIO_LOG_TAG,
                    logOperation = "savePost"
                )
                _feedbackMessage.value = friendly
            }
        }
    }

    fun analyzeSelectedPhoto(
        context: Context,
        contextNote: String,
        languageCode: String,
        brand: BrandProfile?
    ) {
        val manager = getOrCreateCacheManager(context)
        val activeFileName = _selectedPhoto.value.fileName
        if (activeFileName.isNullOrBlank()) {
            _photoErrorCanRetry.value = false
            _photoState.value = UiState.Error(strings.errPhotoCacheUnavailable)
            return
        }

        val analysisGen = photoSelectionGen
        photoAnalysisJob?.cancel()
        _photoAccuracyWarnings.value = emptyList()
        _photoErrorCanRetry.value = true
        _photoState.value = UiState.Loading

        photoAnalysisJob = viewModelScope.launch {
            val readerEntry = manager.acquireReader(activeFileName).getOrElse { err ->
                val stage = (err as? PhotoImageException)?.stage ?: PhotoImageStage.CACHE_UNAVAILABLE
                logPhotoStageError(stage, err)
                if (analysisGen == photoSelectionGen) {
                    handleMissingCachedPhoto(manager, activeFileName)
                }
                return@launch
            }

            try {
                val bitmapResult = ImageBitmapLoader.loadScaledBitmapFromFile(readerEntry.file)
                val bitmap = bitmapResult.getOrElse { err ->
                    val stage = (err as? PhotoImageException)?.stage ?: PhotoImageStage.DECODE_FAILED
                    logPhotoStageError(stage, err)
                    if (analysisGen == photoSelectionGen) {
                        _photoErrorCanRetry.value = stage != PhotoImageStage.UNSUPPORTED_FORMAT &&
                            stage != PhotoImageStage.CACHE_UNAVAILABLE
                        _photoState.value = UiState.Error(mapPhotoStageError(stage))
                    }
                    return@launch
                }

                val result = aiService.analyzeProductPhoto(
                    bitmap = bitmap,
                    contextNote = contextNote.trim(),
                    languageCode = languageCode,
                    brand = brand
                )
                if (analysisGen != photoSelectionGen) return@launch
                val sourceText = AiClaimValidator.buildSourceTextForPhoto(contextNote.trim(), brand)
                _photoAccuracyWarnings.value = AiClaimValidator.validatePhotoAnalysis(result, sourceText)
                _photoGenerationVersion.value += 1
                _photoState.value = UiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: JSONException) {
                logPhotoAiResponseError(e)
                if (analysisGen == photoSelectionGen) {
                    _photoErrorCanRetry.value = true
                    _photoState.value = UiState.Error(strings.errPhotoResponseFailed)
                }
            } catch (e: IllegalStateException) {
                if (e.message?.contains("empty", ignoreCase = true) == true) {
                    logPhotoAiResponseError(e)
                    if (analysisGen == photoSelectionGen) {
                        _photoErrorCanRetry.value = true
                        _photoState.value = UiState.Error(strings.errPhotoResponseFailed)
                    }
                } else {
                    if (analysisGen == photoSelectionGen) {
                        _photoErrorCanRetry.value = true
                        _photoState.value = UiState.Error(formatAiError(e, strings.actionPhotoAnalysis))
                    }
                }
            } catch (e: Exception) {
                if (analysisGen == photoSelectionGen) {
                    _photoErrorCanRetry.value = true
                    _photoState.value = UiState.Error(formatAiError(e, strings.actionPhotoAnalysis))
                }
            } finally {
                manager.releaseReader(readerEntry.fileName)
            }
        }
    }

    fun generateCampaign(
        request: CampaignRequest,
        brand: BrandProfile?
    ) {
        _lastCampaignRequest.value = request
        _savedCampaignId.value = null
        _campaignAccuracyWarnings.value = emptyList()
        _campaignState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiService.generateCampaign(request, brand)
                val sourceText = AiClaimValidator.buildSourceTextForCampaign(request, brand)
                _campaignAccuracyWarnings.value = AiClaimValidator.validateCampaign(result, sourceText)
                _campaignGenerationVersion.value += 1
                _campaignState.value = UiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _campaignState.value = UiState.Error(formatAiError(e, strings.actionCampaignGeneration))
            }
        }
    }

    fun saveCampaign(
        brandId: String?,
        request: CampaignRequest,
        result: GeneratedCampaignResult
    ) {
        if (_isSaving.value) return
        _isSaving.value = true
        viewModelScope.launch {
            val saveResult = repository.saveCampaign(
                brandId = brandId,
                request = request,
                result = result
            )
            _isSaving.value = false
            saveResult.onSuccess { docId ->
                _savedCampaignId.value = docId
                _feedbackMessage.value = strings.msgCampaignSavedFmt.format(result.durationDays)
            }.onFailure { err ->
                val friendly = UserFacingErrorMapper.resolve(
                    error = err,
                    messages = studioErrorMessages(strings.actionCampaignGeneration),
                    fallback = strings.errSaveCampaignFmt.format(strings.unknownErrorFallback),
                    logTag = STUDIO_LOG_TAG,
                    logOperation = "saveCampaign"
                )
                _feedbackMessage.value = friendly
            }
        }
    }

    fun mapPhotoStageError(stage: PhotoImageStage): String = when (stage) {
        PhotoImageStage.CACHE_UNAVAILABLE -> strings.errPhotoCacheUnavailable
        PhotoImageStage.ACCESS_FAILED -> strings.errPhotoAccessFailed
        PhotoImageStage.UNSUPPORTED_FORMAT -> strings.errPhotoUnsupportedFormat
        PhotoImageStage.DECODE_FAILED -> strings.errPhotoDecodeFailed
        PhotoImageStage.CONVERSION_FAILED -> strings.errPhotoConversionFailed
    }

    private fun handleMissingCachedPhoto(manager: ProductPhotoCacheManager, staleFileName: String?) {
        savedStateHandle[KEY_SAVED_PHOTO_FILE_NAME] = null
        _selectedPhoto.value = SelectedPhotoState()
        _photoErrorCanRetry.value = false
        _photoState.value = UiState.Error(strings.errPhotoCacheUnavailable)
        if (staleFileName != null) {
            manager.scheduleDelete(staleFileName)
        }
    }

    private fun studioErrorMessages(actionLabel: String): UserFriendlyErrorMessages =
        UserFriendlyErrorMessages(
            permissionDenied = strings.errPermissionDenied,
            sessionExpired = strings.errSessionExpired,
            networkUnavailable = strings.errNetworkUnavailable,
            timeout = strings.errAiTimeoutFmt.format(actionLabel),
            serviceBusy = strings.errQuotaReached,
            serviceUnavailable = strings.errServiceUnavailable
        )

    private fun formatAiError(error: Exception, actionLabel: String): String {
        return UserFacingErrorMapper.resolve(
            error = error,
            messages = studioErrorMessages(actionLabel),
            fallback = strings.errAiFailedGenericFmt.format(actionLabel),
            logTag = STUDIO_LOG_TAG,
            logOperation = actionLabel
        )
    }

    private fun logPhotoStageError(stage: PhotoImageStage, error: Throwable) {
        try {
            // Privacy-safe log: stage + exception type only (never URIs, paths, or user text).
            Log.e(STUDIO_LOG_TAG, "Photo pipeline failed at stage=${stage.name} (${error.javaClass.simpleName})")
        } catch (_: RuntimeException) {
            // Safe no-op in plain JVM unit tests.
        }
    }

    private fun logPhotoAiResponseError(error: Throwable) {
        try {
            Log.e(STUDIO_LOG_TAG, "Photo analysis response parsing failed (${error.javaClass.simpleName})")
        } catch (_: RuntimeException) {
            // Safe no-op in plain JVM unit tests.
        }
    }

    override fun onCleared() {
        photoCopyJob?.cancel()
        photoAnalysisJob?.cancel()
        super.onCleared()
    }
}
