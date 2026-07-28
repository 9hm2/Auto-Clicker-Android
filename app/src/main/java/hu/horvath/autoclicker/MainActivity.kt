package hu.horvath.autoclicker

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import hu.horvath.autoclicker.data.Profile
import hu.horvath.autoclicker.data.ProfileStore
import hu.horvath.autoclicker.service.AccessibilityUtils
import hu.horvath.autoclicker.service.ClickAccessibilityService
import hu.horvath.autoclicker.service.OverlayService
import hu.horvath.autoclicker.ui.PermissionCards
import hu.horvath.autoclicker.ui.PermissionState
import hu.horvath.autoclicker.ui.ProfileList
import hu.horvath.autoclicker.ui.theme.AutoClickerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var profileStore: ProfileStore

    private var permissionState by mutableStateOf(PermissionState(false, false))

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { startOverlay() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profileStore = ProfileStore(applicationContext)
        setContent {
            AutoClickerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainScreen()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        permissionState = PermissionState(
            overlayGranted = Settings.canDrawOverlays(this),
            accessibilityEnabled = AccessibilityUtils.isServiceEnabled(this),
        )
    }

    @Composable
    private fun MainScreen() {
        val profiles by profileStore.profiles.collectAsState(initial = emptyList())
        val activeName by profileStore.activeProfileName.collectAsState(initial = Profile.DEFAULT_NAME)
        val overlayShowing by OverlayService.isShowing.collectAsState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(text = "Auto Clicker", style = MaterialTheme.typography.headlineMedium)

            PermissionCards(
                state = permissionState,
                onRequestOverlay = ::requestOverlayPermission,
                onRequestAccessibility = ::openAccessibilitySettings,
            )

            if (permissionState.allGranted) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = ::startOverlayWithPermissionCheck) {
                        Text(if (overlayShowing) "Overlay fut" else "Start")
                    }
                    OutlinedButton(onClick = ::testClick) {
                        Text("Teszt kattintás")
                    }
                }

                ProfileList(
                    profiles = profiles,
                    activeName = activeName,
                    onSelect = { name ->
                        lifecycleScope.launch { profileStore.setActiveProfile(name) }
                    },
                    onRename = { old, new ->
                        lifecycleScope.launch { profileStore.renameProfile(old, new) }
                    },
                    onDelete = { name ->
                        lifecycleScope.launch { profileStore.deleteProfile(name) }
                    },
                    onCreate = { name ->
                        lifecycleScope.launch {
                            profileStore.saveProfile(Profile(name))
                            profileStore.setActiveProfile(name)
                        }
                    },
                )
            }
        }
    }

    private fun requestOverlayPermission() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName"),
            ),
        )
    }

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun startOverlayWithPermissionCheck() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startOverlay()
        }
    }

    private fun startOverlay() {
        OverlayService.start(this)
    }

    /** 2. fázis ellenőrzés: kattintás a képernyő közepére. */
    private fun testClick() {
        val metrics = resources.displayMetrics
        ClickAccessibilityService.instance?.click(
            metrics.widthPixels / 2f,
            metrics.heightPixels / 2f,
            50L,
        )
    }
}
