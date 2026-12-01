package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Default Theme: Scholarly Emerald
val EmeraldPrimary = Color(0xFF0D6E5C)
val OnEmeraldPrimary = Color(0xFFFFFFFF)
val EmeraldContainer = Color(0xFFC8EFE5)
val OnEmeraldContainer = Color(0xFF00201A)

val AmberSecondary = Color(0xFFD97706)
val OnAmberSecondary = Color(0xFFFFFFFF)
val AmberContainer = Color(0xFFFFE5C2)
val OnAmberContainer = Color(0xFF2B1700)

val IndigoTertiary = Color(0xFF2E5A88)
val OnIndigoTertiary = Color(0xFFFFFFFF)
val IndigoContainer = Color(0xFFD6E4F5)
val OnIndigoTertiaryContainer = Color(0xFF0A1D33)

val IvoryBackground = Color(0xFFFAF8F3)
val SlateInk = Color(0xFF18222D)
val WarmParchment = Color(0xFFF2EFE7)
val CrispSurface = Color(0xFFFFFFFF)
val MutedSlate = Color(0xFF536170)
val SoftOutline = Color(0xFFD8D2C5)

// Dark Theme Base
val DarkEmeraldPrimary = Color(0xFF5CD6BC)
val DarkOnEmeraldPrimary = Color(0xFF00382D)
val DarkEmeraldContainer = Color(0xFF005143)
val DarkOnEmeraldContainer = Color(0xFFC8EFE5)

val DarkAmberSecondary = Color(0xFFFBBF24)
val DarkOnAmberSecondary = Color(0xFF422C00)
val DarkAmberContainer = Color(0xFF5F4100)
val DarkOnAmberContainer = Color(0xFFFFE5C2)

val DarkObsidianBackground = Color(0xFF0F171A)
val DarkSurface = Color(0xFF162126)
val DarkSurfaceVariant = Color(0xFF213037)
val DarkInk = Color(0xFFECEFF1)
val DarkMutedInk = Color(0xFFA9B7BE)
val DarkOutline = Color(0xFF364852)

// Semantic Quiz Feedback Colors
val CorrectGreen = Color(0xFF15803D)
val CorrectGreenContainer = Color(0xFFDCFCE7)
val WrongRed = Color(0xFFC62828)
val WrongRedContainer = Color(0xFFFEE2E2)
val WarningAmber = Color(0xFFB45309)
val WarningAmberContainer = Color(0xFFFEF3C7)

enum class AppThemeStyle(
    val id: String,
    val labelAr: String,
    val costCoins: Int,
    val lightPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightBackground: Color,
    val darkPrimary: Color,
    val darkPrimaryContainer: Color,
) {
    EMERALD(
        id = "EMERALD",
        labelAr = "الزمرد الأكاديمي",
        costCoins = 40,
        lightPrimary = EmeraldPrimary,
        lightPrimaryContainer = EmeraldContainer,
        lightSecondary = AmberSecondary,
        lightSecondaryContainer = AmberContainer,
        lightBackground = IvoryBackground,
        darkPrimary = DarkEmeraldPrimary,
        darkPrimaryContainer = DarkEmeraldContainer,
    ),
    ROYAL_BLUE(
        id = "ROYAL_BLUE",
        labelAr = "الأزرق الملكي",
        costCoins = 0,
        lightPrimary = Color(0xFF1565C0),
        lightPrimaryContainer = Color(0xFFD6E4FF),
        lightSecondary = Color(0xFF0284C7),
        lightSecondaryContainer = Color(0xFFE0F2FE),
        lightBackground = Color(0xFFF4F8FF),
        darkPrimary = Color(0xFF60A5FA),
        darkPrimaryContainer = Color(0xFF1E3A8A),
    ),
    GALAXY_VIOLET(
        id = "GALAXY_VIOLET",
        labelAr = "بنفسجي المجرة",
        costCoins = 70,
        lightPrimary = Color(0xFF6D28D9),
        lightPrimaryContainer = Color(0xFFEDE9FE),
        lightSecondary = Color(0xFFDB2777),
        lightSecondaryContainer = Color(0xFFFCE7F3),
        lightBackground = Color(0xFFFAF7FF),
        darkPrimary = Color(0xFFA78BFA),
        darkPrimaryContainer = Color(0xFF4C1D95),
    ),
    DESERT_CORAL(
        id = "DESERT_CORAL",
        labelAr = "مرجان الصحراء",
        costCoins = 100,
        lightPrimary = Color(0xFFC2410C),
        lightPrimaryContainer = Color(0xFFFFEDD5),
        lightSecondary = Color(0xFF0F766E),
        lightSecondaryContainer = Color(0xFFCCFBF1),
        lightBackground = Color(0xFFFFFBF5),
        darkPrimary = Color(0xFFFB923C),
        darkPrimaryContainer = Color(0xFF7C2D12),
    ),
    JASMINE_ROSE(
        id = "JASMINE_ROSE",
        labelAr = "ورد الياسمين",
        costCoins = 120,
        lightPrimary = Color(0xFFBE185D),
        lightPrimaryContainer = Color(0xFFFCE7F3),
        lightSecondary = Color(0xFFD97706),
        lightSecondaryContainer = Color(0xFFFEF3C7),
        lightBackground = Color(0xFFFFF8FA),
        darkPrimary = Color(0xFFF472B6),
        darkPrimaryContainer = Color(0xFF831843),
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle = entries.firstOrNull { it.id == id } ?: EMERALD
    }
}

enum class TutorAvatar(
    val id: String,
    val emoji: String,
    val labelAr: String,
    val costCoins: Int,
) {
    OWL("OWL", "🦉", "البومة الحكيمة", 0),
    SCHOLAR("SCHOLAR", "🎓", "الطالب المتفوق", 35),
    ASTRONAUT("ASTRONAUT", "🧑‍🚀", "رائد الفضاء", 60),
    CALLIGRAPHER("CALLIGRAPHER", "✒️", "الخطاط المبدع", 85),
    LION("LION", "🦁", "الأسد الشجاع", 110);

    companion object {
        fun fromId(id: String?): TutorAvatar = entries.firstOrNull { it.id == id } ?: OWL
    }
}
