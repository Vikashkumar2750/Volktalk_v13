package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ui.viewmodel.GiftEffectEvent

@Composable
fun FullScreenGiftEffectOverlay(
    effect: GiftEffectEvent?,
    onFinished: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    GiftOverlayComponent(
        giftEvent = effect,
        onFinished = onFinished,
        modifier = modifier
    )
}
