package com.imagevault.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.imagevault.app.ui.gallery.GalleryScreen
import com.imagevault.app.ui.pin.CreatePinScreen
import com.imagevault.app.ui.pin.UnlockScreen
import com.imagevault.app.ui.viewer.ViewerScreen

@Composable
fun VaultApp(viewModel: VaultViewModel) {
    val auth by viewModel.auth.collectAsStateWithLifecycle()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (auth) {
            AuthState.NeedsSetup -> {
                val error by viewModel.pinError.collectAsStateWithLifecycle()
                val busy by viewModel.pinBusy.collectAsStateWithLifecycle()
                CreatePinScreen(
                    error = error,
                    busy = busy,
                    onSubmit = viewModel::createPin,
                    onInputChanged = viewModel::clearPinError
                )
            }

            AuthState.Locked -> {
                val error by viewModel.pinError.collectAsStateWithLifecycle()
                val busy by viewModel.pinBusy.collectAsStateWithLifecycle()
                UnlockScreen(
                    error = error,
                    busy = busy,
                    onUnlock = viewModel::unlock,
                    onInputChanged = viewModel::clearPinError
                )
            }

            AuthState.Unlocked -> VaultContent(viewModel)
        }
    }
}

/** Only composed while unlocked, so no image state is collected or rendered while the vault is locked. */
@Composable
private fun VaultContent(viewModel: VaultViewModel) {
    val images by viewModel.images.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val viewerId by viewModel.viewerId.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val selected = images?.firstOrNull { it.id == viewerId }
    if (selected != null) {
        ViewerScreen(
            image = selected,
            file = viewModel.fileFor(selected),
            onBack = viewModel::closeViewer,
            onDelete = { viewModel.deleteImage(selected) }
        )
    } else {
        GalleryScreen(
            images = images,
            importing = importing,
            fileFor = viewModel::fileFor,
            snackbarHostState = snackbarHostState,
            onAddImages = viewModel::importImages,
            onOpenImage = viewModel::openViewer,
            onLock = viewModel::lock
        )
    }
}
