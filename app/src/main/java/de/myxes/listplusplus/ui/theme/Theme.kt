package de.myxes.listplusplus.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ListColors {
    val Ink = Color(0xFF19354D)
    val Blue = Color(0xFF155680)
    val OnBlue = Color.White
    val Surface = Color.White
    val BrandContainer = Color(0xFFDFEDF9)
    val Note = Color(0xFFF7F9FD)
    val Placeholder = Color(0xFF6C8395)
    val Scrim = Color(0x52191E41)
    val RowOutline = Color(0xFFCEDAF2)
    val QuietOutline = Color(0xFFE4EBF3)
    val Divider = Color(0xFFDDE0F6)
    val Danger = Color(0xFFAF2627)
    val TagSurface = Color(0xFFEDF5FB)
    val RowHighlight = Color(0xFFEFF8FF)

    /** The gradient outline used by the columns, the search field and highlighted rows. */
    val Frame = Brush.horizontalGradient(listOf(Color(0xFFA596EC), Color(0xFF79AEE6), Color(0xFF66CACA)))

    /** Connection lines, one per tag in this order. Further tags get generated hues. */
    private val Lines = listOf(
        Color(0xFF006CA9), Color(0xFFBE551B), Color(0xFF00816C),
        Color(0xFF874CAC), Color(0xFFA12C69), Color(0xFF586B18)
    )

    fun line(index: Int) = Lines.getOrElse(index) { Color.hsv((index * 137.508f) % 360f, 0.8f, 0.6f) }
}

private val Scheme = lightColorScheme(
    primary = ListColors.Blue,
    onPrimary = Color.White,
    primaryContainer = ListColors.BrandContainer,
    onPrimaryContainer = ListColors.Ink,
    secondary = ListColors.Ink,
    onSecondary = Color.White,
    secondaryContainer = ListColors.BrandContainer,
    onSecondaryContainer = ListColors.Ink,
    background = ListColors.Surface,
    onBackground = ListColors.Ink,
    surface = ListColors.Surface,
    onSurface = ListColors.Ink,
    onSurfaceVariant = ListColors.Ink,
    surfaceContainerLowest = ListColors.Surface,
    surfaceContainerLow = ListColors.Surface,
    surfaceContainer = ListColors.Surface,
    surfaceContainerHigh = ListColors.Surface,
    surfaceContainerHighest = ListColors.Note,
    outline = Color(0xFF7D8FA3),
    outlineVariant = ListColors.Divider,
    error = ListColors.Danger,
    onError = Color.White
)

private val Base = Typography()

private val ListTypography = Typography(
    titleLarge = Base.titleLarge.copy(fontSize = 20.sp),
    titleMedium = Base.titleMedium.copy(fontSize = 18.sp),
    // Dialog titles are as large as the titles of the sheets and screens.
    headlineSmall = Base.headlineSmall.copy(fontSize = 20.sp, lineHeight = 28.sp),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    labelMedium = Base.labelMedium.copy(fontSize = 12.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun ListTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, typography = ListTypography, content = content)
}
