package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.core.data.attemptQuickGoogleSignIn
import com.example.core.data.onGoogleSignInClicked
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalAppStrings
import com.example.ui.components.BrandMarkIcon
import com.example.ui.components.PostPilotWordmark
import com.example.ui.theme.PostPilotTheme

@Immutable
private data class WelcomeCopy(
    val subtitle: String,
    val headline: String,
    val supportingText: String,
    val featureContent: String,
    val featurePhoto: String,
    val featureCampaign: String,
    val rememberedLabel: String,
    val continueAsPrefix: String,
    val useAnotherAccount: String,
    val rememberEmailLabel: String
)

private fun welcomeCopyFor(locale: AppLocale): WelcomeCopy = when (locale) {
    AppLocale.EN -> WelcomeCopy(
        subtitle = "Your AI-powered social media workspace.",
        headline = "Your ideas. Better content.\nStronger brands.",
        supportingText = "Create engaging social content, build campaigns, and manage your brand from one intelligent workspace.",
        featureContent = "AI Content Creation",
        featurePhoto = "Product Photo Assistant",
        featureCampaign = "Campaign Planning",
        rememberedLabel = "Saved account",
        continueAsPrefix = "Continue as",
        useAnotherAccount = "Switch",
        rememberEmailLabel = "Remember this email & stay signed in"
    )
    AppLocale.FR -> WelcomeCopy(
        subtitle = "Votre espace social media propulsé par l'IA.",
        headline = "Vos idées. Un meilleur contenu.\nDes marques plus fortes.",
        supportingText = "Créez du contenu social engageant, lancez vos campagnes et pilotez votre marque depuis un seul espace intelligent.",
        featureContent = "Création de contenu IA",
        featurePhoto = "Assistant photo produit",
        featureCampaign = "Planification de campagnes",
        rememberedLabel = "Compte enregistré",
        continueAsPrefix = "Continuer en tant que",
        useAnotherAccount = "Changer",
        rememberEmailLabel = "Mémoriser cet e-mail et rester connecté"
    )
    AppLocale.ES -> WelcomeCopy(
        subtitle = "Tu espacio de redes sociales impulsado por IA.",
        headline = "Tus ideas. Mejor contenido.\nMarcas más sólidas.",
        supportingText = "Crea contenido social atractivo, diseña campañas y gestiona tu marca desde un solo espacio inteligente.",
        featureContent = "Creación de contenido IA",
        featurePhoto = "Asistente de fotos",
        featureCampaign = "Planificación de campañas",
        rememberedLabel = "Cuenta guardada",
        continueAsPrefix = "Continuar como",
        useAnotherAccount = "Cambiar",
        rememberEmailLabel = "Recordar este correo y mantener la sesión"
    )
    AppLocale.AR -> WelcomeCopy(
        subtitle = "مساحة عملك للتواصل الاجتماعي بالذكاء الاصطناعي.",
        headline = "أفكارك. محتوى أفضل.\nعلامات تجارية أقوى.",
        supportingText = "أنشئ محتوى جذاباً، وخطط حملاتك، وأدر علامتك التجارية من مساحة عمل ذكية واحدة.",
        featureContent = "إنشاء المحتوى بالذكاء الاصطناعي",
        featurePhoto = "مساعد صور المنتجات",
        featureCampaign = "تخطيط الحملات",
        rememberedLabel = "الحساب المحفوظ",
        continueAsPrefix = "المتابعة باسم",
        useAnotherAccount = "تبديل",
        rememberEmailLabel = "تذكر هذا البريد الإلكتروني والبقاء متصلاً"
    )
}

@Composable
fun AuthScreen(
    selectedLocale: AppLocale,
    onSelectLocale: (AppLocale) -> Unit,
    onAuthSuccess: () -> Unit,
    credentialManager: CredentialManager? = null,
    rememberedEmail: String? = null,
    rememberedDisplayName: String? = null,
    rememberEmailEnabled: Boolean = true,
    onToggleRememberEmail: (Boolean) -> Unit = {},
    onForgetRememberedAccount: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val colors = PostPilotTheme.colors
    val copy = remember(selectedLocale) { welcomeCopyFor(selectedLocale) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeCredentialManager = credentialManager ?: remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_welcome_hero_1798150996231)
    } else {
        null
    }

    val washAlpha = if (colors.isDark) 0.09f else 0.06f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.18f)
                val radius = size.maxDimension * 0.58f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = washAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                )
                onDrawBehind {
                    drawCircle(
                        brush = glowBrush,
                        radius = radius,
                        center = center
                    )
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minViewportHeight = maxHeight
            val isCompactHeight = maxHeight < 700.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minViewportHeight)
                    .padding(horizontal = 24.dp, vertical = if (isCompactHeight) 14.dp else 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .heightIn(min = minViewportHeight - if (isCompactHeight) 28.dp else 40.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 18.dp)
                ) {
                    // 1. Top Brand Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BrandMarkIcon(size = 40.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            PostPilotWordmark(fontSize = 19.sp)
                            Text(
                                text = copy.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 2. Compact Language Selector (EN / FR / ES / AR)
                    WelcomeLanguageSelector(
                        selectedLocale = selectedLocale,
                        onSelectLocale = onSelectLocale
                    )

                    // 3. Distinctive AI Marketing Hero Illustration Surface
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.elevatedSurface)
                            .border(1.dp, colors.border, RoundedCornerShape(20.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_welcome_hero_1798150996231,
                            contentDescription = copy.subtitle,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(if (isCompactHeight) 16f / 8.5f else 16f / 9.2f)
                        )
                        val scrimColor = colors.surface.copy(alpha = if (colors.isDark) 0.45f else 0.25f)
                        val heroScrim = remember(scrimColor) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    scrimColor
                                )
                            )
                        }
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(heroScrim)
                        )
                    }

                    // 4. Main Headline & Supporting Copy
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = copy.headline,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = if (isCompactHeight) 25.sp else 27.sp,
                                lineHeight = if (isCompactHeight) 31.sp else 34.sp,
                                letterSpacing = (-0.5).sp
                            ),
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = copy.supportingText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.5.sp,
                                lineHeight = 21.sp
                            ),
                            color = colors.textSecondary
                        )
                    }

                    // 5. Three Compact Feature Highlights
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WelcomeFeatureRow(
                            icon = Icons.Rounded.AutoAwesome,
                            label = copy.featureContent,
                            iconTint = colors.primary,
                            iconBg = colors.primarySoft
                        )
                        WelcomeFeatureRow(
                            icon = Icons.Rounded.PhotoCamera,
                            label = copy.featurePhoto,
                            iconTint = colors.gold,
                            iconBg = colors.goldSoft
                        )
                        WelcomeFeatureRow(
                            icon = Icons.Rounded.CalendarMonth,
                            label = copy.featureCampaign,
                            iconTint = colors.secondary,
                            iconBg = colors.secondarySoft
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // 6. Enterprise Authentication Dock
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (errorMessage != null) {
                                Surface(
                                    color = colors.errorSoft,
                                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = colors.error,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = errorMessage.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }

                            if (!rememberedEmail.isNullOrBlank()) {
                                Surface(
                                    color = colors.elevatedSurface,
                                    border = BorderStroke(1.dp, colors.border),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("remembered_account_card")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        val initialLetter = (rememberedDisplayName ?: rememberedEmail)
                                            .trim()
                                            .firstOrNull()
                                            ?.uppercase() ?: "P"
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(colors.primarySoft)
                                                .border(1.dp, colors.primary.copy(alpha = 0.4f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = initialLetter,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rememberedDisplayName?.takeIf { it.isNotBlank() }
                                                    ?: copy.rememberedLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = rememberedEmail,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                errorMessage = null
                                                onForgetRememberedAccount()
                                                isLoading = true
                                                onGoogleSignInClicked(
                                                    context = context,
                                                    credentialManager = activeCredentialManager,
                                                    noActivityError = strings.signInErrorNoActivity,
                                                    missingConfigError = strings.signInErrorMissingConfig,
                                                    unexpectedCredentialError = strings.signInErrorUnexpected,
                                                    onAuthSuccess = {
                                                        isLoading = false
                                                        onAuthSuccess()
                                                    },
                                                    onAuthError = { msg ->
                                                        isLoading = false
                                                        errorMessage = msg
                                                    },
                                                    onAuthCancelled = {
                                                        isLoading = false
                                                    },
                                                    scope = scope
                                                )
                                            },
                                            enabled = !isLoading,
                                            modifier = Modifier.testTag("use_another_account_button")
                                        ) {
                                            Text(
                                                text = copy.useAnotherAccount,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            val hasRemembered = !rememberedEmail.isNullOrBlank()
                            val buttonLabel = if (hasRemembered) {
                                val shortName = rememberedDisplayName
                                    ?.trim()
                                    ?.substringBefore(" ")
                                    ?.takeIf { it.isNotBlank() }
                                    ?: rememberedEmail!!.substringBefore("@")
                                "${copy.continueAsPrefix} $shortName"
                            } else {
                                strings.signInWithGoogle
                            }

                            Button(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    if (hasRemembered) {
                                        attemptQuickGoogleSignIn(
                                            context = context,
                                            credentialManager = activeCredentialManager,
                                            noActivityError = strings.signInErrorNoActivity,
                                            missingConfigError = strings.signInErrorMissingConfig,
                                            unexpectedCredentialError = strings.signInErrorUnexpected,
                                            onAuthSuccess = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            },
                                            onAuthCancelled = {
                                                isLoading = false
                                            },
                                            scope = scope
                                        )
                                    } else {
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = activeCredentialManager,
                                            noActivityError = strings.signInErrorNoActivity,
                                            missingConfigError = strings.signInErrorMissingConfig,
                                            unexpectedCredentialError = strings.signInErrorUnexpected,
                                            onAuthSuccess = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onAuthError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            },
                                            onAuthCancelled = {
                                                isLoading = false
                                            },
                                            scope = scope
                                        )
                                    }
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary,
                                    disabledContainerColor = colors.primary.copy(alpha = 0.5f),
                                    disabledContentColor = colors.onPrimary.copy(alpha = 0.8f)
                                ),
                                elevation = ButtonDefaults.buttonElevation(
                                    defaultElevation = 0.dp,
                                    pressedElevation = 0.dp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = colors.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = buttonLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleRememberEmail(!rememberEmailEnabled) }
                                    .padding(horizontal = 2.dp, vertical = 2.dp)
                                    .testTag("remember_email_toggle"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Checkbox(
                                    checked = rememberEmailEnabled,
                                    onCheckedChange = onToggleRememberEmail,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = colors.primary,
                                        checkmarkColor = colors.onPrimary,
                                        uncheckedColor = colors.textMuted
                                    )
                                )
                                Text(
                                    text = copy.rememberEmailLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = colors.gold,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(13.dp)
                                )
                                Text(
                                    text = strings.signInNote,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp
                                    ),
                                    color = colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeLanguageSelector(
    selectedLocale: AppLocale,
    onSelectLocale: (AppLocale) -> Unit
) {
    val colors = PostPilotTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.elevatedSurface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AppLocale.entries.forEach { locale ->
            val selected = locale == selectedLocale
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) colors.surface else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) colors.primary.copy(alpha = 0.5f) else Color.Transparent,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .clickable { onSelectLocale(locale) }
                    .testTag("lang_chip_${locale.code}")
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = locale.nativeLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = if (selected) colors.textPrimary else colors.textSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    iconBg: Color
) {
    val colors = PostPilotTheme.colors
    Surface(
        color = colors.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
