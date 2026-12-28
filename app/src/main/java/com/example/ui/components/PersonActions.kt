package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextPrimary

/** One thing you can do with a person in the room. */
@Composable
internal fun PersonActionPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = VdaaTextPrimary,
    primary: Boolean = false,
    enabled: Boolean = true
) {
    val content = if (primary) VdaaOnAccent else tint
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (primary) VdaaAccent else VdaaSurfaceHighest,
        contentColor = content,
        shape = VdaaCorners.pill,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.55f)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
        }
    }
}
