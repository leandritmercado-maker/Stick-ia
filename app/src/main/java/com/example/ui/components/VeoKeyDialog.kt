package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Rose400
import com.example.ui.theme.Sky400
import com.example.ui.theme.Sky500
import com.example.ui.theme.Sky500Border
import com.example.ui.theme.Sky500Tint
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate800
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950

@Composable
fun VeoKeyDialog(
    hasSavedKey: Boolean,
    maskedKey: String,
    aspectRatio: String,
    useFastModel: Boolean,
    onSelectAspectRatio: (String) -> Unit,
    onSelectFastModel: (Boolean) -> Unit,
    onSaveKey: (String) -> Unit,
    onClearKey: () -> Unit,
    onDismiss: () -> Unit
) {
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Slate900,
        titleContentColor = Color.White,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = Sky400,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.veo_dialog_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.veo_dialog_description),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasSavedKey) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Slate950,
                        border = BorderStroke(1.dp, Emerald400.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.veo_key_saved_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald400
                                )
                                Text(
                                    text = maskedKey,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                            }
                            TextButton(
                                onClick = onClearKey,
                                colors = ButtonDefaults.textButtonColors(contentColor = Rose400),
                                modifier = Modifier.testTag("clear_veo_key_button")
                            ) {
                                Text(stringResource(R.string.action_delete))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(stringResource(R.string.veo_key_input_label)) },
                    placeholder = { Text("AIza…") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = stringResource(R.string.cd_toggle_key_visibility),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Sky500,
                        unfocusedBorderColor = Slate700,
                        focusedContainerColor = Slate950,
                        unfocusedContainerColor = Slate950,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = Sky400
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("veo_api_key_input")
                )

                Text(
                    text = stringResource(R.string.veo_aspect_label),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = aspectRatio == "9:16",
                        onClick = { onSelectAspectRatio("9:16") },
                        label = { Text(stringResource(R.string.veo_aspect_vertical)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Sky500Tint,
                            selectedLabelColor = Sky400
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = aspectRatio == "9:16",
                            selectedBorderColor = Sky500Border,
                            borderColor = Slate800
                        )
                    )
                    FilterChip(
                        selected = aspectRatio == "16:9",
                        onClick = { onSelectAspectRatio("16:9") },
                        label = { Text(stringResource(R.string.veo_aspect_horizontal)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Sky500Tint,
                            selectedLabelColor = Sky400
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = aspectRatio == "16:9",
                            selectedBorderColor = Sky500Border,
                            borderColor = Slate800
                        )
                    )
                }

                Text(
                    text = stringResource(R.string.veo_model_label),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = useFastModel,
                        onClick = { onSelectFastModel(true) },
                        label = { Text(stringResource(R.string.veo_model_fast)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Sky500Tint,
                            selectedLabelColor = Sky400
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = useFastModel,
                            selectedBorderColor = Sky500Border,
                            borderColor = Slate800
                        )
                    )
                    FilterChip(
                        selected = !useFastModel,
                        onClick = { onSelectFastModel(false) },
                        label = { Text(stringResource(R.string.veo_model_quality)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Sky500Tint,
                            selectedLabelColor = Sky400
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !useFastModel,
                            selectedBorderColor = Sky500Border,
                            borderColor = Slate800
                        )
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.veo_key_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = keyInput.trim()
                    if (trimmed.isNotEmpty()) {
                        onSaveKey(trimmed)
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Sky500,
                    contentColor = Slate950
                ),
                modifier = Modifier.testTag("save_veo_key_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
