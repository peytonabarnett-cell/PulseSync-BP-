package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = RoseCrimsonLight,
    onPrimary = Color(0xFF2B0009),
    primaryContainer = RoseCrimsonContainerDark,
    onPrimaryContainer = OnRoseCrimsonContainerDark,
    secondary = MintTealLight,
    onSecondary = Color(0xFF00201E),
    secondaryContainer = MintTealContainerDark,
    onSecondaryContainer = OnMintTealContainerDark,
    tertiary = AmberGoldDark,
    onTertiary = Color(0xFF2A1800),
    tertiaryContainer = AmberGoldContainerDark,
    onTertiaryContainer = OnAmberGoldContainerDark,
    background = ObsidianBg,
    onBackground = CrispOffWhite,
    surface = ObsidianSurface,
    onSurface = CrispOffWhite,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = CoolMutedInk,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF252C37),
    error = Color(0xFFF87171),
    onError = Color(0xFF3F0B0B)
)

private val LightColorScheme = lightColorScheme(
    primary = ArterialCrimson,
    onPrimary = Color.White,
    primaryContainer = ArterialCrimsonContainer,
    onPrimaryContainer = OnArterialCrimsonContainer,
    secondary = ClinicalTeal,
    onSecondary = Color.White,
    secondaryContainer = ClinicalTealContainer,
    onSecondaryContainer = OnClinicalTealContainer,
    tertiary = AmberWarm,
    onTertiary = Color.White,
    tertiaryContainer = AmberWarmContainer,
    onTertiaryContainer = OnAmberWarmContainer,
    background = AlabasterBg,
    onBackground = CharcoalInk,
    surface = PorcelainSurface,
    onSurface = CharcoalInk,
    surfaceVariant = WarmSandSurfaceVariant,
    onSurfaceVariant = SlateMutedInk,
    outline = WarmStoneOutline,
    outlineVariant = Color(0xFFEBE5DC),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PulseSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
