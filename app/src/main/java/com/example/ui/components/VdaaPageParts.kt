package com.example.ui.components

import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOnError
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** The header of every full page: back, title, one line of context, then actions. */
@Composable
fun VdaaTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backDescription: String = "Back",
    backTestTag: String = "",
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack, modifier = Modifier
                .size(48.dp)
                .testTag(backTestTag)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backDescription, tint = VdaaTextPrimary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        actions()
    }
}

/** Keeps a top bar clear of the status bar and display cutouts. */
@Composable
fun Modifier.windowInsetsTopAndSides(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))

/** One option of [VdaaSegmentedTabs]. */
data class VdaaTabOption(val label: String, val count: Int? = null, val testTag: String = "")

/** Two to four views of the same page. On a sheet, set [container] to VdaaSurfaceElevated. */
@Composable
fun VdaaSegmentedTabs(
    options: List<VdaaTabOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    container: Color = VdaaSurface
) {
    Surface(color = container, shape = VdaaCorners.pill, modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(4.dp).selectableGroup()) {
            options.forEachIndexed { index, option ->
                val selected = index == selectedIndex
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(VdaaCorners.pill)
                        .then(if (option.testTag.isNotEmpty()) Modifier.testTag(option.testTag) else Modifier)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(index) }),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        color = if (selected) VdaaSurfaceHighest else Color.Transparent,
                        shape = VdaaCorners.pill,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.heightIn(min = 44.dp).padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) VdaaTextPrimary else VdaaTextSecondary,
                                maxLines = 1
                            )
                            if (option.count != null) {
                                Text(
                                    text = "${option.count}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (selected) VdaaAccent else VdaaTextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Filled text field colours: no outline until the field has focus. */
@Composable
fun vdaaFieldColors(container: Color = VdaaSurfaceElevated): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    focusedBorderColor = VdaaAccent,
    unfocusedBorderColor = Color.Transparent,
    focusedTextColor = VdaaTextPrimary,
    unfocusedTextColor = VdaaTextPrimary,
    focusedLabelColor = VdaaAccent,
    unfocusedLabelColor = VdaaTextSecondary,
    cursorColor = VdaaAccent
)

/** Search inside a list. */
@Composable
fun VdaaSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = VdaaTextMuted, maxLines = 1) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VdaaTextSecondary) },
        trailingIcon = if (value.isEmpty()) null else {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = VdaaTextSecondary)
                }
            }
        },
        singleLine = true,
        shape = VdaaCorners.pill,
        colors = vdaaFieldColors(),
        modifier = modifier.fillMaxWidth().testTag(testTag)
    )
}

/** Any action that is not the main one on the screen. Use [danger] for block, remove and delete. */
@Composable
fun VdaaTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
    enabled: Boolean = true,
    testTag: String = ""
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = VdaaCorners.pill,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = VdaaSurfaceElevated,
            contentColor = if (danger) VdaaError else VdaaTextPrimary,
            disabledContainerColor = VdaaSurfaceElevated,
            disabledContentColor = VdaaTextMuted
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Colours for a [FilterChip] with its own content. Use it with a pill shape and no border. */
@Composable
fun vdaaChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = VdaaSurfaceElevated,
    labelColor = VdaaTextPrimary,
    iconColor = VdaaTextSecondary,
    selectedContainerColor = VdaaAccent,
    selectedLabelColor = VdaaOnAccent,
    selectedLeadingIconColor = VdaaOnAccent
)

/** One of a few choices, such as a filter or a person. */
@Composable
fun VdaaChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    swatch: Color? = null,
    testTag: String = ""
) {
    val content = if (selected) VdaaOnAccent else VdaaTextPrimary
    Surface(
        selected = selected,
        onClick = onClick,
        color = if (selected) VdaaAccent else VdaaSurfaceElevated,
        contentColor = content,
        shape = VdaaCorners.pill,
        modifier = modifier.then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (swatch != null) Box(Modifier.size(16.dp).clip(VdaaCorners.pill).background(swatch))
            if (icon != null) Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
        }
    }
}

/** A short notice inside a page, such as "Your seat is locked". */
@Composable
fun VdaaNotice(
    text: String,
    icon: ImageVector,
    tint: Color,
    container: Color,
    modifier: Modifier = Modifier
) {
    Surface(color = container, shape = VdaaCorners.medium, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = VdaaTextPrimary)
        }
    }
}

/** Asks before something that is hard to undo. Name the action on the button, not "OK". */
@Composable
fun VdaaConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmTestTag: String = ""
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium, color = VdaaTextSecondary) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = VdaaCorners.pill,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = VdaaOnError),
                modifier = Modifier.heightIn(min = 48.dp).testTag(confirmTestTag)
            ) { Text(confirmLabel, style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
            }
        }
    )
}

/** Quick actions and pickers that open over the current screen. The content scrolls when it is long. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VdaaBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VdaaSurface,
        contentColor = VdaaTextPrimary,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .testTag(testTag)
                .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** A row of numbers with their labels, such as level, streak and XP. */
@Composable
fun VdaaStatRow(stats: List<Pair<String, String>>, modifier: Modifier = Modifier, container: Color = VdaaSurfaceElevated) {
    Surface(color = container, shape = VdaaCorners.large, modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
            stats.forEach { (value, label) ->
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = VdaaTextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Pick a reason, add details, send. The same form is used wherever someone can be reported. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VdaaReportForm(
    reasons: List<String>,
    onSubmit: (reason: String) -> Unit,
    modifier: Modifier = Modifier,
    detailsTestTag: String = "",
    submitTestTag: String = ""
) {
    var reason by rememberSaveable { mutableStateOf(reasons.first()) }
    var details by rememberSaveable { mutableStateOf("") }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("What happened?", style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            reasons.forEach { option ->
                VdaaChoiceChip(label = option, selected = option == reason, onClick = { reason = option })
            }
        }
        OutlinedTextField(
            value = details,
            onValueChange = { details = it.take(220) },
            label = { Text("Add details (optional)") },
            maxLines = 3,
            shape = VdaaCorners.medium,
            colors = vdaaFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag(detailsTestTag)
        )
        Button(
            onClick = {
                val extra = details.trim()
                onSubmit((if (extra.isEmpty()) reason else "$reason: $extra").take(300))
            },
            shape = VdaaCorners.pill,
            colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = VdaaOnError),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(submitTestTag)
        ) { Text("Send report", style = MaterialTheme.typography.labelLarge) }
        Text(
            text = "This goes to the Voktalk safety team.",
            style = MaterialTheme.typography.bodySmall,
            color = VdaaTextSecondary
        )
    }
}

/** Shown in place of a list that has nothing in it. */
@Composable
fun VdaaEmptyList(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(color = VdaaSurface, shape = VdaaCorners.pill, modifier = Modifier.padding(bottom = 8.dp).size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = VdaaTextSecondary, modifier = Modifier.size(28.dp))
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = VdaaTextSecondary, textAlign = TextAlign.Center)
    }
}
