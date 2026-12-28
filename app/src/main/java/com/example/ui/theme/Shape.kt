package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** The only corner sizes the app uses. Pick by the size of the element, not by the screen. */
object VdaaCorners {
    /** Badges, tags and small thumbnails. */
    val small = RoundedCornerShape(8.dp)
    /** Buttons, inputs and list rows. */
    val medium = RoundedCornerShape(12.dp)
    /** Cards. */
    val large = RoundedCornerShape(16.dp)
    /** Sheets, dialogs and hero cards. */
    val extraLarge = RoundedCornerShape(24.dp)
    /** Fully rounded chips and main actions. */
    val pill = RoundedCornerShape(50)
}
