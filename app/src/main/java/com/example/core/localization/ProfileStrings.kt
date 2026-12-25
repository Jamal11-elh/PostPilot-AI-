package com.example.core.localization

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Localized UI strings for user profile management and the Edit Profile sheet/dialog.
 */
@Immutable
data class ProfileStrings(
    val profileSectionTitle: String,
    val editProfileButton: String,
    val editProfileTitle: String,
    val editProfileSubtitle: String,
    val changePhoto: String,
    val removePhoto: String,
    val photoLocalNote: String,
    val displayNameLabel: String,
    val displayNameRequiredError: String,
    val jobTitleLabel: String,
    val jobTitlePlaceholder: String,
    val companyNameLabel: String,
    val companyNamePlaceholder: String,
    val bioLabel: String,
    val bioPlaceholder: String,
    val socialHandleLabel: String,
    val socialHandlePlaceholder: String,
    val websiteLabel: String,
    val websitePlaceholder: String,
    val locationLabel: String,
    val locationPlaceholder: String,
    val emailReadOnlyLabel: String,
    val emailManagedByGoogle: String,
    val saveProfile: String,
    val profileUpdatedMessage: String,
    val photoUpdatedMessage: String,
    val photoRemovedMessage: String,
    val photoSaveFailedMessage: String,
    val avatarContentDescription: String,
    val tapToEditProfileHint: String
)

val LocalProfileStrings = staticCompositionLocalOf { englishProfileStrings }

fun profileStringsFor(locale: AppLocale): ProfileStrings = when (locale) {
    AppLocale.EN -> englishProfileStrings
    AppLocale.FR -> frenchProfileStrings
    AppLocale.ES -> spanishProfileStrings
    AppLocale.AR -> arabicProfileStrings
}

val englishProfileStrings = ProfileStrings(
    profileSectionTitle = "Profile & Account",
    editProfileButton = "Edit profile",
    editProfileTitle = "Edit profile",
    editProfileSubtitle = "Update your name, photo, and creator details.",
    changePhoto = "Change photo",
    removePhoto = "Remove",
    photoLocalNote = "Your profile photo is stored privately on this device. Your name and details sync to the cloud.",
    displayNameLabel = "Display name",
    displayNameRequiredError = "Display name is required.",
    jobTitleLabel = "Role / Job title",
    jobTitlePlaceholder = "e.g. Founder, Creative Director",
    companyNameLabel = "Company / Studio",
    companyNamePlaceholder = "e.g. Aurora Studio",
    bioLabel = "Short bio",
    bioPlaceholder = "Tell collaborators a bit about your work",
    socialHandleLabel = "Primary social handle",
    socialHandlePlaceholder = "@yourhandle",
    websiteLabel = "Website / Portfolio",
    websitePlaceholder = "https://yourdomain.com",
    locationLabel = "Location",
    locationPlaceholder = "City, Country",
    emailReadOnlyLabel = "Google Account email",
    emailManagedByGoogle = "Managed by Google Sign-In",
    saveProfile = "Save profile",
    profileUpdatedMessage = "Profile updated.",
    photoUpdatedMessage = "Profile photo updated.",
    photoRemovedMessage = "Profile photo removed.",
    photoSaveFailedMessage = "Could not update profile photo.",
    avatarContentDescription = "Profile photo",
    tapToEditProfileHint = "Tap to edit profile"
)

val frenchProfileStrings = ProfileStrings(
    profileSectionTitle = "Profil et compte",
    editProfileButton = "Modifier le profil",
    editProfileTitle = "Modifier le profil",
    editProfileSubtitle = "Mettez à jour votre nom, photo et informations.",
    changePhoto = "Changer la photo",
    removePhoto = "Retirer",
    photoLocalNote = "Votre photo est enregistrée localement sur cet appareil. Votre nom et vos infos sont synchronisés.",
    displayNameLabel = "Nom affiché",
    displayNameRequiredError = "Le nom affiché est requis.",
    jobTitleLabel = "Rôle / Poste",
    jobTitlePlaceholder = "ex. Fondateur, Directeur créatif",
    companyNameLabel = "Entreprise / Studio",
    companyNamePlaceholder = "ex. Studio Aurora",
    bioLabel = "Bio courte",
    bioPlaceholder = "Présentez brièvement votre activité",
    socialHandleLabel = "Pseudo social principal",
    socialHandlePlaceholder = "@votrepseudo",
    websiteLabel = "Site web / Portfolio",
    websitePlaceholder = "https://votresite.com",
    locationLabel = "Localisation",
    locationPlaceholder = "Ville, Pays",
    emailReadOnlyLabel = "E-mail Google",
    emailManagedByGoogle = "Géré par Google Sign-In",
    saveProfile = "Enregistrer",
    profileUpdatedMessage = "Profil mis à jour.",
    photoUpdatedMessage = "Photo de profil mise à jour.",
    photoRemovedMessage = "Photo de profil supprimée.",
    photoSaveFailedMessage = "Impossible de mettre à jour la photo.",
    avatarContentDescription = "Photo de profil",
    tapToEditProfileHint = "Appuyer pour modifier le profil"
)

val spanishProfileStrings = ProfileStrings(
    profileSectionTitle = "Perfil y cuenta",
    editProfileButton = "Editar perfil",
    editProfileTitle = "Editar perfil",
    editProfileSubtitle = "Actualiza tu nombre, foto y datos de creador.",
    changePhoto = "Cambiar foto",
    removePhoto = "Quitar",
    photoLocalNote = "Tu foto se guarda de forma privada en este dispositivo. Tu nombre y datos se sincronizan en la nube.",
    displayNameLabel = "Nombre visible",
    displayNameRequiredError = "El nombre visible es obligatorio.",
    jobTitleLabel = "Rol / Cargo",
    jobTitlePlaceholder = "ej. Fundador, Director creativo",
    companyNameLabel = "Empresa / Estudio",
    companyNamePlaceholder = "ej. Estudio Aurora",
    bioLabel = "Biografía corta",
    bioPlaceholder = "Cuéntanos brevemente sobre tu trabajo",
    socialHandleLabel = "Usuario social principal",
    socialHandlePlaceholder = "@tuusuario",
    websiteLabel = "Sitio web / Portafolio",
    websitePlaceholder = "https://tusitio.com",
    locationLabel = "Ubicación",
    locationPlaceholder = "Ciudad, País",
    emailReadOnlyLabel = "Correo de Google",
    emailManagedByGoogle = "Gestionado por Google Sign-In",
    saveProfile = "Guardar perfil",
    profileUpdatedMessage = "Perfil actualizado.",
    photoUpdatedMessage = "Foto de perfil actualizada.",
    photoRemovedMessage = "Foto de perfil eliminada.",
    photoSaveFailedMessage = "No se pudo actualizar la foto.",
    avatarContentDescription = "Foto de perfil",
    tapToEditProfileHint = "Toca para editar el perfil"
)

val arabicProfileStrings = ProfileStrings(
    profileSectionTitle = "الملف الشخصي والحساب",
    editProfileButton = "تعديل الملف",
    editProfileTitle = "تعديل الملف الشخصي",
    editProfileSubtitle = "حدّث اسمك وصورتك ومعلوماتك الشخصية.",
    changePhoto = "تغيير الصورة",
    removePhoto = "إزالة",
    photoLocalNote = "تُحفظ صورتك الشخصية محلياً على هذا الجهاز. تتم مزامنة الاسم والبيانات عبر السحابة.",
    displayNameLabel = "الاسم الظاهر",
    displayNameRequiredError = "الاسم الظاهر مطلوب.",
    jobTitleLabel = "المسمى الوظيفي",
    jobTitlePlaceholder = "مثال: مؤسس، مدير إبداعي",
    companyNameLabel = "الشركة / الاستوديو",
    companyNamePlaceholder = "مثال: استوديو أورورا",
    bioLabel = "نبذة قصيرة",
    bioPlaceholder = "عرّف بنفسك وبعملك باختصار",
    socialHandleLabel = "حساب التواصل الرئيسي",
    socialHandlePlaceholder = "@username",
    websiteLabel = "الموقع الإلكتروني",
    websitePlaceholder = "https://yourdomain.com",
    locationLabel = "الموقع",
    locationPlaceholder = "المدينة، الدولة",
    emailReadOnlyLabel = "بريد حساب Google",
    emailManagedByGoogle = "مُدار بواسطة تسجيل الدخول عبر Google",
    saveProfile = "حفظ الملف",
    profileUpdatedMessage = "تم تحديث الملف الشخصي.",
    photoUpdatedMessage = "تم تحديث صورة الملف الشخصي.",
    photoRemovedMessage = "تمت إزالة صورة الملف الشخصي.",
    photoSaveFailedMessage = "تعذر تحديث صورة الملف الشخصي.",
    avatarContentDescription = "صورة الملف الشخصي",
    tapToEditProfileHint = "اضغط لتعديل الملف الشخصي"
)
