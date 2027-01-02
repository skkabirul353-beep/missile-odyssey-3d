package com.pdfmaster.docs

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pdfmaster.docs.ui.shell.Shell
import com.pdfmaster.docs.ui.shell.ShellViewModel
import com.pdfmaster.docs.ui.theme.Fade
import com.pdfmaster.docs.ui.theme.PdfMasterTheme
import com.pdfmaster.docs.ui.theme.isDark
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val shell: ShellViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash stays until the saved look is known, so the app never starts in a wrong one.
        installSplashScreen().setKeepOnScreenCondition { shell.look.value == null }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val look = shell.look.collectAsStateWithLifecycle().value ?: return@setContent
            Fade(look to look.isDark()) { (shown, dark) ->
                LaunchedEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, 0x66000000)
                    enableEdgeToEdge(style, style)
                }
                PdfMasterTheme(shown, dark) { Shell(shell) }
            }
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
