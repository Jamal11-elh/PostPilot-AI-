package com.example.ui.create

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.ai.ImageBitmapLoader
import com.example.core.ai.PostPilotAiService
import com.example.core.data.PostPilotRepository
import com.example.core.localization.StudioStrings
import com.example.core.localization.englishStudioStrings
import com.example.core.model.BrandProfile
import com.example.core.model.CampaignRequest
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.GeneratedPostResult
import com.example.core.model.PhotoAnalysisResult
import com.example.core.model.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class CreateStudioMode(val label: String) {
    POST("Post"),
    PHOTO("Photo"),
    CAMPAIGN("Campaign")
}

class CreateStudioViewModel(
    private val aiService: PostPilotAiService,
    private val repository: PostPilotRepository,
    initialStrings: StudioStrings = englishStudioStrings
) : ViewModel() {

    private var strings: StudioStrings = initialStrings

    fun updateStrings(newStrings: StudioStrings) {
        strings = newStrings
    }

    private val _selectedMode = MutableStateFlow(CreateStudioMode.POST)
    val selectedMode: StateFlow<CreateStudioMode> = _selectedMode.asStateFlow()

    private val _postState = MutableStateFlow<UiState<GeneratedPostResult?>>(UiState.Success(null))
    val postState: StateFlow<UiState<GeneratedPostResult?>> = _postState.asStateFlow()

    private val _photoState = MutableStateFlow<UiState<PhotoAnalysisResult?>>(UiState.Success(null))
    val photoState: StateFlow<UiState<PhotoAnalysisResult?>> = _photoState.asStateFlow()

    private val _campaignState = MutableStateFlow<UiState<GeneratedCampaignResult?>>(UiState.Success(null))
    val campaignState: StateFlow<UiState<GeneratedCampaignResult?>> = _campaignState.asStateFlow()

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

    private val _savedCampaignId = MutableStateFlow<String?>(null)
    val savedCampaignId: StateFlow<String?> = _savedCampaignId.asStateFlow()

    fun selectMode(mode: CreateStudioMode) {
        _selectedMode.value = mode
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun generatePost(
        request: com.example.core.model.ContentRequest,
        brand: BrandProfile?
    ) {
        _lastPostRequest.value = request
        _savedPostId.value = null
        _postState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiService.generatePost(request, brand)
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
                _feedbackMessage.value = strings.errSavePostFmt.format(
                    err.localizedMessage ?: strings.unknownErrorFallback
                )
            }
        }
    }

    fun analyzePhoto(
        context: Context,
        imageUri: Uri,
        contextNote: String,
        languageCode: String,
        brand: BrandProfile?
    ) {
        _photoState.value = UiState.Loading
        viewModelScope.launch {
            val bitmapResult = ImageBitmapLoader.loadScaledBitmap(context.applicationContext, imageUri)
            val bitmap = bitmapResult.getOrElse { err ->
                _photoState.value = UiState.Error(
                    strings.errReadImageFmt.format(err.localizedMessage ?: strings.invalidFileFallback)
                )
                return@launch
            }
            try {
                val result = aiService.analyzeProductPhoto(
                    bitmap = bitmap,
                    contextNote = contextNote.trim(),
                    languageCode = languageCode,
                    brand = brand
                )
                _photoState.value = UiState.Success(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _photoState.value = UiState.Error(formatAiError(e, strings.actionPhotoAnalysis))
            }
        }
    }

    fun generateCampaign(
        request: CampaignRequest,
        brand: BrandProfile?
    ) {
        _lastCampaignRequest.value = request
        _savedCampaignId.value = null
        _campaignState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val result = aiService.generateCampaign(request, brand)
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
                _feedbackMessage.value = strings.errSaveCampaignFmt.format(
                    err.localizedMessage ?: strings.unknownErrorFallback
                )
            }
        }
    }

    private fun formatAiError(error: Exception, actionLabel: String): String {
        val raw = error.localizedMessage.orEmpty().trim()
        return when {
            raw.contains("app check", ignoreCase = true) ->
                strings.errAppCheckBlocked
            raw.contains("quota", ignoreCase = true) || raw.contains("429") ->
                strings.errQuotaReached
            raw.contains("timeout", ignoreCase = true) ->
                strings.errAiTimeoutFmt.format(actionLabel)
            raw.isNotEmpty() ->
                strings.errAiFailedWithDetailFmt.format(actionLabel, raw)
            else ->
                strings.errAiFailedGenericFmt.format(actionLabel)
        }
    }
}
