package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** What you can do with one message in a private chat. */
@Composable
internal fun MessageOptionsSheet(
    mine: Boolean,
    canEdit: Boolean,
    canDelete: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReport: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reporting by rememberSaveable { mutableStateOf(false) }
    VdaaBottomSheet(onDismiss = onDismiss, testTag = "message_options_sheet") {
        when {
            reporting -> VdaaReportForm(
                reasons = PersonReportReasons,
                onSubmit = onReport,
                detailsTestTag = "report_message_details_input",
                submitTestTag = "report_message_submit_btn"
            )

            !mine -> SettingsRow(
                icon = Icons.Rounded.Flag,
                title = "Report this message",
                iconTint = VdaaError,
                titleColor = VdaaError,
                testTag = "msg_option_report_btn",
                onClick = { reporting = true }
            )

            canEdit || canDelete -> {
                if (canEdit) {
                    SettingsRow(
                        icon = Icons.Rounded.Edit,
                        title = "Edit",
                        testTag = "msg_option_edit_btn",
                        onClick = onEdit
                    )
                }
                if (canDelete) {
                    SettingsRow(
                        icon = Icons.Rounded.Delete,
                        title = "Delete for everyone",
                        iconTint = VdaaError,
                        titleColor = VdaaError,
                        testTag = "msg_option_delete_everyone_btn",
                        onClick = onDelete
                    )
                }
            }

            else -> SheetText("You can edit or delete a message for 5 minutes after you send it.")
        }
    }
}

@Composable
internal fun EditMessageSheet(
    text: String,
    onTextChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    VdaaBottomSheet(onDismiss = onDismiss, testTag = "edit_message_sheet") {
        SheetTitle("Edit message")
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text("Message") },
            maxLines = 4,
            shape = VdaaCorners.medium,
            colors = vdaaFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("edit_private_message_input")
        )
        VdaaPrimaryButton(
            text = "Save",
            onClick = onSave,
            enabled = text.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            testTag = "edit_private_message_save_btn"
        )
    }
}

/** GIFs work in a chat only after both people say yes. */
@Composable
internal fun GifPermissionSheet(
    otherName: String,
    incoming: Boolean,
    waiting: Boolean,
    onAsk: () -> Unit,
    onRespond: (accept: Boolean) -> Unit,
    onCancelRequest: () -> Unit,
    onDismiss: () -> Unit
) {
    fun then(action: () -> Unit): () -> Unit = {
        onDismiss()
        action()
    }
    VdaaBottomSheet(onDismiss = onDismiss, testTag = "gif_permission_sheet") {
        SheetTitle(
            when {
                incoming -> "$otherName wants to send GIFs"
                waiting -> "Waiting for $otherName"
                else -> "Turn on GIFs with $otherName?"
            }
        )
        SheetText(
            when {
                incoming -> "If you allow it, you can both send GIFs in this chat."
                waiting -> "You can both send GIFs once $otherName allows it."
                else -> "$otherName has to allow it too. Then you can both send GIFs."
            }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            when {
                incoming -> {
                    VdaaTonalButton(text = "Not now", onClick = then { onRespond(false) }, modifier = Modifier.weight(1f))
                    VdaaPrimaryButton(
                        text = "Allow",
                        onClick = then { onRespond(true) },
                        modifier = Modifier.weight(1f),
                        testTag = "dialog_gif_approve_btn"
                    )
                }

                waiting -> VdaaTonalButton(
                    text = "Cancel request",
                    onClick = then(onCancelRequest),
                    modifier = Modifier.weight(1f)
                )

                else -> VdaaPrimaryButton(
                    text = "Ask $otherName",
                    onClick = then(onAsk),
                    modifier = Modifier.weight(1f),
                    testTag = "dialog_gif_request_btn"
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary)
}

@Composable
private fun SheetText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = VdaaTextSecondary)
}
