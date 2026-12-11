package com.imagevault.app.ui.pin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.imagevault.app.security.PinHasher

@Composable
fun CreatePinScreen(
    error: String?,
    busy: Boolean,
    onSubmit: (pin: String, confirmation: String) -> Unit,
    onInputChanged: () -> Unit
) {
    // Plain remember (not rememberSaveable) so the PIN is never written into saved instance state.
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    PinScaffold(
        title = "Create your PIN",
        subtitle = "Choose a ${PinHasher.MIN_PIN_LENGTH}–${PinHasher.MAX_PIN_LENGTH} digit PIN. " +
            "If you forget it, the only way back in is clearing the app's data, which deletes the vault."
    ) {
        PinField(
            value = pin,
            onValueChange = { pin = it; onInputChanged() },
            label = "PIN",
            enabled = !busy,
            imeAction = ImeAction.Next,
            onNext = { focusManager.moveFocus(FocusDirection.Down) },
            onDone = {}
        )
        Spacer(Modifier.height(12.dp))
        PinField(
            value = confirmation,
            onValueChange = { confirmation = it; onInputChanged() },
            label = "Confirm PIN",
            enabled = !busy,
            imeAction = ImeAction.Done,
            onNext = {},
            onDone = { onSubmit(pin, confirmation) }
        )
        ErrorText(error)
        Spacer(Modifier.height(16.dp))
        SubmitButton(text = "Create PIN", busy = busy, onClick = { onSubmit(pin, confirmation) })
    }
}

@Composable
fun UnlockScreen(
    error: String?,
    busy: Boolean,
    onUnlock: (pin: String) -> Unit,
    onInputChanged: () -> Unit
) {
    var pin by remember { mutableStateOf("") }

    PinScaffold(
        title = "Image Vault",
        subtitle = "Enter your PIN to unlock."
    ) {
        PinField(
            value = pin,
            onValueChange = { pin = it; onInputChanged() },
            label = "PIN",
            enabled = !busy,
            imeAction = ImeAction.Done,
            onNext = {},
            onDone = { if (pin.isNotEmpty()) onUnlock(pin) }
        )
        ErrorText(error)
        Spacer(Modifier.height(16.dp))
        SubmitButton(
            text = "Unlock",
            busy = busy,
            onClick = { if (pin.isNotEmpty()) onUnlock(pin) }
        )
    }
}

@Composable
private fun PinScaffold(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
private fun PinField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    imeAction: ImeAction,
    onNext: () -> Unit,
    onDone: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { new ->
            if (new.length <= PinHasher.MAX_PIN_LENGTH && new.all { it in '0'..'9' }) {
                onValueChange(new)
            }
        },
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onNext = { onNext() }, onDone = { onDone() }),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Error is conveyed by an icon and the word "Error", not by colour alone, and announced to screen readers. */
@Composable
private fun ErrorText(error: String?) {
    if (error == null) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Error: $error",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
private fun SubmitButton(text: String, busy: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
        } else {
            Text(text)
        }
    }
}
