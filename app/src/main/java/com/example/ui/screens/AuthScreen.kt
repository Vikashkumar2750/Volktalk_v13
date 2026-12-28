package com.example.ui.screens

import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LockPerson
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.auth.AuthManager
import com.example.ui.theme.VdaaLiveOnInk
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isGuestLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showTerms by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    if (showTerms) TermsAndGuidelinesDialog(onDismiss = { showTerms = false })
    if (showPrivacy) PrivacyPolicyDialog(onDismiss = { showPrivacy = false })
    val isAnyLoading = isGoogleLoading || isGuestLoading

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(VdaaMidnightDeep, VdaaMidnight, VdaaMidnight)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .widthIn(max = 480.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Clean Minimal Top Brand Bar + Dark/Light Mode Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(VdaaCorners.medium)
                            .background(VdaaInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.app_icon_foreground_img),
                            contentDescription = "Voktalk logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(28.dp)
                                .testTag("auth_brand_logo")
                        )
                    }
                    Text(
                        text = "VOKTALK",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ThemeModeToggleButton()
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Centerpiece Hero Visual + Ultra-Clean Headline & 3 Compact Capability Pills
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(VdaaCorners.extraLarge)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_vdaa_hero_banner),
                        contentDescription = stringResource(id = R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        VdaaInk.copy(alpha = 0.20f),
                                        VdaaInk.copy(alpha = 0.88f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(22.dp)
                    ) {
                        VdaaLiveBadge("Live audio", VdaaLiveOnInk)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Your voice.\nYour people.",
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Live voice rooms and one-to-one calls.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Clean compact capability pills instead of heavy paragraph blocks
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuthFeaturePill(
                        icon = Icons.Rounded.Groups,
                        tint = VdaaAccent,
                        label = "Voice rooms"
                    )
                    AuthFeaturePill(
                        icon = Icons.Rounded.PhoneInTalk,
                        tint = VdaaAccent,
                        label = "One-to-one calls"
                    )
                    AuthFeaturePill(
                        icon = Icons.Rounded.LockPerson,
                        tint = VdaaGold,
                        label = "Hide your name"
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Clean Bottom CTA Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (errorMessage != null) {
                    Surface(
                        color = VdaaErrorContainer,
                        shape = VdaaCorners.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = VdaaError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isGoogleLoading = true
                        AuthManager.onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isGoogleLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isGoogleLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isGoogleLoading = false
                            }
                        )
                    },
                    enabled = !isAnyLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button"),
                    shape = VdaaCorners.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaAccent,
                        contentColor = VdaaOnAccent
                    )
                ) {
                    if (isGoogleLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = VdaaOnAccent,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Signing in...",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = VdaaOnAccent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(id = R.string.sign_in_google),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FilledTonalButton(
                    onClick = {
                        errorMessage = null
                        isGuestLoading = true
                        AuthManager.onGuestSignInClicked(
                            context = context,
                            onAuthSuccess = {
                                isGuestLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isGuestLoading = false
                                errorMessage = msg
                            },
                            scope = scope
                        )
                    },
                    enabled = !isAnyLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("anonymous_sign_in_button"),
                    shape = VdaaCorners.pill,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = VdaaSurface.copy(alpha = 0.65f),
                        contentColor = VdaaTextPrimary
                    )
                ) {
                    if (isGuestLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = VdaaAccent,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Entering as guest...",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = null,
                            tint = VdaaTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(id = R.string.sign_in_anonymous),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                SignInTerms(
                    onOpenTerms = { showTerms = true },
                    onOpenPrivacy = { showPrivacy = true }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = VdaaAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Powered by Techaasvik",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Google Play asks for this before anyone can post or talk: the age limit and the rules, both readable here. */
@Composable
private fun SignInTerms(onOpenTerms: () -> Unit, onOpenPrivacy: () -> Unit) {
    val linkStyle = TextLinkStyles(style = SpanStyle(color = VdaaTextPrimary, fontWeight = FontWeight.SemiBold))
    Text(
        text = buildAnnotatedString {
            append("By continuing, you say that you are 18 or older and agree to our ")
            withLink(LinkAnnotation.Clickable("terms", linkStyle) { onOpenTerms() }) { append("Terms and rules") }
            append(" and ")
            withLink(LinkAnnotation.Clickable("privacy", linkStyle) { onOpenPrivacy() }) { append("Privacy policy") }
            append(".")
        },
        style = MaterialTheme.typography.bodySmall,
        color = VdaaTextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().testTag("sign_in_terms")
    )
}

@Composable
private fun AuthFeaturePill(
    icon: ImageVector,
    tint: Color,
    label: String
) {
    Surface(
        color = VdaaSurface,
        shape = VdaaCorners.pill,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
