package com.imagevault.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.imagevault.app.data.ImageEntity
import com.imagevault.app.data.ImageRepository
import com.imagevault.app.data.VaultDatabase
import com.imagevault.app.data.VaultFileStorage
import com.imagevault.app.security.AutoLockPolicy
import com.imagevault.app.security.PinHasher
import com.imagevault.app.security.PinStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface AuthState {
    data object NeedsSetup : AuthState
    data object Locked : AuthState
    data object Unlocked : AuthState
}

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val pinStore = PinStore(
        application.getSharedPreferences("vault_credentials", Context.MODE_PRIVATE)
    )
    private val repository = ImageRepository(
        resolver = application.contentResolver,
        dao = VaultDatabase.get(application).imageDao(),
        storage = VaultFileStorage(application)
    )

    // After process death the in-memory state is gone, so the app always restarts locked.
    private val _auth = MutableStateFlow<AuthState>(
        if (pinStore.hasPin()) AuthState.Locked else AuthState.NeedsSetup
    )
    val auth: StateFlow<AuthState> = _auth.asStateFlow()

    private val _pinBusy = MutableStateFlow(false)
    val pinBusy: StateFlow<Boolean> = _pinBusy.asStateFlow()

    private val _pinError = MutableStateFlow<String?>(null)
    val pinError: StateFlow<String?> = _pinError.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _viewerId = MutableStateFlow<Long?>(null)
    val viewerId: StateFlow<Long?> = _viewerId.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** null = still loading, empty = no images. Only collected while the vault is unlocked. */
    val images: StateFlow<List<ImageEntity>?> = repository.images
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var backgroundedAt: Long? = null

    // region PIN

    fun createPin(pin: String, confirmation: String) {
        if (_pinBusy.value) return
        if (!PinHasher.isValidPin(pin)) {
            _pinError.value = "PIN must be 4 to 8 digits (numbers only)."
            return
        }
        if (pin != confirmation) {
            _pinError.value = "The two PINs do not match."
            return
        }
        viewModelScope.launch {
            _pinBusy.value = true
            val saved = withContext(Dispatchers.Default) { pinStore.savePin(pin) }
            _pinBusy.value = false
            if (saved) {
                _pinError.value = null
                unlocked()
            } else {
                _pinError.value = "Could not save the PIN. Please try again."
            }
        }
    }

    fun unlock(pin: String) {
        if (_pinBusy.value) return
        viewModelScope.launch {
            _pinBusy.value = true
            val ok = withContext(Dispatchers.Default) { pinStore.verifyPin(pin) }
            _pinBusy.value = false
            if (ok) {
                _pinError.value = null
                unlocked()
            } else {
                // Deliberately generic: never reveals which digit was wrong.
                _pinError.value = "Incorrect PIN. Please try again."
            }
        }
    }

    fun clearPinError() {
        _pinError.value = null
    }

    private fun unlocked() {
        backgroundedAt = null
        _auth.value = AuthState.Unlocked
        viewModelScope.launch { repository.reconcile() }
    }

    // endregion

    // region Locking

    fun lock() {
        if (_auth.value == AuthState.Unlocked) {
            _viewerId.value = null
            _pinError.value = null
            backgroundedAt = null
            _auth.value = AuthState.Locked
        }
    }

    fun onAppBackgrounded() {
        if (_auth.value == AuthState.Unlocked) {
            backgroundedAt = SystemClock.elapsedRealtime()
        }
    }

    fun onAppForegrounded() {
        if (AutoLockPolicy.shouldLock(backgroundedAt, SystemClock.elapsedRealtime())) {
            lock()
        }
        backgroundedAt = null
    }

    // endregion

    // region Gallery actions

    fun importImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importing.value = true
            val result = repository.importImages(uris)
            _importing.value = false
            _messages.trySend(importMessage(result.imported, result.failed))
        }
    }

    fun openViewer(image: ImageEntity) {
        _viewerId.value = image.id
    }

    fun closeViewer() {
        _viewerId.value = null
    }

    fun deleteImage(image: ImageEntity) {
        viewModelScope.launch {
            if (repository.delete(image)) {
                _viewerId.value = null
                _messages.trySend("Image deleted from the vault.")
            } else {
                _messages.trySend("Could not delete the image. Please try again.")
            }
        }
    }

    fun fileFor(image: ImageEntity): File = repository.fileFor(image)

    // endregion

    private fun importMessage(imported: Int, failed: Int): String = when {
        failed == 0 -> if (imported == 1) "1 image added to the vault." else "$imported images added to the vault."
        imported == 0 -> if (failed == 1) "Could not import the image." else "Could not import $failed images."
        else -> "$imported added, $failed could not be imported."
    }
}
