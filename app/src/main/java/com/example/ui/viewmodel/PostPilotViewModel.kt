package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.billing.BillingProvider
import com.example.core.billing.DevPreviewBillingProvider
import com.example.core.data.MediaStorageError
import com.example.core.data.MediaStorageRepository
import com.example.core.data.PostPilotRepository
import com.example.core.data.UserFacingErrorMapper
import com.example.core.data.UserFriendlyErrorMessages
import com.example.core.data.classifyMediaStorageError
import com.example.core.localization.AppLocale
import com.example.core.localization.AppStrings
import com.example.core.localization.ProfileStrings
import com.example.core.localization.englishProfileStrings
import com.example.core.localization.englishStrings
import com.example.core.model.BrandProfile
import com.example.core.model.BrandProfileInput
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CalendarPostInput
import com.example.core.model.CalendarPostRecord
import com.example.core.model.CampaignRecord
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.ImageUploadState
import com.example.core.model.OnboardingDraft
import com.example.core.model.SocialPlatform
import com.example.core.model.SubscriptionRecord
import com.example.core.model.UiState
import com.example.core.model.UsageRecord
import com.example.core.model.UserAccount
import com.example.core.model.UserProfileInput
import com.example.core.preferences.LocalImageCache
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PostPilotViewModel(
    private val uid: String,
    private val displayName: String,
    private val email: String?,
    private val initialLocale: AppLocale,
    private val repository: PostPilotRepository,
    val billingProvider: BillingProvider = DevPreviewBillingProvider(),
    initialStrings: AppStrings = englishStrings,
    private val mediaStorageRepository: MediaStorageRepository? = null,
    private val localImageCache: LocalImageCache? = null,
    initialProfileStrings: ProfileStrings = englishProfileStrings,
    private val initialPhotoUrl: String? = null
) : ViewModel() {

    private var strings: AppStrings = initialStrings
    private var profileStrings: ProfileStrings = initialProfileStrings

    fun updateStrings(newStrings: AppStrings, newProfileStrings: ProfileStrings = profileStrings) {
        strings = newStrings
        profileStrings = newProfileStrings
    }

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _avatarUploadState = MutableStateFlow<ImageUploadState>(ImageUploadState.Idle)
    val avatarUploadState: StateFlow<ImageUploadState> = _avatarUploadState.asStateFlow()

    private val _brandLogoUploadStates = MutableStateFlow<Map<String, ImageUploadState>>(emptyMap())
    val brandLogoUploadStates: StateFlow<Map<String, ImageUploadState>> = _brandLogoUploadStates.asStateFlow()

    val accountState: StateFlow<UiState<UserAccount?>> = repository.observeUserAccount(uid)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFlowError(error, strings.errLoadAccount)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val brandsState: StateFlow<UiState<List<BrandProfile>>> = repository.observeBrandProfiles(uid)
        .map<List<BrandProfile>, UiState<List<BrandProfile>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFlowError(error, strings.errLoadBrands)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val subscriptionState: StateFlow<SubscriptionRecord?> = repository.observeSubscription(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val usageState: StateFlow<UsageRecord?> = repository.observeCurrentUsage(uid)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val generatedContentState: StateFlow<UiState<List<GeneratedContentRecord>>> =
        repository.observeGeneratedContent(uid)
            .map<List<GeneratedContentRecord>, UiState<List<GeneratedContentRecord>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, strings.errLoadContent)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val campaignsState: StateFlow<UiState<List<CampaignRecord>>> =
        repository.observeCampaigns(uid)
            .map<List<CampaignRecord>, UiState<List<CampaignRecord>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, strings.errLoadCampaigns)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val calendarPostsState: StateFlow<UiState<List<CalendarPostRecord>>> =
        repository.observeCalendarPosts(uid)
            .map<List<CalendarPostRecord>, UiState<List<CalendarPostRecord>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, strings.errLoadCalendar)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    init {
        initializeAccount()
    }

    fun initializeAccount() {
        viewModelScope.launch {
            _initError.value = null
            repository.ensureUserAccountInitialized(
                displayName = displayName,
                email = email,
                defaultLocale = initialLocale.code,
                photoUrl = null
            ).onFailure { error ->
                _initError.value = friendlyError(error, strings.errInitAccount, "initializeAccount")
            }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun syncLocaleToCloud(locale: AppLocale) {
        viewModelScope.launch {
            repository.updatePreferredLocale(locale.code)
        }
    }

    suspend fun deleteAllUserOwnedData(): Result<Unit> {
        val firestoreResult = repository.deleteAllUserOwnedData(uid)
        if (firestoreResult.isFailure) return firestoreResult
        // Local-only media cleanup after Firestore records are removed
        localImageCache?.clearAvatar(uid)
        localImageCache?.clearAllBrandLogos(uid)
        return Result.success(Unit)
    }

    fun clearAvatarUploadState() {
        _avatarUploadState.value = ImageUploadState.Idle
    }

    fun clearBrandLogoUploadState(brandId: String) {
        _brandLogoUploadStates.value = _brandLogoUploadStates.value - brandId
    }

    fun uploadUserAvatar(
        jpegBytes: ByteArray,
        onSuccess: () -> Unit = {}
    ) {
        val cache = localImageCache
        if (cache == null) {
            val err = profileStrings.photoSaveFailedMessage
            _avatarUploadState.value = ImageUploadState.Error(err)
            _actionMessage.value = err
            return
        }
        viewModelScope.launch {
            _avatarUploadState.value = ImageUploadState.Uploading(0.35f)
            cache.saveAvatarBytes(uid, jpegBytes)
                .onSuccess {
                    _avatarUploadState.value = ImageUploadState.Success
                    _actionMessage.value = profileStrings.photoUpdatedMessage
                    onSuccess()
                }
                .onFailure { error ->
                    val message = friendlyError(error, profileStrings.photoSaveFailedMessage, "uploadUserAvatar")
                    _avatarUploadState.value = ImageUploadState.Error(message)
                    _actionMessage.value = message
                }
        }
    }

    fun removeUserAvatar(
        hasStorageObject: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val cache = localImageCache
        if (cache == null) {
            val err = profileStrings.photoSaveFailedMessage
            _avatarUploadState.value = ImageUploadState.Error(err)
            _actionMessage.value = err
            return
        }
        viewModelScope.launch {
            _avatarUploadState.value = ImageUploadState.Uploading(0.5f)
            cache.clearAvatar(uid)
                .onSuccess {
                    _avatarUploadState.value = ImageUploadState.Idle
                    _actionMessage.value = profileStrings.photoRemovedMessage
                    onSuccess()
                }
                .onFailure { error ->
                    val message = friendlyError(error, profileStrings.photoSaveFailedMessage, "removeUserAvatar")
                    _avatarUploadState.value = ImageUploadState.Error(message)
                    _actionMessage.value = message
                }
        }
    }

    fun uploadBrandLogo(
        brandId: String,
        jpegBytes: ByteArray,
        onSuccess: () -> Unit = {}
    ) {
        val cache = localImageCache
        if (cache == null) {
            val err = profileStrings.brandLogoUploadFailedMessage
            setBrandUploadState(brandId, ImageUploadState.Error(err))
            _actionMessage.value = err
            return
        }
        viewModelScope.launch {
            setBrandUploadState(brandId, ImageUploadState.Uploading(0.35f))
            cache.saveBrandLogoBytes(uid, brandId, jpegBytes)
                .onSuccess {
                    setBrandUploadState(brandId, ImageUploadState.Success)
                    _actionMessage.value = profileStrings.brandLogoUpdatedMessage
                    onSuccess()
                }
                .onFailure { error ->
                    val message = friendlyError(error, profileStrings.brandLogoUploadFailedMessage, "uploadBrandLogo")
                    setBrandUploadState(brandId, ImageUploadState.Error(message))
                    _actionMessage.value = message
                }
        }
    }

    fun removeBrandLogo(
        brandId: String,
        hasStorageObject: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        val cache = localImageCache
        if (cache == null) {
            val err = profileStrings.brandLogoUploadFailedMessage
            setBrandUploadState(brandId, ImageUploadState.Error(err))
            _actionMessage.value = err
            return
        }
        viewModelScope.launch {
            setBrandUploadState(brandId, ImageUploadState.Uploading(0.5f))
            cache.clearBrandLogo(uid, brandId)
                .onSuccess {
                    clearBrandLogoUploadState(brandId)
                    _actionMessage.value = profileStrings.brandLogoRemovedMessage
                    onSuccess()
                }
                .onFailure { error ->
                    val message = friendlyError(error, profileStrings.brandLogoUploadFailedMessage, "removeBrandLogo")
                    setBrandUploadState(brandId, ImageUploadState.Error(message))
                    _actionMessage.value = message
                }
        }
    }

    private fun resolveMediaErrorMessage(error: Throwable, fallback: String): String {
        val firestoreCode = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()?.code
        if (firestoreCode == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            return profileStrings.errUploadPermissionDenied
        }
        return when (classifyMediaStorageError(error)) {
            MediaStorageError.PERMISSION_DENIED -> profileStrings.errUploadPermissionDenied
            MediaStorageError.BUCKET_NOT_CONFIGURED -> profileStrings.errUploadBucketNotConfigured
            MediaStorageError.QUOTA_EXCEEDED -> profileStrings.errUploadQuotaExceeded
            MediaStorageError.NETWORK -> profileStrings.errUploadNetwork
            MediaStorageError.OBJECT_NOT_FOUND -> fallback
            MediaStorageError.UNKNOWN -> friendlyError(error, fallback, "mediaOperation")
        }
    }

    private fun setBrandUploadState(brandId: String, state: ImageUploadState) {
        _brandLogoUploadStates.value = _brandLogoUploadStates.value + (brandId to state)
    }

    fun updateUserProfile(
        input: UserProfileInput,
        successMessage: String,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionMessage.value = null
            repository.updateUserProfile(input)
                .onSuccess {
                    _isBusy.value = false
                    _actionMessage.value = successMessage
                    onSuccess(input.displayName.trim())
                }
                .onFailure { error ->
                    _isBusy.value = false
                    _actionMessage.value = friendlyError(error, strings.errUpdateProfile, "updateUserProfile")
                }
        }
    }

    fun completeOnboarding(draft: OnboardingDraft, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionMessage.value = null
            repository.completeOnboarding(draft)
                .onSuccess {
                    _isBusy.value = false
                    onSuccess()
                }
                .onFailure { error ->
                    _isBusy.value = false
                    _actionMessage.value = friendlyError(error, strings.errSaveOnboarding, "completeOnboarding")
                }
        }
    }

    fun setActiveBrand(brandId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.setActiveBrand(brandId)
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errSwitchBrand, "setActiveBrand")
                }
            _isBusy.value = false
        }
    }

    fun createBrand(input: BrandProfileInput, setAsActive: Boolean, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createBrandProfile(input)
                .onSuccess { newId ->
                    if (setAsActive) {
                        repository.setActiveBrand(newId)
                    }
                    _isBusy.value = false
                    onSuccess()
                }
                .onFailure { error ->
                    _isBusy.value = false
                    _actionMessage.value = friendlyError(error, strings.errCreateBrand, "createBrand")
                }
        }
    }

    fun updateBrand(brandId: String, input: BrandProfileInput, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateBrandProfile(brandId, input)
                .onSuccess {
                    _isBusy.value = false
                    onSuccess()
                }
                .onFailure { error ->
                    _isBusy.value = false
                    _actionMessage.value = friendlyError(error, strings.errUpdateBrand, "updateBrand")
                }
        }
    }

    fun deleteBrand(brandId: String, nextActiveBrandId: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteBrandProfile(brandId)
                .onSuccess {
                    // Remove local brand logo file so no orphaned asset remains
                    localImageCache?.clearBrandLogo(uid, brandId)
                    clearBrandLogoUploadState(brandId)
                    if (nextActiveBrandId != null) {
                        repository.setActiveBrand(nextActiveBrandId)
                    }
                }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errDeleteBrand, "deleteBrand")
                }
            _isBusy.value = false
        }
    }

    // --- Phase 3: Content Library & Calendar Actions ---

    fun updateGeneratedContentStatus(contentId: String, status: ContentStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateGeneratedContentStatus(contentId, status)
                .onSuccess { _actionMessage.value = strings.msgStatusUpdatedFmt.format(status.label) }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errUpdateStatus, "updateGeneratedContentStatus")
                }
            _isBusy.value = false
        }
    }

    fun updateGeneratedContent(
        contentId: String,
        hook: String,
        mainCaption: String,
        alternativeCaption: String,
        callToAction: String,
        hashtags: List<String>,
        visualConcept: String,
        status: ContentStatus,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateGeneratedContent(
                contentId = contentId,
                hook = hook,
                mainCaption = mainCaption,
                alternativeCaption = alternativeCaption,
                callToAction = callToAction,
                hashtags = hashtags,
                visualConcept = visualConcept,
                status = status
            ).onSuccess {
                _actionMessage.value = strings.msgPostUpdated
                onSuccess()
            }.onFailure { error ->
                _actionMessage.value = friendlyError(error, strings.errUpdatePost, "updateGeneratedContent")
            }
            _isBusy.value = false
        }
    }

    fun deleteGeneratedContent(contentId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteGeneratedContent(contentId)
                .onSuccess { _actionMessage.value = strings.msgPostDeleted }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errDeletePost, "deleteGeneratedContent")
                }
            _isBusy.value = false
        }
    }

    fun deleteCampaign(campaignId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCampaign(campaignId)
                .onSuccess { _actionMessage.value = strings.msgCampaignDeleted }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errDeleteCampaign, "deleteCampaign")
                }
            _isBusy.value = false
        }
    }

    fun createCalendarPost(input: CalendarPostInput, onSuccess: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                // Repository uses an idempotent transaction when pendingPostId is present
                // (preserving createdAt on retry) and an atomic batch for linked drafts.
                repository.createCalendarPost(input)
                    .onSuccess {
                        _actionMessage.value = strings.msgDraftScheduledFmt.format(input.plannedDate)
                        onSuccess()
                    }
                    .onFailure { error ->
                        _actionMessage.value = friendlyError(error, strings.errScheduleDraft, "createCalendarPost")
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateCalendarPost(
        postId: String,
        title: String,
        caption: String,
        platform: SocialPlatform,
        plannedDate: String,
        status: ContentStatus,
        brandId: String? = null,
        updateBrandId: Boolean = false,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateCalendarPost(
                postId = postId,
                title = title,
                caption = caption,
                platform = platform,
                plannedDate = plannedDate,
                status = status,
                brandId = brandId,
                updateBrandId = updateBrandId
            )
                .onSuccess {
                    _actionMessage.value = strings.msgCalendarUpdated
                    onSuccess()
                }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errUpdateCalendar, "updateCalendarPost")
                }
            _isBusy.value = false
        }
    }

    fun deleteCalendarPost(postId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCalendarPost(postId)
                .onSuccess { _actionMessage.value = strings.msgCalendarDeleted }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errDeleteCalendar, "deleteCalendarPost")
                }
            _isBusy.value = false
        }
    }

    // --- Phase 4: Cross-Workflow Actions ---

    fun scheduleCampaignToCalendar(
        campaign: CampaignRecord,
        startDateIso: String,
        onSuccess: (Int) -> Unit = {}
    ) {
        if (_isBusy.value) return
        if (!CalendarDateUtils.isValidIsoDate(startDateIso)) {
            _actionMessage.value = strings.errInvalidDate
            return
        }
        val inputs = ContentLibraryHelper.buildCampaignCalendarInputs(campaign, startDateIso)
        if (inputs.isEmpty()) {
            _actionMessage.value = strings.errCampaignEmptyPlan
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.createCalendarPostsBatch(inputs)
                    .onSuccess { count ->
                        _actionMessage.value = strings.msgCampaignScheduledFmt.format(count, startDateIso)
                        onSuccess(count)
                    }
                    .onFailure { error ->
                        _actionMessage.value = friendlyError(error, strings.errScheduleCampaign, "scheduleCampaignToCalendar")
                    }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun duplicateCalendarPost(draft: CalendarPostRecord, onSuccess: () -> Unit = {}) {
        val baseTitle = draft.title.trim().ifBlank { strings.draftFallbackTitle }
        val suffix = strings.copySuffix
        val copyTitle = (baseTitle.take(160 - suffix.length) + suffix)
        val platform = SocialPlatform.fromKey(draft.platform) ?: SocialPlatform.INSTAGRAM
        val safeDate = if (CalendarDateUtils.isValidIsoDate(draft.plannedDate)) {
            draft.plannedDate
        } else {
            CalendarDateUtils.todayIso()
        }
        val input = CalendarPostInput(
            title = copyTitle,
            caption = draft.caption,
            platform = platform,
            plannedDate = safeDate,
            status = ContentStatus.DRAFT,
            brandId = draft.brandId,
            linkedContentId = draft.linkedContentId,
            linkedCampaignId = draft.linkedCampaignId
        )
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCalendarPost(input)
                .onSuccess {
                    _actionMessage.value = strings.msgDraftDuplicatedFmt.format(safeDate)
                    onSuccess()
                }
                .onFailure { error ->
                    _actionMessage.value = friendlyError(error, strings.errDuplicateDraft, "duplicateCalendarPost")
                }
            _isBusy.value = false
        }
    }

    fun moveCalendarPostDate(
        draft: CalendarPostRecord,
        newDateIso: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!CalendarDateUtils.isValidIsoDate(newDateIso)) {
            _actionMessage.value = strings.errInvalidDate
            return
        }
        val platform = SocialPlatform.fromKey(draft.platform) ?: SocialPlatform.INSTAGRAM
        val status = ContentStatus.fromKey(draft.status)
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateCalendarPost(
                postId = draft.id,
                title = draft.title,
                caption = draft.caption,
                platform = platform,
                plannedDate = newDateIso.trim(),
                status = status
            ).onSuccess {
                _actionMessage.value = strings.msgDraftMovedFmt.format(newDateIso.trim())
                onSuccess()
            }.onFailure { error ->
                _actionMessage.value = friendlyError(error, strings.errMoveDraft, "moveCalendarPostDate")
            }
            _isBusy.value = false
        }
    }

    private fun friendlyError(error: Throwable, fallback: String, operation: String): String =
        UserFacingErrorMapper.resolve(
            error = error,
            messages = UserFriendlyErrorMessages(
                permissionDenied = strings.errPermissionDenied,
                sessionExpired = strings.errSessionExpired,
                networkUnavailable = strings.errNetworkUnavailable,
                timeout = strings.errRequestTimedOut,
                serviceBusy = strings.errServiceBusy,
                serviceUnavailable = strings.errServiceUnavailable,
                validationError = strings.errInvalidInput
            ),
            fallback = fallback,
            logTag = "PostPilotVM",
            logOperation = operation
        )

    private fun unwrapFlowError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return UiState.Error(friendlyError(firestoreError ?: error, fallback, "observeStream"))
    }
}
