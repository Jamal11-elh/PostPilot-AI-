package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.billing.BillingProvider
import com.example.core.billing.DevPreviewBillingProvider
import com.example.core.data.PostPilotRepository
import com.example.core.localization.AppLocale
import com.example.core.model.BrandProfile
import com.example.core.model.BrandProfileInput
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CalendarPostInput
import com.example.core.model.CalendarPostRecord
import com.example.core.model.CampaignRecord
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.OnboardingDraft
import com.example.core.model.SocialPlatform
import com.example.core.model.SubscriptionRecord
import com.example.core.model.UiState
import com.example.core.model.UsageRecord
import com.example.core.model.UserAccount
import com.example.core.model.UserProfileInput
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
    val billingProvider: BillingProvider = DevPreviewBillingProvider()
) : ViewModel() {

    private val _initError = MutableStateFlow<String?>(null)
    val initError: StateFlow<String?> = _initError.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val accountState: StateFlow<UiState<UserAccount?>> = repository.observeUserAccount(uid)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFlowError(error, "Failed to load account")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val brandsState: StateFlow<UiState<List<BrandProfile>>> = repository.observeBrandProfiles(uid)
        .map<List<BrandProfile>, UiState<List<BrandProfile>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFlowError(error, "Failed to load brand profiles")) }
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
            .catch { error -> emit(unwrapFlowError(error, "Failed to load saved content")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val campaignsState: StateFlow<UiState<List<CampaignRecord>>> =
        repository.observeCampaigns(uid)
            .map<List<CampaignRecord>, UiState<List<CampaignRecord>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, "Failed to load campaigns")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val calendarPostsState: StateFlow<UiState<List<CalendarPostRecord>>> =
        repository.observeCalendarPosts(uid)
            .map<List<CalendarPostRecord>, UiState<List<CalendarPostRecord>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, "Failed to load calendar drafts")) }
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
                defaultLocale = initialLocale.code
            ).onFailure { error ->
                _initError.value = error.localizedMessage ?: "Failed to initialize account"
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

    fun updateUserProfile(
        input: UserProfileInput,
        successMessage: String = "Profile updated.",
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
                    _actionMessage.value = error.localizedMessage ?: "Could not update profile"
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
                    _actionMessage.value = error.localizedMessage ?: "Could not save onboarding"
                }
        }
    }

    fun setActiveBrand(brandId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.setActiveBrand(brandId)
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not switch brand"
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
                    _actionMessage.value = error.localizedMessage ?: "Could not create brand profile"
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
                    _actionMessage.value = error.localizedMessage ?: "Could not update brand profile"
                }
        }
    }

    fun deleteBrand(brandId: String, nextActiveBrandId: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteBrandProfile(brandId)
                .onSuccess {
                    if (nextActiveBrandId != null) {
                        repository.setActiveBrand(nextActiveBrandId)
                    }
                }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not delete brand profile"
                }
            _isBusy.value = false
        }
    }

    // --- Phase 3: Content Library & Calendar Actions ---

    fun updateGeneratedContentStatus(contentId: String, status: ContentStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateGeneratedContentStatus(contentId, status)
                .onSuccess { _actionMessage.value = "Status updated to ${status.label}." }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not update status"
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
                _actionMessage.value = "Saved post updated."
                onSuccess()
            }.onFailure { error ->
                _actionMessage.value = error.localizedMessage ?: "Could not update post"
            }
            _isBusy.value = false
        }
    }

    fun deleteGeneratedContent(contentId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteGeneratedContent(contentId)
                .onSuccess { _actionMessage.value = "Post deleted from library." }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not delete post"
                }
            _isBusy.value = false
        }
    }

    fun deleteCampaign(campaignId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCampaign(campaignId)
                .onSuccess { _actionMessage.value = "Campaign deleted." }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not delete campaign"
                }
            _isBusy.value = false
        }
    }

    fun createCalendarPost(input: CalendarPostInput, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCalendarPost(input)
                .onSuccess {
                    if (input.linkedContentId != null) {
                        repository.updateGeneratedContentStatus(input.linkedContentId, ContentStatus.PLANNED)
                    }
                    _actionMessage.value = "Draft scheduled for ${input.plannedDate}."
                    onSuccess()
                }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not schedule draft"
                }
            _isBusy.value = false
        }
    }

    fun updateCalendarPost(
        postId: String,
        title: String,
        caption: String,
        platform: SocialPlatform,
        plannedDate: String,
        status: ContentStatus,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateCalendarPost(postId, title, caption, platform, plannedDate, status)
                .onSuccess {
                    _actionMessage.value = "Calendar draft updated."
                    onSuccess()
                }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not update calendar draft"
                }
            _isBusy.value = false
        }
    }

    fun deleteCalendarPost(postId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCalendarPost(postId)
                .onSuccess { _actionMessage.value = "Calendar draft deleted." }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not delete calendar draft"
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
        if (!CalendarDateUtils.isValidIsoDate(startDateIso)) {
            _actionMessage.value = "Enter a valid start date in YYYY-MM-DD format."
            return
        }
        val inputs = ContentLibraryHelper.buildCampaignCalendarInputs(campaign, startDateIso)
        if (inputs.isEmpty()) {
            _actionMessage.value = "This campaign has no daily plan items to schedule."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCalendarPostsBatch(inputs)
                .onSuccess { count ->
                    _actionMessage.value = "Scheduled $count campaign draft(s) starting $startDateIso."
                    onSuccess(count)
                }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not schedule campaign"
                }
            _isBusy.value = false
        }
    }

    fun duplicateCalendarPost(draft: CalendarPostRecord, onSuccess: () -> Unit = {}) {
        val baseTitle = draft.title.trim().ifBlank { "Draft" }
        val suffix = " (Copy)"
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
            linkedContentId = draft.linkedContentId,
            linkedCampaignId = draft.linkedCampaignId
        )
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCalendarPost(input)
                .onSuccess {
                    _actionMessage.value = "Draft duplicated on $safeDate."
                    onSuccess()
                }
                .onFailure { error ->
                    _actionMessage.value = error.localizedMessage ?: "Could not duplicate draft"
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
            _actionMessage.value = "Enter a valid date in YYYY-MM-DD format."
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
                _actionMessage.value = "Moved draft to ${newDateIso.trim()}."
                onSuccess()
            }.onFailure { error ->
                _actionMessage.value = error.localizedMessage ?: "Could not move draft date"
            }
            _isBusy.value = false
        }
    }

    private fun unwrapFlowError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        return UiState.Error(rootError.localizedMessage ?: fallback)
    }
}
