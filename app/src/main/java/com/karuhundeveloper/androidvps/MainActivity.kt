package com.karuhundeveloper.androidvps

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import com.karuhundeveloper.androidvps.core.ServerController
import com.karuhundeveloper.androidvps.ui.AppLanguage
import com.karuhundeveloper.androidvps.ui.AppRoot
import com.karuhundeveloper.androidvps.ui.theme.AndroidVpsTheme
import com.karuhundeveloper.androidvps.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        val controller = (application as AndroidVpsApp).controller
        val language = AppLanguage.current(this)
        setContent {
            var appTheme by remember { mutableStateOf(AppTheme.current(this)) }
            val dark = appTheme.isDark(isSystemInDarkTheme())
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            AndroidVpsTheme(appTheme, dark) {
                AppRoot(
                    controller = controller,
                    language = language,
                    onLanguageChange = { next -> if (next != language && next.save(this)) recreate() },
                    appTheme = appTheme,
                    onThemeChange = { next -> next.save(this); appTheme = next },
                )
            }
        }
        if (savedInstanceState == null) handleIntent(intent, controller)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent, (application as AndroidVpsApp).controller)
    }

    /** Test hooks used from adb; a normal launch carries no extras. */
    private fun handleIntent(intent: Intent?, controller: ServerController) {
        if (intent == null) return
        if (intent.getBooleanExtra("autoInstall", false)) controller.installRootfs()
        if (intent.getBooleanExtra("autoStack", false)) {
            controller.installStack(intent.getBooleanExtra("maria", false))
        }
        if (intent.getBooleanExtra("autoStart", false)) controller.startAll()
    }
}
