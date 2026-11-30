package com.minmtools.mount.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minmtools.mount.R

private val departure = FontFamily(Font(R.font.departure_mono_regular))
private fun TextStyle.branded() = copy(fontFamily = departure, fontWeight = FontWeight.Normal)
private val type = Typography().run {
    copy(
        displayLarge = displayLarge.branded(), displayMedium = displayMedium.branded(), displaySmall = displaySmall.branded(),
        headlineLarge = headlineLarge.branded(), headlineMedium = headlineMedium.branded(), headlineSmall = headlineSmall.branded(),
        titleLarge = titleLarge.branded(), titleMedium = titleMedium.branded(), titleSmall = titleSmall.branded(),
        bodyLarge = bodyLarge.branded(), bodyMedium = bodyMedium.branded(), bodySmall = bodySmall.branded(),
        labelLarge = labelLarge.branded(), labelMedium = labelMedium.branded(), labelSmall = labelSmall.branded()
    )
}
private val square = RoundedCornerShape(0.dp)

@Composable
internal fun MountTheme(content: @Composable () -> Unit) {
    val base = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    val paper = colorResource(R.color.mount_canvas)
    val ink = colorResource(R.color.mount_ink)
    val muted = colorResource(R.color.mount_muted)
    val tint = colorResource(R.color.mount_tint)
    val line = colorResource(R.color.mount_line)
    MaterialTheme(
        typography = type,
        shapes = Shapes(square, square, square, square, square),
        colorScheme = base.copy(
            primary = ink, onPrimary = paper, primaryContainer = tint, onPrimaryContainer = ink,
            secondary = ink, onSecondary = paper, secondaryContainer = ink, onSecondaryContainer = paper,
            surface = paper, onSurface = ink, background = paper, onBackground = ink,
            surfaceVariant = tint, onSurfaceVariant = muted, outline = muted, outlineVariant = line,
            surfaceTint = ink, surfaceContainer = tint, surfaceContainerHigh = tint,
            surfaceContainerHighest = tint, inverseSurface = ink, inverseOnSurface = paper
        ),
        content = content
    )
}

@Composable
internal fun MountWordmark(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(R.drawable.mount_logo), null, Modifier.size(width = 26.dp, height = 28.dp), tint = color)
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = color)
    }
}
