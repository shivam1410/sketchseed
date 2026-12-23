package com.shivam.sketchseed.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.ui.components.SectionHeader

/** Where the user's own OpenAI key goes. Sessions need one; random sketches do not. */
@Composable
fun AiSection(hasKey: Boolean, onSave: (String, (Boolean) -> Unit) -> Unit, onRemove: () -> Unit) {
    // Not saveable: saved state is written to disk in the clear.
    var key by remember { mutableStateOf("") }
    var refused by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.settings_ai_header))
        Text(
            text = stringResource(R.string.settings_ai_explainer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        if (hasKey) {
            Text(stringResource(R.string.settings_ai_saved), style = MaterialTheme.typography.bodyLarge)
            TextButton(onClick = onRemove) { Text(stringResource(R.string.settings_ai_remove)) }
            return@Column
        }

        OutlinedTextField(
            value = key,
            onValueChange = {
                key = it
                refused = false
            },
            label = { Text(stringResource(R.string.settings_ai_key)) },
            singleLine = true,
            isError = refused,
            supportingText = if (refused) {
                { Text(stringResource(R.string.settings_ai_refused)) }
            } else {
                null
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                onSave(key) { saved ->
                    refused = !saved
                    if (saved) key = ""
                }
            },
            enabled = key.isNotBlank(),
        ) { Text(stringResource(R.string.settings_ai_save)) }
    }
}
