package com.imagevault.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.imagevault.app.ui.VaultApp
import com.imagevault.app.ui.VaultViewModel
import com.imagevault.app.ui.theme.ImageVaultTheme

class MainActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hides vault content from the recent-apps snapshot (and blocks screenshots while the app is open).
        if (SECURE_WINDOW) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }

        enableEdgeToEdge()

        // Auto-lock: record when the app leaves the foreground and check the elapsed time on return.
        // Configuration changes (rotation) also stop/start the activity, so they are ignored.
        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_STOP ->
                        if (!isChangingConfigurations) viewModel.onAppBackgrounded() else Unit
                    Lifecycle.Event.ON_START -> viewModel.onAppForegrounded()
                    else -> Unit
                }
            }
        )

        setContent {
            ImageVaultTheme {
                VaultApp(viewModel)
            }
        }
    }

    private companion object {
        const val SECURE_WINDOW = true
    }
}
