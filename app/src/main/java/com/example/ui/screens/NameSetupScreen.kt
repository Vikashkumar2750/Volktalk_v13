package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.components.AvatarBubble
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NameSetupScreen(
    profile: UserProfile,
    isSaving: Boolean,
    errorMessage: String?,
    onCompleteSetup: (displayName: String, username: String, anonymousMode: Boolean, avatarColorIndex: Long) -> Unit
) {
    val defaultName = remember(profile.userId) {
        if (profile.displayName.startsWith("Vdaa_") || profile.displayName.startsWith("Voktalk_")) "" else profile.displayName
    }
    var displayName by remember(profile.userId) { mutableStateOf(defaultName) }
    var username by remember(profile.userId) { mutableStateOf(profile.username) }
    var anonymousMode by remember(profile.userId) { mutableStateOf(false) }
    var selectedColor by remember(profile.userId) { mutableLongStateOf(profile.avatarColorIndex.coerceIn(0L, 10L)) }
    var localError by remember { mutableStateOf<String?>(null) }

    val previewName = displayName.trim().ifBlank { username.trim().ifBlank { "Your Name" } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(VdaaMidnightDeep, VdaaMidnight, VdaaMidnightDeep)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                ThemeModeToggleButton()
            }
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                color = VdaaAccent.copy(alpha = 0.14f),
                shape = VdaaCorners.pill,
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = VdaaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "WELCOME TO VOKTALK",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Set Up Your Name",
                style = MaterialTheme.typography.headlineMedium,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose how others see you in rooms and calls.",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = VdaaCorners.extraLarge,
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Live Persona Preview
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = VdaaCorners.large,
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarBubble(
                                name = previewName,
                                colorSeed = selectedColor.toInt(),
                                size = 54.dp,
                                isSpeaking = true,
                                audioLevel = 0.55f
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (anonymousMode) username.ifBlank { "Voktalk_User" } else previewName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "@${username.trim().ifBlank { "voktalk_user" }} • Level ${profile.level}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTeal
                                )
                                Text(
                                    text = "Daily Login EXP unlocks Level 30 in 30 days",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaGold
                                )
                            }
                        }
                    }

                    // Required Display Name Field
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = {
                            displayName = it.take(50)
                            localError = null
                        },
                        label = { Text("Your Name (Required)") },
                        placeholder = { Text("e.g. Aarav, Priya, DJ Nova") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "Your name"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )

                    // Optional Handle Field
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it.replace(" ", "").take(30) },
                        label = { Text("Handle / Alias (Optional)") },
                        placeholder = { Text("e.g. Voktalk_12345") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Badge,
                                contentDescription = "Handle"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_username_input")
                    )

                    // Avatar Color Swatches
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Choose Avatar Glow Color",
                            style = MaterialTheme.typography.labelLarge,
                            color = VdaaTextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AvatarPalette.forEachIndexed { idx, color ->
                                val isSelected = selectedColor == idx.toLong()
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) VdaaTextPrimary else VdaaOutline,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColor = idx.toLong() }
                                        .testTag("onboarding_color_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected color",
                                            tint = VdaaInk,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Anonymous Mode Toggle
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = VdaaCorners.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Show Anonymous Handle Instead",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Keep OFF to show your entered name in rooms & chats.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted
                                )
                            }
                            Switch(
                                checked = anonymousMode,
                                onCheckedChange = { anonymousMode = it },
                                modifier = Modifier.testTag("onboarding_anonymous_switch")
                            )
                        }
                    }

                    val shownError = localError ?: errorMessage
                    if (!shownError.isNullOrBlank()) {
                        Surface(
                            color = VdaaErrorContainer,
                            shape = VdaaCorners.medium,
                            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = shownError,
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val trimmed = displayName.trim()
                            if (trimmed.length < 2) {
                                localError = "Please enter your name (at least 2 characters) to continue."
                                return@Button
                            }
                            onCompleteSetup(trimmed, username.trim(), anonymousMode, selectedColor)
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_continue_btn"),
                        shape = VdaaCorners.large,
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = VdaaOnAccent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Saving Profile...", fontWeight = FontWeight.Bold)
                        } else {
                            Text(
                                text = "Continue to Voktalk",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
