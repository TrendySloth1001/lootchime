package app.lootchime

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.lootchime.notifications.ReminderScheduler
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.lootchime.ui.LootChimeRoot
import app.lootchime.ui.components.defaultCovers
import app.lootchime.ui.intro.StackIntro
import app.lootchime.ui.theme.LootChimeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.ensureChannel(this)
        // On first launch, the welcome page asks first; the permission prompt follows it.
        if (viewModel.settings.acknowledged) askNotifications()
        // The card-stack intro plays on a fresh start, not after rotation or a theme change.
        val freshStart = savedInstanceState == null
        setContent {
            LootChimeTheme {
                var intro by rememberSaveable { mutableStateOf(freshStart) }
                Box {
                    LootChimeRoot(viewModel, onWelcomeDone = ::askNotifications)
                    if (intro) StackIntro(defaultCovers, onDone = { intro = false })
                }
            }
        }
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResumed()
    }
}
