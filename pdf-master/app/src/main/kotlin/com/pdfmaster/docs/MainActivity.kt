package com.pdfmaster.docs

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdfmaster.docs.data.ThemeMode
import com.pdfmaster.docs.ui.shell.Shell
import com.pdfmaster.docs.ui.shell.ShellViewModel
import com.pdfmaster.docs.ui.theme.PdfMasterTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val shell: ShellViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val mode by shell.theme.collectAsStateWithLifecycle(ThemeMode.SYSTEM)
            val solid by shell.solid.collectAsStateWithLifecycle(false)
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, 0x66000000)
                enableEdgeToEdge(style, style)
            }
            PdfMasterTheme(dark, solid) { Shell(shell) }
        }
        // A restored or relaunched activity still carries its old intent; handling it twice would import twice.
        val reopened = (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0
        if (savedInstanceState == null && !reopened) shell.receive(intent)
        shell.ads.start(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shell.receive(intent)
    }
}
