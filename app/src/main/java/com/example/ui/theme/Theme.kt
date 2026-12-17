package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

private val KabootarShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
)

@Composable
fun KabootarKonectTheme(
    darkTheme: Boolean = true,
    accentMode: String = "blue",
    content: @Composable () -> Unit,
) {
    val primaryAccent = when (accentMode) {
        "purple" -> SubtlePurpleSoft
        else -> ElectricBlue
    }
    val secondaryAccent = when (accentMode) {
        "purple" -> ElectricBlue
        else -> SubtlePurple
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primaryAccent,
            onPrimary = CharcoalBg,
            secondary = secondaryAccent,
            onSecondary = Color.White,
            tertiary = OnlineGreen,
            background = CharcoalBg,
            onBackground = TextPrimaryDark,
            surface = CharcoalSurface,
            onSurface = TextPrimaryDark,
            surfaceVariant = CharcoalSurfaceElevated,
            onSurfaceVariant = TextSecondaryDark,
            outline = CharcoalBorder,
            error = DangerRed,
        )
    } else {
        lightColorScheme(
            primary = ElectricBlueDark,
            onPrimary = Color.White,
            secondary = SubtlePurple,
            onSecondary = Color.White,
            tertiary = OnlineGreen,
            background = LightBg,
            onBackground = TextPrimaryLight,
            surface = LightSurface,
            onSurface = TextPrimaryLight,
            surfaceVariant = LightSurfaceElevated,
            onSurfaceVariant = TextSecondaryLight,
            outline = Color(0xFFCBD5E1),
            error = DangerRed,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = KabootarShapes,
        content = content,
    )
}
