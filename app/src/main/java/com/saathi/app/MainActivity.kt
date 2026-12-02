package com.saathi.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.saathi.app.launcher.LauncherHelper
import com.saathi.app.model.UserRole
import com.saathi.app.navigation.SaathiNavGraph
import com.saathi.app.navigation.SaathiRoutes
import com.saathi.app.notifications.SaathiNotificationManager
import com.saathi.app.ui.theme.SaathiTheme

class MainActivity : ComponentActivity() {

    private var homePressTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SaathiNotificationManager.ensureChannels(this)

        val savedRole = LauncherHelper.getSavedRole(this)
        val launchedAsHome = LauncherHelper.isHomeLaunchIntent(intent)
        val startDestination = when {
            launchedAsHome -> SaathiRoutes.ELDERLY_HOME
            savedRole == UserRole.SENIOR -> SaathiRoutes.ELDERLY_HOME
            savedRole == UserRole.FAMILY -> SaathiRoutes.FAMILY_DASHBOARD
            else -> SaathiRoutes.WELCOME
        }

        setContent {
            SaathiTheme {
                SaathiNavGraph(
                    startDestination = startDestination,
                    homePressTrigger = homePressTrigger
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (LauncherHelper.isHomeLaunchIntent(intent)) {
            homePressTrigger += 1
        }
    }
}
