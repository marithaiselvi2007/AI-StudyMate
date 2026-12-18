package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class AccentPalette(
    val displayName: String,
    val primaryLight: Color,
    val onPrimaryLight: Color,
    val primaryContainerLight: Color,
    val onPrimaryContainerLight: Color,
    val secondaryLight: Color,
    val tertiaryLight: Color,
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val primaryContainerDark: Color,
    val onPrimaryContainerDark: Color,
    val secondaryDark: Color,
    val tertiaryDark: Color,
) {
    BLUE(
        displayName = "Blue",
        primaryLight = Color(0xFF1D4ED8),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFDBEAFE),
        onPrimaryContainerLight = Color(0xFF0A1F5C),
        secondaryLight = Color(0xFF0D9488),
        tertiaryLight = Color(0xFFEA580C),
        primaryDark = Color(0xFF93C5FD),
        onPrimaryDark = Color(0xFF0B2559),
        primaryContainerDark = Color(0xFF1E3A8A),
        onPrimaryContainerDark = Color(0xFFDBEAFE),
        secondaryDark = Color(0xFF5EEAD4),
        tertiaryDark = Color(0xFFFDBA74),
    ),
    PURPLE(
        displayName = "Purple",
        primaryLight = Color(0xFF6D28D9),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFEDE9FE),
        onPrimaryContainerLight = Color(0xFF2E1065),
        secondaryLight = Color(0xFF0D9488),
        tertiaryLight = Color(0xFFD97706),
        primaryDark = Color(0xFFC4B5FD),
        onPrimaryDark = Color(0xFF3B0764),
        primaryContainerDark = Color(0xFF4C1D95),
        onPrimaryContainerDark = Color(0xFFEDE9FE),
        secondaryDark = Color(0xFF5EEAD4),
        tertiaryDark = Color(0xFFFCD34D),
    ),
    GREEN(
        displayName = "Green",
        primaryLight = Color(0xFF15803D),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFDCFCE7),
        onPrimaryContainerLight = Color(0xFF052E16),
        secondaryLight = Color(0xFF0369A1),
        tertiaryLight = Color(0xFFD97706),
        primaryDark = Color(0xFF86EFAC),
        onPrimaryDark = Color(0xFF052E16),
        primaryContainerDark = Color(0xFF166534),
        onPrimaryContainerDark = Color(0xFFDCFCE7),
        secondaryDark = Color(0xFF7DD3FC),
        tertiaryDark = Color(0xFFFCD34D),
    ),
    TEAL(
        displayName = "Teal",
        primaryLight = Color(0xFF0F766E),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFCCFBF1),
        onPrimaryContainerLight = Color(0xFF042F2E),
        secondaryLight = Color(0xFF1D4ED8),
        tertiaryLight = Color(0xFFD97706),
        primaryDark = Color(0xFF5EEAD4),
        onPrimaryDark = Color(0xFF042F2E),
        primaryContainerDark = Color(0xFF115E59),
        onPrimaryContainerDark = Color(0xFFCCFBF1),
        secondaryDark = Color(0xFF93C5FD),
        tertiaryDark = Color(0xFFFCD34D),
    ),
    ORANGE(
        displayName = "Orange",
        primaryLight = Color(0xFFC2410C),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFFFEDD5),
        onPrimaryContainerLight = Color(0xFF431407),
        secondaryLight = Color(0xFF0F766E),
        tertiaryLight = Color(0xFF1D4ED8),
        primaryDark = Color(0xFFFDBA74),
        onPrimaryDark = Color(0xFF431407),
        primaryContainerDark = Color(0xFF9A3412),
        onPrimaryContainerDark = Color(0xFFFFEDD5),
        secondaryDark = Color(0xFF5EEAD4),
        tertiaryDark = Color(0xFF93C5FD),
    ),
    PINK(
        displayName = "Pink",
        primaryLight = Color(0xFFBE185D),
        onPrimaryLight = Color(0xFFFFFFFF),
        primaryContainerLight = Color(0xFFFCE7F3),
        onPrimaryContainerLight = Color(0xFF500724),
        secondaryLight = Color(0xFF6D28D9),
        tertiaryLight = Color(0xFF0F766E),
        primaryDark = Color(0xFFF9A8D4),
        onPrimaryDark = Color(0xFF500724),
        primaryContainerDark = Color(0xFF9D174D),
        onPrimaryContainerDark = Color(0xFFFCE7F3),
        secondaryDark = Color(0xFFC4B5FD),
        tertiaryDark = Color(0xFF5EEAD4),
    );

    companion object {
        fun fromStored(raw: String?): AccentPalette = when (raw?.uppercase()) {
            "BLUE", "INDIGO" -> BLUE
            "PURPLE" -> PURPLE
            "GREEN", "EMERALD" -> GREEN
            "TEAL" -> TEAL
            "ORANGE", "AMBER" -> ORANGE
            "PINK", "CORAL" -> PINK
            else -> entries.firstOrNull { it.name == raw } ?: BLUE
        }
    }
}

val LightBackground = Color(0xFFF7F8FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEBEEF6)
val LightOnSurface = Color(0xFF131826)
val LightOnSurfaceVariant = Color(0xFF525A6E)
val LightOutline = Color(0xFFCFD6E6)

val DarkBackground = Color(0xFF0D111C)
val DarkSurface = Color(0xFF151B2B)
val DarkSurfaceVariant = Color(0xFF222A3F)
val DarkOnSurface = Color(0xFFEFF2FA)
val DarkOnSurfaceVariant = Color(0xFFA7B0C6)
val DarkOutline = Color(0xFF39425B)

val SuccessGreen = Color(0xFF16A34A)
val WarningAmber = Color(0xFFD97706)
val ErrorCrimson = Color(0xFFDC2626)
