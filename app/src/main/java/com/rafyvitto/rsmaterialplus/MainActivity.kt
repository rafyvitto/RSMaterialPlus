package com.rafyvitto.rsmaterialplus

import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.rsmaterialplus.ui.RSApp
import com.rafyvitto.rsmaterialplus.ui.RSViewModel
import com.rafyvitto.rsmaterialplus.ui.theme.RSMaterialPlusTheme

class MainActivity : ComponentActivity() {

    private val vm: RSViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Hold the first draw until DataStore delivers persisted theme + welcomeCompleted
        // so neither the wrong theme nor the Welcome screen flashes on cold start.
        val content: View = findViewById(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    return if (vm.settingsLoaded.value) {
                        content.viewTreeObserver.removeOnPreDrawListener(this)
                        true
                    } else {
                        false
                    }
                }
            },
        )

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            RSMaterialPlusTheme(options = settings.theme) {
                RSApp(vm)
            }
        }
    }
}
