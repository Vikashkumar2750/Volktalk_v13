package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    LegalDocumentFullScreenDialog(
        title = "Privacy Policy",
        icon = Icons.Rounded.Policy,
        iconTint = VdaaTeal,
        testTag = "privacy_policy_dialog",
        onDismiss = onDismiss
    ) {
        LegalSectionHeading("1. Microphone, Live Voice Audio & Inbox Voice Messages")
        LegalBodyText(
            "Voktalk uses Android's Microphone permission (RECORD_AUDIO) for two distinct purposes:\n" +
                "• Live 1-to-1 Voice Calls & 10-Seat Audio Rooms: Live voice audio is streamed in real " +
                "time over encrypted WebRTC channels and is NEVER recorded, archived, or stored on our servers.\n" +
                "• Inbox Voice Messages: When you intentionally press and hold the Mic button in a private " +
                "1-to-1 friend chat, Voktalk records a short compressed audio clip (up to 60 seconds) and " +
                "stores it inside that private conversation in Cloud Firestore so both participants can play it " +
                "back. Voice notes are deleted when the conversation or account is deleted."
        )
        LegalBodyText(
            "Bluetooth headset permissions and the active-call foreground notification are used " +
                "only to route call audio cleanly to wired/Bluetooth earphones and keep audio stable " +
                "when you lock your screen or switch apps. They stop immediately when you tap Leave Room or End Call."
        )

        LegalSectionHeading("2. Firebase Authentication, Guest Sessions & Firestore")
        LegalBodyText(
            "We use Firebase Authentication (Google Sign-In and optional cache-backed Guest Login) " +
                "to manage your account. Guest sessions remain linked to your device cache so you keep " +
                "your guest profile until you clear app cache or delete your account. Cloud Firestore stores " +
                "your public profile (username, display name, bio, XP/level), room metadata, seats, safety " +
                "reports, block lists, friendships, and private inbox messages (text, photos, GIFs, and voice notes). " +
                "Firebase Remote Config delivers non-personal runtime configuration such as voice server URLs and ad switches."
        )

        LegalSectionHeading("3. YouTube Watch-Together Player in Voice Rooms")
        LegalBodyText(
            "Voice Room hosts may enable the embedded YouTube Watch-Together stage, which uses the " +
                "official YouTube IFrame Player API (youtube-nocookie.com) to play public YouTube videos " +
                "in sync for room listeners. By using this feature, you agree to be bound by the YouTube " +
                "Terms of Service (https://www.youtube.com/t/terms) and acknowledge Google's Privacy Policy " +
                "(https://policies.google.com/privacy). Voktalk never downloads, caches, strips ads from, " +
                "or extracts audio/video streams from YouTube."
        )

        LegalSectionHeading("4. Friends-Only Private & Shared TV Browser")
        LegalBodyText(
            "Friends in 1-to-1 Inbox chats or active 1-to-1 friend voice calls may use the built-in " +
                "Private Browser or mutually consented Shared TV Browser (Android WebView) to search " +
                "the web or watch public websites together:\n" +
                "• Mutual Consent: Shared TV Co-Browse in Inbox only starts after the invited friend taps Accept.\n" +
                "• Ephemeral Call Browser: The in-call Share-Safe Private Browser clears browsing history, " +
                "cookies, and web storage when closed.\n" +
                "• Third-Party Sites: Websites you visit inside the browser operate under their own privacy " +
                "policies and cookies. Voktalk does not inspect, log, or collect passwords, payment details, " +
                "or form inputs entered on third-party websites."
        )

        LegalSectionHeading("5. Google AdMob Advertising SDK")
        LegalBodyText(
            "Voktalk displays policy-compliant ads using the Google Mobile Ads (AdMob) SDK in clearly " +
                "separated, non-intrusive placements: Discovery lobby banners and native cards, the YouTube " +
                "video search picker, the Shared/Private Browser toolbar, a slim compact banner during " +
                "1-to-1 calls (never overlapping incoming answer controls or active video viewports), " +
                "voluntary rewarded coin ads in Wallet, and frequency-capped interstitials on call or " +
                "browser disconnect. AdMob may collect your device's Advertising ID (AD_ID), IP address, " +
                "coarse device diagnostics, and ad interaction metrics. You can reset or opt out of " +
                "personalized ads anytime in Android Settings > Google > Ads."
        )

        LegalSectionHeading("6. Google Play Billing & Virtual Purchases")
        LegalBodyText(
            "All digital purchases in Voktalk—including Coin packs, VIP auto-renewing subscriptions, " +
                "Profile Badges, and Value Bundles—are processed exclusively through Google Play Billing. " +
                "Voktalk does not collect or store your card, bank, or UPI details."
        )

        LegalSectionHeading("7. Account & Data Deletion")
        LegalBodyText(
            "You can permanently delete your Voktalk account (Google or Guest) and personal data at " +
                "any time via Profile > Legal, Privacy & Account > Delete Account & Data. For deletion " +
                "or privacy requests after uninstalling, contact support@volktalk.com or support@techaasvik.com."
        )

        LegalSectionHeading("8. Contact & Publisher")
        LegalBodyText(
            "Voktalk — Powered by Techaasvik\n" +
                "Contact: contact@voktalk.com\n" +
                "Support: support@volktalk.com\n" +
                "Techaasvik: support@techaasvik.com"
        )
    }
}

@Composable
fun TermsAndGuidelinesDialog(onDismiss: () -> Unit) {
    LegalDocumentFullScreenDialog(
        title = "Terms & Community Guidelines",
        icon = Icons.Rounded.Gavel,
        iconTint = VdaaGold,
        testTag = "terms_guidelines_dialog",
        onDismiss = onDismiss
    ) {
        LegalSectionHeading("1. 10-Seat Audio Room & 1-to-1 Call Community Rules")
        LegalBodyText(
            "Voktalk is a live community voice platform. To keep every 10-seat discussion room, " +
                "1-to-1 voice call, and private inbox thread safe, the following behavior is strictly prohibited:"
        )
        LegalBodyText(
            "• Hate speech, slurs, or discrimination based on race, religion, gender, nationality, " +
                "ethnicity, sexual orientation, or disability.\n" +
                "• Harassment, bullying, threats, doxxing, or targeted disruption of speakers.\n" +
                "• Sexually explicit audio, voice notes, images, or non-consensual content.\n" +
                "• Spam, scams, phishing links, impersonation, or illegal activity."
        )

        LegalSectionHeading("2. YouTube Watch-Together Compliance")
        LegalBodyText(
            "Room Hosts who play YouTube videos inside a Voice Room are solely responsible for ensuring " +
                "selected videos are appropriate for all room listeners and comply with YouTube's Terms of " +
                "Service and applicable copyright laws. Circumventing YouTube playback restrictions or " +
                "playing restricted/abusive content is prohibited."
        )

        LegalSectionHeading("3. Private & Shared Browser Conduct")
        LegalBodyText(
            "The Friends-Only Private Browser and Inbox Shared TV Browser are provided strictly for " +
                "lawful, consensual co-browsing between accepted friends. You must not navigate to " +
                "malicious, phishing, sexually explicit, pirated, or illegal websites during a shared session. " +
                "Either friend may immediately leave or close a Shared TV session at any time."
        )

        LegalSectionHeading("4. Inbox Voice Notes, Moderation & Enforcement")
        LegalBodyText(
            "Do not send abusive, harassing, or unsolicited explicit voice messages, photos, or GIFs in " +
                "private chats. Room Hosts and Admins may mute speakers, lock seats, and remove disruptive " +
                "users. Any user can Block another account or submit a Safety Report from any room, profile, " +
                "or chat thread. Voktalk reserves the right to restrict, suspend, or permanently ban accounts " +
                "that violate these Community Guidelines."
        )

        LegalSectionHeading("5. Virtual Coins, VIP Subscriptions & Refunds")
        LegalBodyText(
            "Virtual coins, badges, and bundles are digital items with no cash value and cannot be " +
                "transferred or redeemed for real currency. VIP subscriptions automatically renew via " +
                "Google Play unless cancelled at least 24 hours before the current period ends. " +
                "Manage subscriptions or request refunds directly in Google Play."
        )

        LegalSectionHeading("6. Network & Audio Quality Disclaimer")
        LegalBodyText(
            "Real-time WebRTC audio quality and embedded playback depend on your network connection " +
                "and device hardware. Voktalk is provided on an \"as is\" basis."
        )

        LegalSectionHeading("7. Support & Publisher")
        LegalBodyText(
            "Voktalk — Powered by Techaasvik\n" +
                "Contact: contact@voktalk.com\n" +
                "Support: support@volktalk.com · support@techaasvik.com"
        )
    }
}

@Composable
fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    LegalDocumentFullScreenDialog(
        title = "Open Source Licenses",
        icon = Icons.Rounded.Description,
        iconTint = VdaaAccent,
        testTag = "open_source_licenses_dialog",
        onDismiss = onDismiss
    ) {
        LegalSectionHeading("Jitsi Meet SDK & WebRTC Attribution")
        LegalBodyText(
            "Copyright 8x8, Inc. and the Jitsi community.\n" +
                "Licensed under the Apache License, Version 2.0 (the \"License\"); you may not use " +
                "this component except in compliance with the License."
        )

        LegalSectionHeading("Third-Party SDKs, APIs & Open Source Libraries")
        LegalBodyText(
            "• AndroidX & Jetpack Compose — Copyright The Android Open Source Project (Apache 2.0)\n" +
                "• Firebase Android SDK (Auth, Firestore, Remote Config) — Copyright Google LLC (Apache 2.0)\n" +
                "• Kotlin Standard Library & Coroutines — Copyright JetBrains s.r.o. (Apache 2.0)\n" +
                "• YouTube IFrame Player API — Governed by YouTube API Services Terms of Service\n" +
                "• Google Play Services, Billing Library & Mobile Ads (AdMob) SDK — Google APIs Terms of Service\n" +
                "• WebRTC Project — BSD 3-Clause License"
        )

        LegalSectionHeading("Apache License, Version 2.0 (Full Text)")
        Surface(
            color = VdaaMidnightDeep,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = APACHE_2_0_FULL_TEXT,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = VdaaTextSecondary,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
fun DeleteAccountDialog(
    userEmail: String?,
    isDeleting: Boolean,
    errorMessage: String?,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmInput by remember { mutableStateOf("") }
    val canConfirm = confirmInput.trim().equals("DELETE", ignoreCase = true) && !isDeleting

    LegalDocumentFullScreenDialog(
        title = "Delete Account & Data",
        icon = Icons.Rounded.DeleteForever,
        iconTint = VdaaError,
        testTag = "delete_account_dialog",
        onDismiss = { if (!isDeleting) onDismiss() }
    ) {
        Surface(
            color = VdaaErrorContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = VdaaError,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Permanent & Irreversible Action",
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaError,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Deleting your Voktalk account permanently removes your Firebase " +
                            "Authentication credentials, profile, private wallet/account records, " +
                            "notifications, block list, and friendships.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextPrimary
                    )
                }
            }
        }

        if (!userEmail.isNullOrBlank()) {
            Text(
                text = "Signed in as: $userEmail",
                style = MaterialTheme.typography.labelMedium,
                color = VdaaTeal
            )
        }

        LegalBodyText(
            "For your security, Google Sign-In re-authentication may be requested before final " +
                "deletion. Type DELETE below to confirm."
        )

        OutlinedTextField(
            value = confirmInput,
            onValueChange = { confirmInput = it.take(12) },
            label = { Text("Type DELETE to confirm") },
            singleLine = true,
            enabled = !isDeleting,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("delete_account_confirm_input")
        )

        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaError
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = onConfirmDelete,
            enabled = canConfirm,
            colors = ButtonDefaults.buttonColors(
                containerColor = VdaaError,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("confirm_delete_account_btn")
        ) {
            if (isDeleting) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Deleting Account...")
            } else {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Permanently Delete Account", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = onDismiss,
            enabled = !isDeleting,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Cancel", color = VdaaTextSecondary)
        }
    }
}

@Composable
private fun LegalDocumentFullScreenDialog(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    testTag: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VdaaMidnight)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag(testTag)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("${testTag}_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = VdaaTextPrimary
                        )
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = VdaaOutline.copy(alpha = 0.35f))
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    content()
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun LegalSectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = VdaaTeal,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun LegalBodyText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = VdaaTextSecondary
    )
}

private const val APACHE_2_0_FULL_TEXT = """Apache License
Version 2.0, January 2004
http://www.apache.org/licenses/

TERMS AND CONDITIONS FOR USE, REPRODUCTION, AND DISTRIBUTION

1. Definitions.

"License" shall mean the terms and conditions for use, reproduction, and distribution as defined by Sections 1 through 9 of this document.

"Licensor" shall mean the copyright owner or entity authorized by the copyright owner that is granting the License.

"Legal Entity" shall mean the union of the acting entity and all other entities that control, are controlled by, or are under common control with that entity. For the purposes of this definition, "control" means (i) the power, direct or indirect, to cause the direction or management of such entity, whether by contract or otherwise, or (ii) ownership of fifty percent (50%) or more of the outstanding shares, or (iii) beneficial ownership of such entity.

"You" (or "Your") shall mean an individual or Legal Entity exercising permissions granted by this License.

"Source" form shall mean the preferred form for making modifications, including but not limited to software source code, documentation source, and configuration files.

"Object" form shall mean any form resulting from mechanical transformation or translation of a Source form, including but not limited to compiled object code, generated documentation, and conversions to other media types.

"Work" shall mean the work of authorship, whether in Source or Object form, made available under the License, as indicated by a copyright notice that is included in or attached to the work.

"Derivative Works" shall mean any work, whether in Source or Object form, that is based on (or derived from) the Work and for which the editorial revisions, annotations, elaborations, or other modifications represent, as a whole, an original work of authorship. For the purposes of this License, Derivative Works shall not include works that remain separable from, or merely link (or bind by name) to the interfaces of, the Work and Derivative Works thereof.

"Contribution" shall mean any work of authorship, including the original version of the Work and any modifications or additions to that Work or Derivative Works thereof, that is intentionally submitted to Licensor for inclusion in the Work by the copyright owner or by an individual or Legal Entity authorized to submit on behalf of the copyright owner.

"Contributor" shall mean Licensor and any individual or Legal Entity on behalf of whom a Contribution has been received by Licensor and subsequently incorporated within the Work.

2. Grant of Copyright License. Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable copyright license to reproduce, prepare Derivative Works of, publicly display, publicly perform, sublicense, and distribute the Work and such Derivative Works in Source or Object form.

3. Grant of Patent License. Subject to the terms and conditions of this License, each Contributor hereby grants to You a perpetual, worldwide, non-exclusive, no-charge, royalty-free, irrevocable (except as stated in this section) patent license to make, have made, use, offer to sell, sell, import, and otherwise transfer the Work, where such license applies only to those patent claims licensable by such Contributor that are necessarily infringed by their Contribution(s) alone or by combination of their Contribution(s) with the Work to which such Contribution(s) was submitted. If You institute patent litigation against any entity (including a cross-claim or counterclaim in a lawsuit) alleging that the Work or a Contribution incorporated within the Work constitutes direct or contributory patent infringement, then any patent licenses granted to You under this License for that Work shall terminate as of the date such litigation is filed.

4. Redistribution. You may reproduce and distribute copies of the Work or Derivative Works thereof in any medium, with or without modifications, and in Source or Object form, provided that You meet the following conditions:
(a) You must give any other recipients of the Work or Derivative Works a copy of this License; and
(b) You must cause any modified files to carry prominent notices stating that You changed the files; and
(c) You must retain, in the Source form of any Derivative Works that You distribute, all copyright, patent, trademark, and attribution notices from the Source form of the Work, excluding those notices that do not pertain to any part of the Derivative Works; and
(d) If the Work includes a "NOTICE" text file as part of its distribution, then any Derivative Works that You distribute must include a readable copy of the attribution notices contained within such NOTICE file.

5. Submission of Contributions. Unless You explicitly state otherwise, any Contribution intentionally submitted for inclusion in the Work by You to the Licensor shall be under the terms and conditions of this License, without any additional terms or conditions.

6. Trademarks. This License does not grant permission to use the trade names, trademarks, service marks, or product names of the Licensor, except as required for reasonable and customary use in describing the origin of the Work and reproducing the content of the NOTICE file.

7. Disclaimer of Warranty. Unless required by applicable law or agreed to in writing, Licensor provides the Work (and each Contributor provides its Contributions) on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied, including, without limitation, any warranties or conditions of TITLE, NON-INFRINGEMENT, MERCHANTABILITY, or FITNESS FOR A PARTICULAR PURPOSE.

8. Limitation of Liability. In no event and under no legal theory, whether in tort (including negligence), contract, or otherwise, unless required by applicable law (such as deliberate and grossly negligent acts) or agreed to in writing, shall any Contributor be liable to You for damages, including any direct, indirect, special, incidental, or consequential damages of any character arising as a result of this License or out of the use or inability to use the Work.

9. Accepting Warranty or Additional Liability. While redistributing the Work or Derivative Works thereof, You may choose to offer, and charge a fee for, acceptance of support, warranty, indemnity, or other liability obligations and/or rights consistent with this License.

END OF TERMS AND CONDITIONS"""
