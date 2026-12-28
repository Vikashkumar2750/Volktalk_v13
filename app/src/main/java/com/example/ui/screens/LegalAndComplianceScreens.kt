package com.example.ui.screens

import com.example.ui.components.VdaaTonalButton
import com.example.ui.components.VdaaTopBar
import com.example.ui.components.vdaaFieldColors
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOnError
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** Where people can reach us. The web pages in `public` show the same address. */
const val SupportEmail = "support@volktalk.com"

@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    LegalDocumentFullScreenDialog(title = "Privacy policy", testTag = "privacy_policy_dialog", onDismiss = onDismiss) {
        LegalSectionHeading("What this covers")
        LegalBodyText(
            "Voktalk is a voice app by Techaasvik for people aged 18 and over. This page says what we " +
                "collect, why, and how you can remove it."
        )

        LegalSectionHeading("Your account")
        LegalBodyText(
            "When you sign in with Google we keep your name, email and account ID. A guest account " +
                "has an ID only. We also keep what you add to your profile, such as your name, bio, level " +
                "and photo colour."
        )
        LegalBodyText(
            "Other people can see your profile, but never your email."
        )

        LegalSectionHeading("Your voice")
        LegalBodyText(
            "We use the microphone only while you are in a room, on a call or recording a voice note."
        )
        LegalBodyText(
            "Live voice is sent over an encrypted connection and we do not record it. It passes " +
                "through a voice server, which may be run by another company."
        )
        LegalBodyText(
            "Trained safety staff may listen in a room without showing in the people list, to check " +
                "reports and stop abuse."
        )

        LegalSectionHeading("Messages")
        LegalBodyText(
            "Private messages, photos, GIFs and voice notes are stored so that both people can open " +
                "them later. Room chat is stored too. Automatic filters hide abusive words."
        )

        LegalSectionHeading("Screen sharing")
        LegalBodyText(
            "In a call with a friend you can share your screen. It starts only after you agree on " +
                "Android's own screen, and your friend sees everything on it until you stop."
        )

        LegalSectionHeading("Your phone")
        LegalBodyText(
            "We keep a scrambled code made from your phone's ID. It helps us stop banned people from " +
                "opening new accounts. We do not collect your location or contacts."
        )

        LegalSectionHeading("YouTube")
        LegalBodyText(
            "Rooms can play videos with the YouTube player. When you use it, the YouTube Terms of " +
                "Service (youtube.com/t/terms) and the Google Privacy Policy " +
                "(policies.google.com/privacy) apply."
        )

        LegalSectionHeading("Ads")
        LegalBodyText(
            "We show ads with Google AdMob. AdMob may use your advertising ID, IP address and what " +
                "you do with an ad. You can reset or delete your advertising ID in Android settings, " +
                "under Google and then Ads."
        )

        LegalSectionHeading("Payments")
        LegalBodyText(
            "Google Play handles every payment. We see what you bought, but never your card, bank or " +
                "UPI details."
        )

        LegalSectionHeading("Reports and blocks")
        LegalBodyText(
            "When you report someone we keep the report, who sent it, who it is about and when. We " +
                "use it to act on abuse, and we keep it even if one of the accounts is deleted."
        )

        LegalSectionHeading("Deleting your data")
        LegalBodyText(
            "You can delete your account in Profile, under Legal and account. This removes your " +
                "sign-in, profile, coins, friends, blocks and notifications."
        )
        LegalBodyText(
            "Messages you already sent stay in the other person's chat, and rooms you made may stay " +
                "for a while. Write to us if you want these removed too. We reply within 7 working days."
        )

        LegalSectionHeading("Contact")
        LegalBodyText(
            "Write to $SupportEmail. Voktalk is made by Techaasvik."
        )
    }
}

@Composable
fun TermsAndGuidelinesDialog(onDismiss: () -> Unit) {
    LegalDocumentFullScreenDialog(title = "Terms and rules", testTag = "terms_guidelines_dialog", onDismiss = onDismiss) {
        LegalSectionHeading("Who can use Voktalk")
        LegalBodyText(
            "You must be 18 or older. We close accounts of people who are younger."
        )

        LegalSectionHeading("Be kind")
        LegalBodyText(
            "These things are not allowed anywhere in Voktalk, in voice, chat, photos, GIFs, profiles " +
                "or a shared screen:"
        )
        LegalBodyText(
            "• Hate or insults about someone's religion, caste, race, gender, sexuality, country or disability\n" +
                "• Bullying, threats, or sharing someone's private details\n" +
                "• Nudity, porn or sexual talk, and asking for it\n" +
                "• Spam, scams, fake accounts or anything against the law"
        )

        LegalSectionHeading("Child safety")
        LegalBodyText(
            "We have zero tolerance for child sexual abuse or exploitation. This includes sexual " +
                "content about children, grooming and asking a child for photos."
        )
        LegalBodyText(
            "We remove it, close the account and report it to the authorities. If you see it, use " +
                "Report in the app or write to $SupportEmail."
        )

        LegalSectionHeading("Rooms and hosts")
        LegalBodyText(
            "Hosts and admins can mute people, remove them from a seat or from the room, and lock " +
                "seats. People in the room can also vote to remove someone."
        )

        LegalSectionHeading("Report and block")
        LegalBodyText(
            "You can report or block a person from a room, a call, a chat or their profile. You can " +
                "also report a single message: press and hold it."
        )
        LegalBodyText(
            "Our team checks reports. We may remove content, limit an account or close it."
        )

        LegalSectionHeading("Videos in rooms")
        LegalBodyText(
            "The person who plays a video is responsible for it. It must be fine for everyone in the " +
                "room and follow YouTube's Terms of Service."
        )

        LegalSectionHeading("Coins and VIP")
        LegalBodyText(
            "Coins, badges and gifts have no cash value. You can't sell them or turn them into money."
        )
        LegalBodyText(
            "VIP renews on its own through Google Play until you cancel it there. Google Play also " +
                "handles refunds."
        )

        LegalSectionHeading("Good to know")
        LegalBodyText(
            "Voice quality depends on your phone and internet. We can't promise that Voktalk always " +
                "works without a break."
        )

        LegalSectionHeading("Contact")
        LegalBodyText(
            "Write to $SupportEmail. Voktalk is made by Techaasvik."
        )
    }
}

@Composable
fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    LegalDocumentFullScreenDialog(
        title = "Open source licences",
        testTag = "open_source_licenses_dialog",
        onDismiss = onDismiss
    ) {
        LegalSectionHeading("Jitsi Meet and WebRTC")
        LegalBodyText(
            "Copyright 8x8, Inc. and the Jitsi community.\n" +
                "Licensed under the Apache License, Version 2.0 (the \"License\"); you may not use " +
                "this component except in compliance with the License."
        )

        LegalSectionHeading("Other libraries")
        LegalBodyText(
            "• AndroidX & Jetpack Compose — Copyright The Android Open Source Project (Apache 2.0)\n" +
                "• Firebase Android SDK (Auth, Firestore, Remote Config) — Copyright Google LLC (Apache 2.0)\n" +
                "• Kotlin Standard Library & Coroutines — Copyright JetBrains s.r.o. (Apache 2.0)\n" +
                "• YouTube IFrame Player API — Governed by YouTube API Services Terms of Service\n" +
                "• Google Play Services, Billing Library & Mobile Ads (AdMob) SDK — Google APIs Terms of Service\n" +
                "• WebRTC Project — BSD 3-Clause License"
        )

        LegalSectionHeading("Apache License 2.0")
        Surface(
            color = VdaaSurfaceElevated,
            shape = VdaaCorners.medium,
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
        title = "Delete account",
        testTag = "delete_account_dialog",
        onDismiss = { if (!isDeleting) onDismiss() }
    ) {
        Text(
            text = "This can't be undone",
            style = MaterialTheme.typography.titleLarge,
            color = VdaaTextPrimary
        )
        LegalBodyText("Your sign-in, profile, coins, friends, blocks and notifications are removed for good.")
        LegalBodyText(
            "Messages you already sent stay in the other person's chat. To remove them too, write to $SupportEmail " +
                "before you delete your account."
        )
        if (!userEmail.isNullOrBlank()) {
            LegalBodyText("You are signed in as $userEmail. Google may ask you to sign in once more.")
        }

        OutlinedTextField(
            value = confirmInput,
            onValueChange = { confirmInput = it.take(12) },
            label = { Text("Type DELETE to confirm") },
            singleLine = true,
            enabled = !isDeleting,
            shape = VdaaCorners.medium,
            colors = vdaaFieldColors(),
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
                contentColor = VdaaOnError
            ),
            shape = VdaaCorners.pill,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("confirm_delete_account_btn")
        ) {
            if (isDeleting) {
                CircularProgressIndicator(
                    color = VdaaOnError,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Deleting")
            } else {
                Text("Delete my account", style = MaterialTheme.typography.labelLarge)
            }
        }

        VdaaTonalButton(
            text = "Keep my account",
            onClick = onDismiss,
            enabled = !isDeleting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LegalDocumentFullScreenDialog(
    title: String,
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
                VdaaTopBar(title = title, onBack = onDismiss, backTestTag = "${testTag}_back_btn")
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
        color = VdaaTextPrimary,
        modifier = Modifier.padding(top = 8.dp)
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
