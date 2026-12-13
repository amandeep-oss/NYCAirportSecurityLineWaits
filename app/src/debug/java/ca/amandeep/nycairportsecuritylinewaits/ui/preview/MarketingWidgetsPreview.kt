package ca.amandeep.nycairportsecuritylinewaits.ui.preview

import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ca.amandeep.nycairportsecuritylinewaits.R
import ca.amandeep.nycairportsecuritylinewaits.data.AirportCode
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.NYCAirportSecurityLineWaitsTheme
import ca.amandeep.nycairportsecuritylinewaits.widget.WidgetState
import ca.amandeep.nycairportsecuritylinewaits.widget.widgetContent

// A staged launcher for the store listing. The widgets use the production RemoteViews.
@Composable
fun MarketingWidgetsPreview(modifier: Modifier = Modifier) {
    val checked = 1710162360000L // 9:06 AM in New York, matching the status bar.
    NYCAirportSecurityLineWaitsTheme(darkTheme = false) {
        Surface(modifier.fillMaxSize()) {
            Wallpaper()
            Column(
                Modifier.fillMaxSize().padding(top = 5.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SyntheticStatusBar()
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.width(372.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("9:06", style = MaterialTheme.typography.displayLarge)
                        Text("Mon, Mar 11", style = MaterialTheme.typography.titleMedium)
                    }
                    WidgetSample(178, WidgetState(AirportCode.EWR, "A", "All gates", true, checked, 2), width = 178)
                }
                Spacer(Modifier.size(16.dp))
                WidgetSample(200, WidgetState(AirportCode.JFK, "4", "All gates", true, checked, 5))
                Spacer(Modifier.size(16.dp))
                WidgetSample(94, WidgetState(AirportCode.LGA, "C", "All gates", true, checked, 3))
                Spacer(Modifier.weight(1f))
                Row(Modifier.width(372.dp), horizontalArrangement = Arrangement.SpaceAround) {
                    DockIcon(R.mipmap.ic_launcher)
                    DockIcon(R.drawable.marketing_maps)
                    DockIcon(R.drawable.marketing_gmail)
                    DockIcon(R.drawable.marketing_chrome)
                }
                Spacer(Modifier.weight(0.8f))
                SearchBar()
                Spacer(Modifier.size(28.dp))
                Spacer(Modifier.size(120.dp, 4.dp).background(MaterialTheme.colorScheme.onSurface, CircleShape))
            }
        }
    }
}

@Composable
private fun Wallpaper() {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.verticalGradient(
                0f to colors.surface,
                0.25f to colors.tertiaryContainer,
                0.32f to colors.surface,
                0.44f to colors.tertiaryContainer,
                1f to colors.surface,
            ),
        )
        val hills = Path().apply {
            moveTo(0f, h * 0.26f)
            cubicTo(w * 0.3f, h * 0.27f, w * 0.6f, h * 0.45f, w, h * 0.31f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(hills, Brush.verticalGradient(listOf(colors.inversePrimary, colors.secondary, colors.inversePrimary), h * 0.24f, h))
    }
}

@Composable
private fun DockIcon(icon: Int) {
    AndroidView(
        modifier = Modifier.size(58.dp).clip(CircleShape),
        factory = { context -> ImageView(context).apply { setImageResource(icon) } },
    )
}

@Composable
private fun SearchBar() {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier.size(360.dp, 56.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Icon(Icons.Rounded.Search, null)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.Mic, null)
            Icon(Icons.Rounded.CenterFocusStrong, null)
        }
    }
}

@Composable
private fun WidgetSample(height: Int, state: WidgetState, width: Int = 372) {
    AndroidView(
        modifier = Modifier.size(width.dp, height.dp),
        factory = { context ->
            context.widgetContent(state, width, height, now = state.checked).apply(context, FrameLayout(context))
        },
    )
}
