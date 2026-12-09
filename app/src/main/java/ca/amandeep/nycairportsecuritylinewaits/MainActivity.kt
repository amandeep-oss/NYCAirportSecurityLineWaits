package ca.amandeep.nycairportsecuritylinewaits

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import ca.amandeep.nycairportsecuritylinewaits.ui.main.MainScreen
import ca.amandeep.nycairportsecuritylinewaits.ui.main.selectableAirports
import ca.amandeep.nycairportsecuritylinewaits.ui.theme.NYCAirportSecurityLineWaitsTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Static launcher shortcuts start a fresh task. Let Navigation restore its own stack.
        val shortcutAirport = if (savedInstanceState == null && intent.action == Intent.ACTION_VIEW) {
            val code = intent.getStringExtra("airport")
            selectableAirports.firstOrNull { it.shortCode == code }
        } else {
            null
        }

        setContent {
            NYCAirportSecurityLineWaitsTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MainScreen(
                        shortcutAirport = shortcutAirport,
                        shortcutTerminal = shortcutAirport?.let { intent.getStringExtra("terminal") },
                    )
                }
            }
        }
    }
}
