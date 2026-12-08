package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.security.configureAppCheck
import com.example.win10.manager.CorexHardwareKeyBus
import com.example.win10.ui.shell.Win10SimulatorRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Preserve existing Firebase App Check initialization for compatibility
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        configureImmersiveDesktopMode()

        setContent {
            Win10SimulatorRoot()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (CorexHardwareKeyBus.emit(event)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureImmersiveDesktopMode()
        }
    }

    private fun configureImmersiveDesktopMode() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
    }
}
