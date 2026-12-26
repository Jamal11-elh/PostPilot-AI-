package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.data.PostPilotRepository
import com.example.core.data.attemptAutoSignIn
import com.example.core.data.clearSavedCredentialState
import com.example.core.data.reauthenticateAndDeleteUser
import com.example.core.data.signOutUser
import com.example.core.firebase.configureAppCheck
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.localization.LocalStudioStrings
import com.example.core.localization.profileStringsFor
import com.example.core.localization.stringsFor
import com.example.core.localization.studioStringsFor
import com.example.core.model.BrandProfile
import com.example.core.model.CalendarDateUtils
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.UiState
import com.example.core.preferences.AuthSessionPreferences
import com.example.core.preferences.LocalAvatarState
import com.example.core.preferences.LocalePreferences
import com.example.core.preferences.ProfileAvatarStore
import com.example.core.preferences.RememberedAccountState
import com.example.core.preferences.ThemePreferences
import com.example.ui.auth.AuthScreen
import com.example.ui.brands.BrandProfilesScreen
import com.example.ui.calendar.ContentCalendarScreen
import com.example.ui.create.CreateStudioScreen
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.library.ContentLibraryScreen
import com.example.ui.navigation.AdaptiveAppShell
import com.example.ui.navigation.AppDestination
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.profile.DeleteAccountDialog
import com.example.ui.profile.EditProfileDialog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PostPilotTheme
import com.example.ui.viewmodel.PostPilotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge display
        enableEdgeToEdge()

        setContent {
            PostPilotRootApp()
        }
    }
}

@Composable
private fun PostPilotRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localePrefs = remember(context) { LocalePreferences(context.applicationContext) }
    val themePrefs = remember(context) { ThemePreferences(context.applicationContext) }
    val authPrefs = remember(context) { AuthSessionPreferences(context.applicationContext) }
    val persistedLocale by localePrefs.localeFlow.collectAsStateWithLifecycle(initialValue = AppLocale.EN)
    val themeMode by themePrefs.themeModeFlow.collectAsStateWithLifecycle(initialValue = AppThemeMode.DARK)
    val authState by authPrefs.stateFlow.collectAsStateWithLifecycle(initialValue = RememberedAccountState())
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val initialUser = remember { Firebase.auth.currentUser }
    var currentUser by remember { mutableStateOf(initialUser) }
    var checkedAutoSignIn by remember { mutableStateOf(initialUser != null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(currentUser?.uid, authState.rememberEmail) {
        val user = currentUser
        if (user != null) {
            authPrefs.recordSignIn(
                email = user.email,
                displayName = user.displayName,
                uid = user.uid,
                avatarUrl = null
            )
        }
    }

    LaunchedEffect(authState.isLoaded) {
        if (!checkedAutoSignIn && authState.isLoaded) {
            if (!authState.rememberEmail || authState.explicitlySignedOut) {
                checkedAutoSignIn = true
                return@LaunchedEffect
            }
            // Let the first Compose frame finish SurfaceSyncGroup before triggering Play Services IPC.
            withFrameNanos { }
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkedAutoSignIn = true
                },
                onUnauthenticated = {
                    checkedAutoSignIn = true
                },
                scope = scope
            )
        }
    }

    val layoutDirection = remember(persistedLocale) {
        if (persistedLocale.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    }
    val appStrings = remember(persistedLocale) { stringsFor(persistedLocale) }
    val profileStrings = remember(persistedLocale) { profileStringsFor(persistedLocale) }
    val studioStrings = remember(persistedLocale) { studioStringsFor(persistedLocale) }

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalProfileStrings provides profileStrings,
        LocalStudioStrings provides studioStrings,
        LocalLayoutDirection provides layoutDirection
    ) {
        PostPilotTheme(locale = persistedLocale, themeMode = themeMode) {
            val onSelectLocale: (AppLocale) -> Unit = { newLocale ->
                scope.launch { localePrefs.setLocale(newLocale) }
            }
            val onSelectThemeMode: (AppThemeMode) -> Unit = { newMode ->
                scope.launch { themePrefs.setThemeMode(newMode) }
            }

            if (!checkedAutoSignIn) {
                FullScreenLoader(message = appStrings.loading)
            } else if (currentUser == null) {
                val rememberedAvatarStore = remember(context) { ProfileAvatarStore(context.applicationContext) }
                val rememberedUid = authState.lastUid
                val rememberedLocalAvatar by remember(rememberedUid) {
                    if (rememberedUid != null) rememberedAvatarStore.observeAvatar(rememberedUid)
                    else kotlinx.coroutines.flow.flowOf(LocalAvatarState())
                }.collectAsStateWithLifecycle(initialValue = LocalAvatarState())

                AuthScreen(
                    selectedLocale = persistedLocale,
                    onSelectLocale = onSelectLocale,
                    onAuthSuccess = {
                        val signedInUser = Firebase.auth.currentUser
                        currentUser = signedInUser
                        if (signedInUser != null) {
                            scope.launch {
                                authPrefs.recordSignIn(
                                    email = signedInUser.email,
                                    displayName = signedInUser.displayName,
                                    uid = signedInUser.uid,
                                    avatarUrl = null
                                )
                            }
                        }
                    },
                    credentialManager = credentialManager,
                    rememberedEmail = authState.lastEmail,
                    rememberedDisplayName = authState.lastDisplayName,
                    rememberedAvatarFilePath = rememberedLocalAvatar.filePath,
                    rememberedAvatarVersion = rememberedLocalAvatar.version,
                    rememberedAvatarUrl = null,
                    rememberEmailEnabled = authState.rememberEmail,
                    onToggleRememberEmail = { enabled ->
                        scope.launch {
                            authPrefs.setRememberEmail(enabled)
                            if (!enabled) {
                                clearSavedCredentialState(credentialManager, scope)
                            }
                        }
                    },
                    onForgetRememberedAccount = {
                        scope.launch {
                            authPrefs.forgetRememberedAccount()
                            clearSavedCredentialState(credentialManager, scope)
                        }
                    }
                )
            } else {
                val user = currentUser!!
                key(user.uid) {
                    AuthenticatedWorkspace(
                        uid = user.uid,
                        displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Creator",
                        email = user.email,
                        initialPhotoUrl = user.photoUrl?.toString(),
                        selectedLocale = persistedLocale,
                        themeMode = themeMode,
                        credentialManager = credentialManager,
                        rootScope = scope,
                        onSelectLocale = onSelectLocale,
                        onSelectThemeMode = onSelectThemeMode,
                        onAccountDeleted = { currentUser = null },
                        onSignOut = {
                            val keepEmail = authState.rememberEmail
                            scope.launch {
                                authPrefs.recordExplicitSignOut(keepRememberedEmail = keepEmail)
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    clearCredentialState = !keepEmail,
                                    onSignOutComplete = { currentUser = null }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    uid: String,
    displayName: String,
    email: String?,
    initialPhotoUrl: String?,
    selectedLocale: AppLocale,
    themeMode: AppThemeMode,
    credentialManager: CredentialManager,
    rootScope: CoroutineScope,
    onSelectLocale: (AppLocale) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onAccountDeleted: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val profileStrings = LocalProfileStrings.current
    val databaseId = remember(context) { context.applicationContext.getString(R.string.firestore_database_id) }
    val avatarStore = remember(context) { ProfileAvatarStore(context.applicationContext) }
    val authPrefs = remember(context) { AuthSessionPreferences(context.applicationContext) }
    val avatarState by avatarStore.observeAvatar(uid).collectAsStateWithLifecycle(initialValue = LocalAvatarState())
    val brandLogoLocalCache by avatarStore.observeBrandLogos(uid).collectAsStateWithLifecycle(initialValue = emptyMap())
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    val viewModel: PostPilotViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = PostPilotRepository(db)
                PostPilotViewModel(
                    uid = uid,
                    displayName = displayName,
                    email = email,
                    initialLocale = selectedLocale,
                    repository = repo,
                    initialStrings = strings,
                    mediaStorageRepository = null,
                    localImageCache = avatarStore,
                    initialProfileStrings = profileStrings,
                    initialPhotoUrl = null
                )
            }
        }
    )

    LaunchedEffect(strings, profileStrings) {
        viewModel.updateStrings(strings, profileStrings)
    }

    val accountState by viewModel.accountState.collectAsStateWithLifecycle()
    val brandsState by viewModel.brandsState.collectAsStateWithLifecycle()
    val subscription by viewModel.subscriptionState.collectAsStateWithLifecycle()
    val usage by viewModel.usageState.collectAsStateWithLifecycle()
    val generatedContentState by viewModel.generatedContentState.collectAsStateWithLifecycle()
    val campaignsState by viewModel.campaignsState.collectAsStateWithLifecycle()
    val calendarPostsState by viewModel.calendarPostsState.collectAsStateWithLifecycle()
    val initError by viewModel.initError.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val avatarUploadState by viewModel.avatarUploadState.collectAsStateWithLifecycle()
    val brandLogoUploadStates by viewModel.brandLogoUploadStates.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    val handleLocaleChange: (AppLocale) -> Unit = { newLocale ->
        onSelectLocale(newLocale)
        viewModel.syncLocaleToCloud(newLocale)
    }

    when (val accountUi = accountState) {
        UiState.Loading -> FullScreenLoader(message = strings.loading)
        is UiState.Error -> FullScreenError(
            message = accountUi.message,
            retryLabel = strings.retry,
            onRetry = { viewModel.initializeAccount() }
        )
        is UiState.Success -> {
            val account = accountUi.data
            if (account == null) {
                if (initError != null) {
                    FullScreenError(
                        message = initError.orEmpty(),
                        retryLabel = strings.retry,
                        onRetry = { viewModel.initializeAccount() }
                    )
                } else {
                    FullScreenLoader(message = strings.loading)
                }
            } else if (!account.onboardingCompleted) {
                OnboardingScreen(
                    currentLocale = selectedLocale,
                    isBusy = isBusy,
                    errorMessage = actionMessage,
                    onComplete = { draft ->
                        val pickedLocale = AppLocale.fromCode(draft.preferredLanguage)
                        onSelectLocale(pickedLocale)
                        viewModel.completeOnboarding(draft)
                    },
                    onSignOut = onSignOut
                )
            } else {
                var currentDestination by remember { mutableStateOf(AppDestination.DASHBOARD) }
                if (currentDestination != AppDestination.DASHBOARD) {
                    BackHandler { currentDestination = AppDestination.DASHBOARD }
                }

                LaunchedEffect(uid) {
                    authPrefs.updateAvatarUrl(null)
                }

                val brands: List<BrandProfile> = (brandsState as? UiState.Success)?.data ?: emptyList()
                val activeBrand = brands.firstOrNull { it.id == account.activeBrandId } ?: brands.firstOrNull()
                var dashboardBrandFilter by remember { mutableStateOf(activeBrand?.id) }
                LaunchedEffect(activeBrand?.id) {
                    dashboardBrandFilter = activeBrand?.id
                }
                val allPosts = (generatedContentState as? UiState.Success)?.data ?: emptyList()
                val allCampaigns = (campaignsState as? UiState.Success)?.data ?: emptyList()
                val allDrafts = (calendarPostsState as? UiState.Success)?.data ?: emptyList()
                val scopedPosts = remember(allPosts, dashboardBrandFilter) {
                    allPosts.filter { ContentLibraryHelper.matchesBrandFilter(it.brandId, dashboardBrandFilter) }
                }
                val scopedCampaigns = remember(allCampaigns, dashboardBrandFilter) {
                    allCampaigns.filter { ContentLibraryHelper.matchesBrandFilter(it.brandId, dashboardBrandFilter) }
                }
                val scopedDrafts = remember(allDrafts, dashboardBrandFilter) {
                    ContentLibraryHelper.filterCalendarPosts(allDrafts, dashboardBrandFilter)
                }
                val todayIso = remember { CalendarDateUtils.todayIso() }
                val upcomingDrafts = remember(scopedDrafts, todayIso) {
                    scopedDrafts.filter { it.plannedDate >= todayIso }.sortedBy { it.plannedDate }.take(3)
                }
                val recentPosts = remember(scopedPosts) { scopedPosts.take(3) }

                AdaptiveAppShell(
                    currentDestination = currentDestination,
                    onNavigate = { currentDestination = it },
                    snackbarHostState = snackbarHostState
                ) { contentModifier ->
                    when (currentDestination) {
                        AppDestination.DASHBOARD -> DashboardScreen(
                            displayName = account.displayName.ifBlank { displayName },
                            avatarState = avatarState,
                            avatarUrl = null,
                            activeBrand = activeBrand,
                            activeBrandLogoState = activeBrand?.id?.let { brandLogoLocalCache[it] },
                            brandCount = brands.size,
                            savedPostsCount = scopedPosts.size,
                            campaignsCount = scopedCampaigns.size,
                            plannedDraftsCount = scopedDrafts.size,
                            recentPosts = recentPosts,
                            upcomingDrafts = upcomingDrafts,
                            subscription = subscription,
                            usage = usage,
                            onOpenProfile = { showEditProfileDialog = true },
                            onOpenBrands = { currentDestination = AppDestination.BRANDS },
                            onOpenCreate = { currentDestination = AppDestination.CREATE },
                            onOpenCalendar = { currentDestination = AppDestination.CALENDAR },
                            onOpenLibrary = { currentDestination = AppDestination.LIBRARY },
                            brands = brands,
                            selectedBrandFilter = dashboardBrandFilter,
                            onSelectBrandFilter = { dashboardBrandFilter = it },
                            brandLogoLocalCache = brandLogoLocalCache,
                            modifier = contentModifier
                        )
                        AppDestination.CREATE -> CreateStudioScreen(
                            uid = uid,
                            databaseId = databaseId,
                            activeBrand = activeBrand,
                            activeBrandLogoState = activeBrand?.id?.let { brandLogoLocalCache[it] },
                            subscription = subscription,
                            usage = usage,
                            selectedLocale = selectedLocale,
                            onOpenBrands = { currentDestination = AppDestination.BRANDS },
                            onShowMessage = { message ->
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            },
                            modifier = contentModifier
                        )
                        AppDestination.CALENDAR -> ContentCalendarScreen(
                            calendarState = calendarPostsState,
                            isBusy = isBusy,
                            onCreateDraft = { input, onDone ->
                                viewModel.createCalendarPost(input, onDone)
                            },
                            onUpdateDraft = { id, title, caption, platform, date, status, brandId, onDone ->
                                viewModel.updateCalendarPost(
                                    postId = id,
                                    title = title,
                                    caption = caption,
                                    platform = platform,
                                    plannedDate = date,
                                    status = status,
                                    brandId = brandId,
                                    updateBrandId = true,
                                    onSuccess = onDone
                                )
                            },
                            onDuplicateDraft = { draft ->
                                viewModel.duplicateCalendarPost(draft)
                            },
                            onMoveDraftDate = { draft, newDate, onDone ->
                                viewModel.moveCalendarPostDate(draft, newDate, onDone)
                            },
                            onDeleteDraft = { id -> viewModel.deleteCalendarPost(id) },
                            brands = brands,
                            activeBrandId = activeBrand?.id,
                            brandLogoLocalCache = brandLogoLocalCache,
                            modifier = contentModifier
                        )
                        AppDestination.LIBRARY -> ContentLibraryScreen(
                            brands = brands,
                            postsState = generatedContentState,
                            campaignsState = campaignsState,
                            isBusy = isBusy,
                            onUpdatePost = { id, hook, main, alt, cta, tags, visual, status, onDone ->
                                viewModel.updateGeneratedContent(id, hook, main, alt, cta, tags, visual, status, onDone)
                            },
                            onDeletePost = { id -> viewModel.deleteGeneratedContent(id) },
                            onDeleteCampaign = { id -> viewModel.deleteCampaign(id) },
                            onSchedulePost = { input, onDone ->
                                viewModel.createCalendarPost(input, onDone)
                            },
                            onScheduleCampaign = { campaign, startDate, onDone ->
                                viewModel.scheduleCampaignToCalendar(campaign, startDate, onDone)
                            },
                            onOpenCreate = { currentDestination = AppDestination.CREATE },
                            onShowMessage = { message ->
                                scope.launch { snackbarHostState.showSnackbar(message) }
                            },
                            activeBrandId = activeBrand?.id,
                            brandLogoLocalCache = brandLogoLocalCache,
                            modifier = contentModifier
                        )
                        AppDestination.BRANDS -> BrandProfilesScreen(
                            account = account,
                            fallbackDisplayName = displayName,
                            email = email ?: account.email,
                            avatarState = avatarState,
                            avatarUploadState = avatarUploadState,
                            brandLogoLocalCache = brandLogoLocalCache,
                            brandLogoUploadStates = brandLogoUploadStates,
                            brands = brands,
                            activeBrandId = account.activeBrandId,
                            subscription = subscription,
                            selectedLocale = selectedLocale,
                            themeMode = themeMode,
                            billingProvider = viewModel.billingProvider,
                            isBusy = isBusy,
                            onEditProfile = { showEditProfileDialog = true },
                            onSelectLocale = handleLocaleChange,
                            onSelectThemeMode = onSelectThemeMode,
                            onSetActiveBrand = { viewModel.setActiveBrand(it) },
                            onCreateBrand = { input, setActive, onDone ->
                                viewModel.createBrand(input, setActive, onDone)
                            },
                            onUpdateBrand = { id, input, onDone ->
                                viewModel.updateBrand(id, input, onDone)
                            },
                            onDeleteBrand = { id, nextActive ->
                                viewModel.deleteBrand(id, nextActive)
                            },
                            onUploadBrandLogo = { brandId, jpegBytes ->
                                viewModel.uploadBrandLogo(brandId, jpegBytes)
                            },
                            onRemoveBrandLogo = { brandId ->
                                viewModel.removeBrandLogo(brandId, hasStorageObject = false)
                            },
                            onDismissBrandLogoError = { brandId ->
                                viewModel.clearBrandLogoUploadState(brandId)
                            },
                            onMediaError = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onSignOut = onSignOut,
                            onDeleteAccount = {
                                deleteAccountError = null
                                showDeleteAccountDialog = true
                            },
                            modifier = contentModifier
                        )
                    }
                }

                if (showEditProfileDialog) {
                    EditProfileDialog(
                        account = account,
                        email = email ?: account.email,
                        fallbackDisplayName = displayName,
                        avatarState = avatarState,
                        avatarUploadState = avatarUploadState,
                        isBusy = isBusy,
                        onUploadAvatarBytes = { jpegBytes ->
                            viewModel.uploadUserAvatar(jpegBytes)
                        },
                        onRemovePhoto = {
                            viewModel.removeUserAvatar(hasStorageObject = false)
                        },
                        onDismissUploadError = {
                            viewModel.clearAvatarUploadState()
                        },
                        onPhotoError = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        },
                        onSave = { input ->
                            viewModel.updateUserProfile(
                                input = input,
                                successMessage = profileStrings.profileUpdatedMessage,
                                onSuccess = { savedName ->
                                    scope.launch { authPrefs.updateDisplayName(savedName) }
                                    showEditProfileDialog = false
                                }
                            )
                        },
                        onDismiss = { showEditProfileDialog = false }
                    )
                }

                if (showDeleteAccountDialog) {
                    val accountEmail = email ?: account.email
                    DeleteAccountDialog(
                        email = accountEmail,
                        isDeleting = isDeletingAccount,
                        errorMessage = deleteAccountError,
                        displayName = account.displayName.ifBlank { displayName },
                        avatarState = avatarState,
                        avatarUrl = null,
                        onDismiss = {
                            if (!isDeletingAccount) {
                                showDeleteAccountDialog = false
                                deleteAccountError = null
                            }
                        },
                        onConfirmDelete = {
                            isDeletingAccount = true
                            deleteAccountError = null
                            val appContext = context.applicationContext
                            val successToast = profileStrings.deleteAccountSuccess
                            val cancelledMsg = profileStrings.deleteAccountCancelled
                            reauthenticateAndDeleteUser(
                                context = context,
                                credentialManager = credentialManager,
                                expectedEmail = accountEmail,
                                noActivityError = strings.signInErrorNoActivity,
                                missingConfigError = strings.signInErrorMissingConfig,
                                unexpectedCredentialError = strings.signInErrorUnexpected,
                                emailMismatchError = profileStrings.deleteAccountEmailMismatch,
                                deleteFailedError = profileStrings.deleteAccountFailed,
                                onReauthenticatedDeleteData = {
                                    val deleteResult = viewModel.deleteAllUserOwnedData()
                                    if (deleteResult.isFailure) {
                                        return@reauthenticateAndDeleteUser deleteResult
                                    }
                                    avatarStore.clearAvatar(uid)
                                    authPrefs.forgetRememberedAccount()
                                    authPrefs.recordExplicitSignOut(keepRememberedEmail = false)
                                    Result.success(Unit)
                                },
                                onSuccess = {
                                    Toast.makeText(appContext, successToast, Toast.LENGTH_LONG).show()
                                    onAccountDeleted()
                                },
                                onCancelled = {
                                    isDeletingAccount = false
                                    deleteAccountError = cancelledMsg
                                },
                                onError = { err ->
                                    isDeletingAccount = false
                                    deleteAccountError = err
                                },
                                scope = rootScope
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FullScreenLoader(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PostPilotTheme.colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FullScreenError(
    message: String,
    retryLabel: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PostPilotTheme.colors.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("retry_button")
            ) {
                Text(retryLabel)
            }
        }
    }
}
