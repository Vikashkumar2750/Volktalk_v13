package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PlatformAd
import com.example.data.model.PlatformSettings
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTealContainer
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/**
 * BIG BOSS Super Admin Panel: Configure "Big Boss is coming!" entry voice,
 * upload custom audio clip via zero-permission SAF picker or public audio URL,
 * test live sound, and toggle default Ghost/Stealth room entry.
 */
@Composable
fun BigBossEntryVoicePanel(
    settings: PlatformSettings,
    localCustomAudioName: String?,
    onUploadLocalAudio: (Uri) -> Unit,
    onClearLocalAudio: () -> Unit,
    onTestSound: (phrase: String, audioUrl: String) -> Unit,
    onSaveSettings: (
        entryVoiceEnabled: Boolean,
        entryPhrase: String,
        entryAudioUrl: String,
        entryAudioName: String,
        stealthDefault: Boolean
    ) -> Unit
) {
    var voiceEnabled by remember { mutableStateOf(settings.bigBossEntryVoiceEnabled) }
    var stealthDefault by remember { mutableStateOf(settings.bigBossStealthDefault) }
    var phrase by remember { mutableStateOf(settings.bigBossEntryPhrase) }
    var audioUrl by remember { mutableStateOf(settings.bigBossEntryAudioUrl) }

    LaunchedEffect(
        settings.bigBossEntryVoiceEnabled,
        settings.bigBossStealthDefault,
        settings.bigBossEntryPhrase,
        settings.bigBossEntryAudioUrl
    ) {
        voiceEnabled = settings.bigBossEntryVoiceEnabled
        stealthDefault = settings.bigBossStealthDefault
        phrase = settings.bigBossEntryPhrase
        audioUrl = settings.bigBossEntryAudioUrl
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onUploadLocalAudio(uri)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("big_boss_voice_panel"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = "Big Boss Entry Voice",
                    tint = VdaaGold
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "\"Big Boss Coming\" Voice & Stealth",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VdaaGold
                    )
                    Text(
                        text = "Built-in authoritative voice + custom uploaded audio clip before entering any room.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Play Entry Voice on Grand Entry",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextPrimary
                )
                Switch(
                    checked = voiceEnabled,
                    onCheckedChange = { voiceEnabled = it },
                    modifier = Modifier.testTag("big_boss_voice_enabled_switch"),
                    colors = SwitchDefaults.colors(checkedThumbColor = VdaaMidnightDeep, checkedTrackColor = VdaaGold)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = VdaaTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Stealth / Ghost Mode Default",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextPrimary
                    )
                }
                Switch(
                    checked = stealthDefault,
                    onCheckedChange = { stealthDefault = it },
                    modifier = Modifier.testTag("big_boss_stealth_default_switch"),
                    colors = SwitchDefaults.colors(checkedThumbColor = VdaaMidnightDeep, checkedTrackColor = VdaaTeal)
                )
            }

            OutlinedTextField(
                value = phrase,
                onValueChange = { phrase = it.take(180) },
                label = { Text("Entry Voice Phrase (Built-in TTS)") },
                placeholder = { Text("Attention everyone! Big Boss is coming!") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("big_boss_entry_phrase_input")
            )

            // Custom Audio Upload (Zero-Permission SAF Picker)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VdaaSurfaceElevated,
                border = BorderStroke(1.dp, VdaaOutline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = VdaaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (!localCustomAudioName.isNullOrBlank()) {
                                "Uploaded Clip: $localCustomAudioName"
                            } else {
                                "No local clip uploaded (using built-in Big Boss Voice)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (!localCustomAudioName.isNullOrBlank()) VdaaTeal else VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("big_boss_upload_audio_btn")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Audio")
                        }
                        if (!localCustomAudioName.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onClearLocalAudio,
                                modifier = Modifier.testTag("big_boss_clear_audio_btn")
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Default")
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = audioUrl,
                onValueChange = { audioUrl = it.take(500) },
                label = { Text("Optional Broadcast Audio URL (HTTPS MP3/WAV for all users)") },
                placeholder = { Text("https://.../big-boss-coming.mp3") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("big_boss_audio_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onTestSound(phrase, audioUrl) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("big_boss_test_voice_btn")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test Voice")
                }
                Button(
                    onClick = {
                        onSaveSettings(
                            voiceEnabled,
                            phrase.ifBlank { "Attention everyone! Big Boss is coming!" },
                            audioUrl.trim(),
                            localCustomAudioName ?: "",
                            stealthDefault
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("big_boss_save_voice_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaGold,
                        contentColor = VdaaMidnightDeep
                    )
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * BIG BOSS Super Admin Panel: Publish, pause/resume, and delete live
 * Banner, Video, and In-Style ads shown across Home & Voice Rooms.
 */
@Composable
fun BigBossAdsStudioPanel(
    ads: List<PlatformAd>,
    onCreateAd: (
        title: String,
        subtitle: String,
        adType: String,
        placement: String,
        mediaUrl: String,
        ctaLabel: String,
        ctaUrl: String,
        accentHex: String
    ) -> Unit,
    onToggleActive: (adId: String, active: Boolean) -> Unit,
    onDeleteAd: (adId: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var adType by remember { mutableStateOf("banner") }
    var placement by remember { mutableStateOf("all") }
    var mediaUrl by remember { mutableStateOf("") }
    var ctaLabel by remember { mutableStateOf("Explore Now") }
    var ctaUrl by remember { mutableStateOf("") }
    var accentHex by remember { mutableStateOf("#F4B942") }

    val accentPresets = listOf(
        "#F4B942" to "Gold",
        "#38BDF8" to "Blue",
        "#23B9B7" to "Teal",
        "#7C6BFF" to "Violet"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("big_boss_ads_studio_panel"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = "Platform Ads Studio",
                    tint = VdaaAccent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Platform Ads Studio (Banner / Video / In-Style)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VdaaTextPrimary
                    )
                    Text(
                        text = "Push instant promotional campaigns to Home Discover and live Voice Rooms.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary
                    )
                }
            }

            // Style chips
            Text(
                text = "Ad Format",
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTextMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("banner" to "Banner", "video" to "Video", "in_style" to "In-Style").forEach { (key, label) ->
                    FilterChip(
                        selected = adType == key,
                        onClick = { adType = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("ad_type_chip_$key"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VdaaAccent,
                            selectedLabelColor = VdaaTextPrimary
                        )
                    )
                }
            }

            // Placement chips
            Text(
                text = "Target Placement",
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTextMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to "Home + Rooms", "home" to "Home Only", "room" to "Rooms Only").forEach { (key, label) ->
                    FilterChip(
                        selected = placement == key,
                        onClick = { placement = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("ad_placement_chip_$key"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VdaaTealContainer,
                            selectedLabelColor = VdaaTeal
                        )
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100) },
                label = { Text("Ad Headline") },
                placeholder = { Text("Mega Weekend Voice Party!") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ad_title_input")
            )
            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it.take(240) },
                label = { Text("Subtitle / Description") },
                placeholder = { Text("Join now for bonus coins and live host battles") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ad_subtitle_input")
            )

            if (adType == "video") {
                OutlinedTextField(
                    value = mediaUrl,
                    onValueChange = { mediaUrl = it.take(500) },
                    label = { Text("Video Stream URL (HTTPS MP4)") },
                    placeholder = { Text("https://.../promo.mp4 (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ad_media_url_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ctaLabel,
                    onValueChange = { ctaLabel = it.take(40) },
                    label = { Text("Button Label") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ad_cta_label_input")
                )
                OutlinedTextField(
                    value = ctaUrl,
                    onValueChange = { ctaUrl = it.take(500) },
                    label = { Text("Action URL (optional)") },
                    placeholder = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.3f)
                        .testTag("ad_cta_url_input")
                )
            }

            // Accent color presets
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Accent:", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                accentPresets.forEach { (hex, name) ->
                    FilterChip(
                        selected = accentHex == hex,
                        onClick = { accentHex = hex },
                        label = { Text(name, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = parseAccentHexSafe(hex).copy(alpha = 0.25f),
                            selectedLabelColor = parseAccentHexSafe(hex)
                        )
                    )
                }
            }

            Button(
                onClick = {
                    if (title.trim().length >= 2) {
                        onCreateAd(title, subtitle, adType, placement, mediaUrl, ctaLabel, ctaUrl, accentHex)
                        title = ""
                        subtitle = ""
                        mediaUrl = ""
                        ctaUrl = ""
                    }
                },
                enabled = title.trim().length >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_platform_ad_btn"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VdaaAccent,
                    contentColor = VdaaTextPrimary
                )
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Publish ${adType.replace('_', '-').uppercase()} Ad Live", fontWeight = FontWeight.Bold)
            }

            if (ads.isNotEmpty()) {
                HorizontalDivider(color = VdaaOutline)
                Text(
                    text = "Active & Saved Campaigns (${ads.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = VdaaTextSecondary
                )
                ads.forEach { ad ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VdaaSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (ad.active) parseAccentHexSafe(ad.accentHex).copy(alpha = 0.55f) else VdaaOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ad.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = VdaaTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ad.adType.replace('_', '-').uppercase()} • ${ad.placement.uppercase()} • ${if (ad.active) "LIVE" else "PAUSED"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ad.active) VdaaTeal else VdaaTextMuted
                                )
                            }
                            Switch(
                                checked = ad.active,
                                onCheckedChange = { onToggleActive(ad.id, it) },
                                modifier = Modifier.testTag("toggle_ad_switch_${ad.id}")
                            )
                            IconButton(
                                onClick = { onDeleteAd(ad.id) },
                                modifier = Modifier.testTag("delete_ad_btn_${ad.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Delete Ad",
                                    tint = VdaaError
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
