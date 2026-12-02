package com.technolifestyle.ai.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class AiExtendedColors(
	val isDark: Boolean,
	val backgroundTop: Color,
	val backgroundBottom: Color,
	val ambientGlow: Color,
	val accent: Color,
	val cardSurface: Color,
	val cardBorder: Color,
	val userBubble: Color,
	val userBubbleBorder: Color,
	val userBubbleText: Color,
	val errorBorder: Color,
	val statusOnline: Color
)

val LocalAiColors = staticCompositionLocalOf {
	AiExtendedColors(
		isDark = true,
		backgroundTop = DarkBackgroundTop,
		backgroundBottom = DarkBackgroundBottom,
		ambientGlow = DarkAmbientGlow,
		accent = DarkPrimary,
		cardSurface = DarkCardSurface,
		cardBorder = DarkCardBorder,
		userBubble = DarkUserBubble,
		userBubbleBorder = DarkUserBubbleBorder,
		userBubbleText = DarkUserBubbleText,
		errorBorder = DarkErrorBorder,
		statusOnline = DarkTertiary
	)
}

private val DarkColorScheme = darkColorScheme(
	primary = DarkPrimary,
	onPrimary = DarkOnPrimary,
	secondary = DarkSecondary,
	onSecondary = DarkOnSecondary,
	tertiary = DarkTertiary,
	background = DarkBackgroundTop,
	onBackground = DarkOnSurface,
	surface = DarkSurface,
	onSurface = DarkOnSurface,
	surfaceVariant = DarkSurfaceVariant,
	onSurfaceVariant = DarkOnSurfaceVariant,
	surfaceContainerLow = DarkCardSurface,
	secondaryContainer = Color(0xFF1D2233),
	onSecondaryContainer = Color(0xFFC7D2FE),
	error = DarkError,
	errorContainer = DarkErrorContainer,
	onErrorContainer = DarkOnErrorContainer
)

private val LightColorScheme = lightColorScheme(
	primary = LightPrimary,
	onPrimary = LightOnPrimary,
	secondary = LightSecondary,
	onSecondary = LightOnSecondary,
	tertiary = LightTertiary,
	background = LightBackgroundTop,
	onBackground = LightOnSurface,
	surface = LightSurface,
	onSurface = LightOnSurface,
	surfaceVariant = LightSurfaceVariant,
	onSurfaceVariant = LightOnSurfaceVariant,
	surfaceContainerLow = LightCardSurface,
	secondaryContainer = Color(0xFFEEF2FF),
	onSecondaryContainer = Color(0xFF3730A3),
	error = LightError,
	errorContainer = LightErrorContainer,
	onErrorContainer = LightOnErrorContainer
)

private val DarkExtendedColors = AiExtendedColors(
	isDark = true,
	backgroundTop = DarkBackgroundTop,
	backgroundBottom = DarkBackgroundBottom,
	ambientGlow = DarkAmbientGlow,
	accent = DarkPrimary,
	cardSurface = DarkCardSurface,
	cardBorder = DarkCardBorder,
	userBubble = DarkUserBubble,
	userBubbleBorder = DarkUserBubbleBorder,
	userBubbleText = DarkUserBubbleText,
	errorBorder = DarkErrorBorder,
	statusOnline = DarkTertiary
)

private val LightExtendedColors = AiExtendedColors(
	isDark = false,
	backgroundTop = LightBackgroundTop,
	backgroundBottom = LightBackgroundBottom,
	ambientGlow = LightAmbientGlow,
	accent = LightPrimary,
	cardSurface = LightCardSurface,
	cardBorder = LightCardBorder,
	userBubble = LightUserBubble,
	userBubbleBorder = LightUserBubbleBorder,
	userBubbleText = LightUserBubbleText,
	errorBorder = LightErrorBorder,
	statusOnline = LightTertiary
)

@Composable
fun AITheme(
	darkTheme: Boolean = isSystemInDarkTheme(),
	dynamicColor: Boolean = false,
	content: @Composable () -> Unit
) {
	val colorScheme = when {
		dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
			val context = LocalContext.current
			if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
		}

		darkTheme -> DarkColorScheme
		else -> LightColorScheme
	}

	val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

	val view = LocalView.current
	if (!view.isInEditMode) {
		SideEffect {
			val window = (view.context as? Activity)?.window ?: return@SideEffect
			val controller = WindowCompat.getInsetsController(window, view)
			controller.isAppearanceLightStatusBars = !darkTheme
			controller.isAppearanceLightNavigationBars = !darkTheme
		}
	}

	CompositionLocalProvider(LocalAiColors provides extendedColors) {
		MaterialTheme(
			colorScheme = colorScheme,
			typography = Typography,
			content = content
		)
	}
}
