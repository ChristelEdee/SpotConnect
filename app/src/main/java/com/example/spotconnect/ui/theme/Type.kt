package com.example.spotconnect.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.example.spotconnect.R

/*
 * The app's three Jersey pixel fonts.
 *
 * Jersey 20 is the most legible of the three, so it carries the supporting text: body copy, labels,
 * subtitles and anything else that is small or not the focus of the page.
 *
 * Jersey 15 is for large, central page text — the screen titles and the greeting.
 *
 * Jersey 10 is the blockiest, so it is kept for big display text where the shape matters more than
 * reading at speed, such as the step count and the "You've crossed..." callout.
 *
 * Each family only ships Regular 400, so nothing should rely on a real bold weight.
 */
val Jersey10 = FontFamily(Font(R.font.jersey10_regular))
val Jersey15 = FontFamily(Font(R.font.jersey15_regular))
val Jersey20 = FontFamily(Font(R.font.jersey20_regular))

// Default Material 3 typography values; only the family is replaced below.
private val baseline = Typography()

val AppTypography =
    Typography(
        displayLarge = baseline.displayLarge.copy(fontFamily = Jersey15),
        displayMedium = baseline.displayMedium.copy(fontFamily = Jersey10),
        displaySmall = baseline.displaySmall.copy(fontFamily = Jersey15),
        headlineLarge = baseline.headlineLarge.copy(fontFamily = Jersey15),
        headlineMedium = baseline.headlineMedium.copy(fontFamily = Jersey10),
        headlineSmall = baseline.headlineSmall.copy(fontFamily = Jersey10),
        titleLarge = baseline.titleLarge.copy(fontFamily = Jersey20),
        titleMedium = baseline.titleMedium.copy(fontFamily = Jersey20),
        titleSmall = baseline.titleSmall.copy(fontFamily = Jersey20),
        bodyLarge = baseline.bodyLarge.copy(fontFamily = Jersey20),
        bodyMedium = baseline.bodyMedium.copy(fontFamily = Jersey20),
        bodySmall = baseline.bodySmall.copy(fontFamily = Jersey20),
        labelLarge = baseline.labelLarge.copy(fontFamily = Jersey20),
        labelMedium = baseline.labelMedium.copy(fontFamily = Jersey20),
        labelSmall = baseline.labelSmall.copy(fontFamily = Jersey20),
    )
