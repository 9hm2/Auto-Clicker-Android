package hu.horvath.autoclicker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class PermissionState(
    val overlayGranted: Boolean,
    val accessibilityEnabled: Boolean,
) {
    val allGranted: Boolean get() = overlayGranted && accessibilityEnabled
}

/** Engedély-állapotgép UI: két kártya, mindkettő Engedélyezés gombbal. */
@Composable
fun PermissionCards(
    state: PermissionState,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PermissionCard(
            title = "Megjelenítés más appok fölött",
            description = "A lebegő vezérlőpanelhez és a pontmarkerekhez kell.",
            granted = state.overlayGranted,
            onRequest = onRequestOverlay,
        )
        PermissionCard(
            title = "Kisegítő lehetőségek szolgáltatás",
            description = "Ezen keresztül hajtja végre az app a kattintásokat. " +
                "Az app nem olvas képernyőtartalmat.",
            granted = state.accessibilityEnabled,
            onRequest = onRequestAccessibility,
        )
    }
}

@Composable
private fun PermissionCard(title: String, description: String, granted: Boolean, onRequest: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = description, style = MaterialTheme.typography.bodyMedium)
            if (granted) {
                Text(
                    text = "✓ Engedélyezve",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            } else {
                Button(onClick = onRequest) {
                    Text("Engedélyezés")
                }
            }
        }
    }
}
