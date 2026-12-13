package ca.amandeep.nycairportsecuritylinewaits.ui.main

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import ca.amandeep.nycairportsecuritylinewaits.ui.preview.MarketingEwrPreview
import ca.amandeep.nycairportsecuritylinewaits.ui.preview.MarketingJfkPreview
import ca.amandeep.nycairportsecuritylinewaits.ui.preview.MarketingLgaPreview
import ca.amandeep.nycairportsecuritylinewaits.ui.preview.MarketingSelectionSingleThemePreview
import ca.amandeep.nycairportsecuritylinewaits.ui.preview.MarketingWidgetsPreview
import ca.amandeep.nycairportsecuritylinewaits.ui.preview.PreviewPixel9DayNight
import com.android.tools.screenshot.PreviewTest

@PreviewTest
@PreviewPixel9DayNight
@Composable
private fun AirportSelectionSingleThemeScreenshot() = MarketingSelectionSingleThemePreview(darkTheme = isSystemInDarkTheme())

@PreviewTest
@PreviewPixel9DayNight
@Composable
private fun AirportOverlappingThemeScreenshot() = MarketingSelectionSingleThemePreview(
    darkTheme = isSystemInDarkTheme(),
    // Align the glyphs with the camera in the top-aligned frame without moving the toolbar.
    statusBarOffset = (-6.5).dp,
)

@PreviewTest
@PreviewPixel9DayNight
@Composable
private fun AirportEwrScreenshot() = MarketingEwrPreview()

@PreviewTest
@PreviewPixel9DayNight
@Composable
private fun AirportJfkScreenshot() = MarketingJfkPreview()

@PreviewTest
@PreviewPixel9DayNight
@Composable
private fun AirportLgaScreenshot() = MarketingLgaPreview()

@PreviewTest
@PreviewPixel9DayNight
@Composable
private fun AirportWidgetsScreenshot() = MarketingWidgetsPreview()
