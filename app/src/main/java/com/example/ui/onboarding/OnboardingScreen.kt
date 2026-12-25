package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalAppStrings
import com.example.core.model.OnboardingDraft
import com.example.core.model.SocialPlatform
import com.example.ui.components.BrandMarkIcon
import com.example.ui.components.appTextFieldColors
import com.example.ui.theme.PostPilotTheme

// Canonical values saved to Firestore stay stable across locales.
private val DEFAULT_CATEGORIES = listOf(
    "Ecommerce",
    "Local Business",
    "SaaS & Tech",
    "Coaching & Education",
    "Hospitality & Food",
    "Creative Agency"
)

private val DEFAULT_GOALS = listOf(
    "Brand awareness",
    "Product sales",
    "Audience growth",
    "Lead generation",
    "Community engagement",
    "Launch campaign"
)

private fun stepLabelFor(locale: AppLocale, stepNumber: Int): String = when (locale) {
    AppLocale.EN -> "Step $stepNumber of 3"
    AppLocale.FR -> "Étape $stepNumber sur 3"
    AppLocale.ES -> "Paso $stepNumber de 3"
    AppLocale.AR -> "الخطوة $stepNumber من 3"
}

private fun stepHelperFor(locale: AppLocale, stepIndex: Int): String = when (locale) {
    AppLocale.EN -> when (stepIndex) {
        0 -> "Tell us about your brand so AI outputs stay grounded in your business."
        1 -> "Define who you speak to and how your brand should sound."
        else -> "Pick your primary goals and active channels to personalize suggestions."
    }
    AppLocale.FR -> when (stepIndex) {
        0 -> "Présentez votre marque pour que l'IA reste fidèle à votre activité."
        1 -> "Définissez votre audience et le ton de votre marque."
        else -> "Choisissez vos objectifs et vos réseaux principaux."
    }
    AppLocale.ES -> when (stepIndex) {
        0 -> "Cuéntanos sobre tu marca para que la IA se adapte a tu negocio."
        1 -> "Define tu audiencia y la voz de tu marca."
        else -> "Elige tus objetivos y canales principales."
    }
    AppLocale.AR -> when (stepIndex) {
        0 -> "أخبرنا عن علامتك التجارية لتكون نتائج الذكاء الاصطناعي دقيقة."
        1 -> "حدد جمهورك المستهدف ونبرة صوت علامتك التجارية."
        else -> "اختر أهدافك وقنواتك الرئيسية لتخصيص الاقتراحات."
    }
}

private fun localizeCategory(key: String, locale: AppLocale): String = when (locale) {
    AppLocale.EN -> key
    AppLocale.FR -> when (key) {
        "Ecommerce" -> "E-commerce"
        "Local Business" -> "Commerce local"
        "SaaS & Tech" -> "SaaS & Tech"
        "Coaching & Education" -> "Coaching & Formation"
        "Hospitality & Food" -> "Restauration & Hôtellerie"
        "Creative Agency" -> "Agence créative"
        else -> key
    }
    AppLocale.ES -> when (key) {
        "Ecommerce" -> "Comercio electrónico"
        "Local Business" -> "Negocio local"
        "SaaS & Tech" -> "SaaS y Tecnología"
        "Coaching & Education" -> "Coaching y Educación"
        "Hospitality & Food" -> "Gastronomía y Turismo"
        "Creative Agency" -> "Agencia creativa"
        else -> key
    }
    AppLocale.AR -> when (key) {
        "Ecommerce" -> "التجارة الإلكترونية"
        "Local Business" -> "نشاط محلي"
        "SaaS & Tech" -> "البرمجيات والتقنية"
        "Coaching & Education" -> "التدريب والتعليم"
        "Hospitality & Food" -> "الضيافة والمطاعم"
        "Creative Agency" -> "وكالة إبداعية"
        else -> key
    }
}

private fun localizeGoal(key: String, locale: AppLocale): String = when (locale) {
    AppLocale.EN -> key
    AppLocale.FR -> when (key) {
        "Brand awareness" -> "Notoriété"
        "Product sales" -> "Ventes produits"
        "Audience growth" -> "Croissance d'audience"
        "Lead generation" -> "Acquisition de leads"
        "Community engagement" -> "Engagement communauté"
        "Launch campaign" -> "Lancement de campagne"
        else -> key
    }
    AppLocale.ES -> when (key) {
        "Brand awareness" -> "Reconocimiento"
        "Product sales" -> "Ventas de productos"
        "Audience growth" -> "Crecimiento"
        "Lead generation" -> "Captación de leads"
        "Community engagement" -> "Interacción"
        "Launch campaign" -> "Lanzamiento"
        else -> key
    }
    AppLocale.AR -> when (key) {
        "Brand awareness" -> "الوعي بالعلامة"
        "Product sales" -> "مبيعات المنتجات"
        "Audience growth" -> "نمو الجمهور"
        "Lead generation" -> "جذب العملاء"
        "Community engagement" -> "تفاعل المجتمع"
        "Launch campaign" -> "حملة إطلاق"
        else -> key
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    currentLocale: AppLocale,
    isBusy: Boolean,
    errorMessage: String?,
    onComplete: (OnboardingDraft) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var step by remember { mutableIntStateOf(0) }
    var validationError by remember { mutableStateOf<String?>(null) }

    var businessName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DEFAULT_CATEGORIES.first()) }
    var website by remember { mutableStateOf("") }
    var targetCountry by remember { mutableStateOf("United States") }
    var targetAudience by remember { mutableStateOf("") }
    var preferredLanguage by remember { mutableStateOf(currentLocale.code) }
    var brandPersonality by remember { mutableStateOf("") }
    var selectedGoals by remember { mutableStateOf(setOf("Brand awareness")) }
    var selectedPlatforms by remember { mutableStateOf(setOf(SocialPlatform.INSTAGRAM.key)) }

    BackHandler(enabled = step > 0 && !isBusy) {
        validationError = null
        step -= 1
    }

    val colors = PostPilotTheme.colors
    val fieldColors = appTextFieldColors()

    val stepLabels = listOf(
        strings.onboardingStep1,
        strings.onboardingStep2,
        strings.onboardingStep3
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.10f)
                val radius = size.maxDimension * 0.52f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = if (colors.isDark) 0.09f else 0.055f),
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
            val verticalPadding = if (isCompactHeight) 14.dp else 20.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minViewportHeight)
                    .padding(horizontal = 22.dp, vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .heightIn(min = minViewportHeight - (verticalPadding * 2)),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 16.dp else 20.dp)
                ) {
                    // 1. Clean Top Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            BrandMarkIcon(size = 38.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = strings.onboardingTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 18.sp,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stepLabelFor(currentLocale, step + 1),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                    color = colors.primary,
                                    maxLines = 1
                                )
                            }
                        }
                        TextButton(
                            onClick = onSignOut,
                            enabled = !isBusy,
                            modifier = Modifier.testTag("onboarding_sign_out")
                        ) {
                            Text(
                                text = strings.signOut,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // 2. Refined Stepped Progress Indicator
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        stepLabels.forEachIndexed { index, label ->
                            val active = index == step
                            val completed = index < step
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            when {
                                                completed -> colors.success
                                                active -> colors.primary
                                                else -> colors.border
                                            }
                                        )
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    completed -> colors.success
                                                    active -> colors.primary
                                                    else -> colors.surface
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (completed) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = colors.background,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "${index + 1}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = if (active) colors.onPrimary else colors.textMuted,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            active -> colors.textPrimary
                                            completed -> colors.success
                                            else -> colors.textMuted
                                        },
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 3. Elevated Step Card
                    Surface(
                        color = colors.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedContent(
                            targetState = step,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "onboarding_step_content"
                        ) { currentStep ->
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                val (headerIcon, headerTitle) = when (currentStep) {
                                    0 -> Icons.Rounded.BusinessCenter to strings.onboardingStep1
                                    1 -> Icons.Rounded.Groups to strings.onboardingStep2
                                    else -> Icons.Rounded.RocketLaunch to strings.onboardingStep3
                                }
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(colors.primarySoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = headerIcon,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = headerTitle,
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontSize = 20.sp,
                                                letterSpacing = (-0.3).sp
                                            ),
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = stepHelperFor(currentLocale, currentStep),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            ),
                                            color = colors.textSecondary
                                        )
                                    }
                                }

                                when (currentStep) {
                                    0 -> {
                                        OutlinedTextField(
                                            value = businessName,
                                            onValueChange = { businessName = it; validationError = null },
                                            label = { Text(strings.businessNameLabel) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = fieldColors,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_business_name")
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = strings.businessCategoryLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.textPrimary
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                DEFAULT_CATEGORIES.forEach { option ->
                                                    SelectableOnboardingPill(
                                                        label = localizeCategory(option, currentLocale),
                                                        selected = category == option,
                                                        onClick = { category = option }
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = targetCountry,
                                            onValueChange = { targetCountry = it; validationError = null },
                                            label = { Text(strings.targetCountryLabel) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = fieldColors,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_country")
                                        )

                                        OutlinedTextField(
                                            value = website,
                                            onValueChange = { website = it },
                                            label = { Text(strings.websiteOptionalLabel) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = fieldColors,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    1 -> {
                                        OutlinedTextField(
                                            value = targetAudience,
                                            onValueChange = { targetAudience = it; validationError = null },
                                            label = { Text(strings.targetAudienceLabel) },
                                            minLines = 2,
                                            maxLines = 4,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = fieldColors,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_audience")
                                        )

                                        OutlinedTextField(
                                            value = brandPersonality,
                                            onValueChange = { brandPersonality = it; validationError = null },
                                            label = { Text(strings.brandPersonalityLabel) },
                                            minLines = 2,
                                            maxLines = 3,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = fieldColors,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_personality")
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = strings.preferredLanguageLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.textPrimary
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                AppLocale.entries.forEach { loc ->
                                                    SelectableOnboardingPill(
                                                        label = loc.nativeLabel,
                                                        selected = preferredLanguage == loc.code,
                                                        onClick = { preferredLanguage = loc.code }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    else -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = strings.marketingGoalsLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.textPrimary
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                DEFAULT_GOALS.forEach { goal ->
                                                    val selected = goal in selectedGoals
                                                    SelectableOnboardingPill(
                                                        label = localizeGoal(goal, currentLocale),
                                                        selected = selected,
                                                        onClick = {
                                                            selectedGoals = if (selected) {
                                                                selectedGoals - goal
                                                            } else {
                                                                selectedGoals + goal
                                                            }
                                                            validationError = null
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = strings.socialPlatformsLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.textPrimary
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                SocialPlatform.entries.forEach { platform ->
                                                    val selected = platform.key in selectedPlatforms
                                                    SelectableOnboardingPill(
                                                        label = platform.label,
                                                        selected = selected,
                                                        onClick = {
                                                            selectedPlatforms = if (selected) {
                                                                selectedPlatforms - platform.key
                                                            } else {
                                                                selectedPlatforms + platform.key
                                                            }
                                                            validationError = null
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val displayError = validationError ?: errorMessage
                    if (!displayError.isNullOrBlank()) {
                        Surface(
                            color = colors.errorSoft,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.error.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = displayError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // 4. Bottom Action Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (step > 0) {
                            OutlinedButton(
                                onClick = {
                                    validationError = null
                                    step -= 1
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.borderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = colors.textPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("onboarding_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.back,
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                    maxLines = 1
                                )
                            }
                        }

                        Button(
                            onClick = {
                                when (step) {
                                    0 -> {
                                        if (businessName.isBlank() || targetCountry.isBlank()) {
                                            validationError = strings.validationRequired
                                        } else {
                                            validationError = null
                                            step = 1
                                        }
                                    }
                                    1 -> {
                                        if (targetAudience.isBlank() || brandPersonality.isBlank()) {
                                            validationError = strings.validationRequired
                                        } else {
                                            validationError = null
                                            step = 2
                                        }
                                    }
                                    else -> {
                                        if (selectedGoals.isEmpty() || selectedPlatforms.isEmpty()) {
                                            validationError = strings.validationSelectOne
                                        } else {
                                            validationError = null
                                            onComplete(
                                                OnboardingDraft(
                                                    businessName = businessName.trim(),
                                                    category = category,
                                                    website = website.trim(),
                                                    targetAudience = targetAudience.trim(),
                                                    targetCountry = targetCountry.trim(),
                                                    preferredLanguage = preferredLanguage,
                                                    brandPersonality = brandPersonality.trim(),
                                                    marketingGoals = selectedGoals.toList(),
                                                    platforms = selectedPlatforms.toList()
                                                )
                                            )
                                        }
                                    }
                                }
                            },
                            enabled = !isBusy,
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
                                .weight(1f)
                                .height(52.dp)
                                .testTag(if (step < 2) "onboarding_next_button" else "onboarding_finish_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = colors.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (step < 2) strings.next else strings.finishSetup,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1
                            )
                            if (!isBusy) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (step < 2) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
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
private fun SelectableOnboardingPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = PostPilotTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Surface(
        color = if (selected) colors.primarySoft else colors.elevatedSurface,
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) colors.primary.copy(alpha = 0.8f) else colors.border
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) colors.textPrimary else colors.textSecondary,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}
