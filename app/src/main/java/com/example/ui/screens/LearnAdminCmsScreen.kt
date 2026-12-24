package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.learn.LearnBulkImportParser
import com.example.data.learn.LearnContentStatus
import com.example.data.learn.LearnDistributionEngine
import com.example.data.learn.LearnLevel
import com.example.data.learn.LearnVocabWord
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.viewmodel.LearnViewModel

/**
 * Authorized-admin-only Content Management Panel for Learn & Grow.
 * Supports shortage alerts, starter seeding, manual word authoring, CSV/JSON bulk import with
 * validation preview, approval/scheduling/archiving, and immutable version history.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnAdminCmsScreen(
    viewModel: LearnViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var tab by remember { mutableIntStateOf(0) } // 0=Overview/Shortage, 1=Add Word, 2=Bulk Import, 3=Manage & History

    BackHandler(onBack = onBack)

    LaunchedEffect(state.feedbackMessage, state.errorMessage) {
        val msg = state.errorMessage ?: state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VdaaMidnightDeep),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("learn_admin_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Column {
                        Text("Learn & Grow Admin CMS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Manual authoring · Bulk CSV/JSON · Zero AI", style = MaterialTheme.typography.labelSmall, color = VdaaGold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Overview") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Add Word") })
                FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Bulk Import") })
                FilterChip(selected = tab == 3, onClick = { tab = 3 }, label = { Text("Manage") })
            }

            when (tab) {
                0 -> AdminOverviewTab(state = state, onSeed = viewModel::seedStarterLibrary)
                1 -> AdminManualVocabTab(isBusy = state.isAdminBusy, onSave = viewModel::saveManualVocabWord)
                2 -> AdminBulkImportTab(viewModel = viewModel, state = state)
                else -> AdminManageTab(viewModel = viewModel, state = state)
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    state: com.example.ui.viewmodel.LearnUiState,
    onSeed: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = VdaaSurface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Seed Verified Master Pack (4,204 Items)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Uploads the deep v3 verified bilingual Master Pack (1,000 vocabulary words, 24 English-teacher grammar chapters, 24 researched intellectual essays, 24 authentic Sanatan lessons, 3,120 balanced MCQs incl. Synonyms & Antonyms, and 12 verified sources) in safe 400-doc batches. Every item stays editable from both Android and Web Super Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted
                    )
                    Button(
                        onClick = onSeed,
                        enabled = !state.isAdminBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                        modifier = Modifier.testTag("learn_admin_seed_btn")
                    ) {
                        if (state.isAdminBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("Seed / Refresh Master Pack (4,204)")
                    }
                }
            }
        }
        item {
            Text("Content Shortage Alerts (vs Launch Targets)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(state.shortageAlerts) { alert ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VdaaSurface,
                border = BorderStroke(1.dp, if (alert.isLow) VdaaGold.copy(alpha = 0.55f) else VdaaTeal.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (alert.isLow) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (alert.isLow) VdaaGold else VdaaTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(alert.categoryLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(alert.note, style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                    }
                    Text(
                        text = "${alert.approvedCount}/${alert.targetCount}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (alert.isLow) VdaaGold else VdaaTeal
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminManualVocabTab(
    isBusy: Boolean,
    onSave: (LearnVocabWord) -> Unit
) {
    var word by remember { mutableStateOf("") }
    var pronunciation by remember { mutableStateOf("") }
    var englishMeaning by remember { mutableStateOf("") }
    var hindiMeaning by remember { mutableStateOf("") }
    var ex1 by remember { mutableStateOf("") }
    var ex2 by remember { mutableStateOf("") }
    var ex3 by remember { mutableStateOf("") }
    var synonyms by remember { mutableStateOf("") }
    var antonyms by remember { mutableStateOf("") }
    var mistake by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(LearnLevel.BEGINNER) }
    var status by remember { mutableStateOf(LearnContentStatus.APPROVED) }
    var publishDate by remember { mutableStateOf(LearnDistributionEngine.todayIso()) }

    val canSave = word.isNotBlank() && englishMeaning.isNotBlank() && hindiMeaning.isNotBlank() &&
        ex1.isNotBlank() && ex2.isNotBlank() && ex3.isNotBlank()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text("English Word *") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = pronunciation, onValueChange = { pronunciation = it }, label = { Text("Pronunciation (e.g. ri-LUK-tuhnt)") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = englishMeaning, onValueChange = { englishMeaning = it }, label = { Text("English Meaning *") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = hindiMeaning, onValueChange = { hindiMeaning = it }, label = { Text("Hindi Meaning *") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = ex1, onValueChange = { ex1 = it }, label = { Text("Example 1 (Indian everyday context) *") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = ex2, onValueChange = { ex2 = it }, label = { Text("Example 2 *") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = ex3, onValueChange = { ex3 = it }, label = { Text("Example 3 *") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = synonyms, onValueChange = { synonyms = it }, label = { Text("Synonyms (comma separated)") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = antonyms, onValueChange = { antonyms = it }, label = { Text("Antonyms (comma separated)") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            OutlinedTextField(value = mistake, onValueChange = { mistake = it }, label = { Text("Common Mistake") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LearnLevel.entries.forEach { lvl ->
                    FilterChip(selected = level == lvl, onClick = { level = lvl }, label = { Text(lvl.label) })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(LearnContentStatus.DRAFT, LearnContentStatus.APPROVED, LearnContentStatus.SCHEDULED).forEach { st ->
                    FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) })
                }
            }
        }
        item {
            OutlinedTextField(value = publishDate, onValueChange = { publishDate = it }, label = { Text("Publish Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
        }
        item {
            Button(
                enabled = canSave && !isBusy,
                onClick = {
                    onSave(
                        LearnVocabWord(
                            id = LearnBulkImportParser.sanitizeId("v_$word"),
                            word = word.trim(),
                            pronunciation = pronunciation.trim(),
                            englishMeaning = englishMeaning.trim(),
                            hindiMeaning = hindiMeaning.trim(),
                            level = level.wire,
                            examples = listOf(ex1.trim(), ex2.trim(), ex3.trim()),
                            synonyms = synonyms.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            antonyms = antonyms.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            commonMistake = mistake.trim(),
                            status = status.wire,
                            publishDate = publishDate.trim()
                        )
                    )
                    word = ""; pronunciation = ""; englishMeaning = ""; hindiMeaning = ""
                    ex1 = ""; ex2 = ""; ex3 = ""; synonyms = ""; antonyms = ""; mistake = ""
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("learn_admin_save_word_btn")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Vocabulary Word")
            }
        }
    }
}

@Composable
private fun AdminBulkImportTab(
    viewModel: LearnViewModel,
    state: com.example.ui.viewmodel.LearnUiState
) {
    var rawText by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Paste CSV or JSON Array (Vocab Batch Import)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { rawText = LearnBulkImportParser.VOCAB_CSV_TEMPLATE }) { Text("Load CSV Template") }
                TextButton(onClick = { rawText = LearnBulkImportParser.VOCAB_JSON_TEMPLATE }) { Text("Load JSON Template") }
            }
            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                label = { Text("CSV or JSON Content") },
                minLines = 6,
                maxLines = 12,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("learn_bulk_import_input")
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.previewBulkVocab(rawText) },
                enabled = rawText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("learn_bulk_preview_btn")
            ) {
                Text("Validate & Preview Import")
            }
        }

        state.bulkPreview?.let { preview ->
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = VdaaSurface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Preview: ${preview.validItems.size} valid · ${preview.duplicateCount} duplicates · ${preview.errors.size} issues (of ${preview.totalRows} rows)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        preview.errors.take(10).forEach { err ->
                            Text("Row ${err.rowNumber} (${err.identifier}): ${err.message}", style = MaterialTheme.typography.labelSmall, color = VdaaError)
                        }
                        if (preview.validItems.isNotEmpty()) {
                            Button(
                                onClick = viewModel::commitBulkVocabImport,
                                enabled = !state.isAdminBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("learn_bulk_confirm_btn")
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Confirm Import (${preview.validItems.size} Words)")
                            }
                        }
                    }
                }
            }
        }

        state.lastBulkResult?.let { result ->
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = VdaaTeal.copy(alpha = 0.14f)) {
                    Text(
                        text = "Last Import: ${result.successfulRecords}/${result.totalRecords} saved · ${result.duplicateRecords} duplicates · ${result.failedRecords} failed.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminManageTab(
    viewModel: LearnViewModel,
    state: com.example.ui.viewmodel.LearnUiState
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Vocabulary Status & Scheduling (${state.library.vocabWords.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(state.library.vocabWords.take(40), key = { it.id }) { word ->
            Surface(shape = RoundedCornerShape(12.dp), color = VdaaSurface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${word.word} (${word.level})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("${word.status.uppercase()} · Publish ${word.publishDate}", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                    }
                    Row {
                        IconButton(
                            onClick = { viewModel.updateItemStatus("vocab", word.id, LearnContentStatus.APPROVED, LearnDistributionEngine.todayIso()) }
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Approve", tint = VdaaTeal)
                        }
                        IconButton(
                            onClick = { viewModel.updateItemStatus("vocab", word.id, LearnContentStatus.SCHEDULED, word.publishDate) }
                        ) {
                            Icon(Icons.Rounded.Schedule, contentDescription = "Schedule", tint = VdaaGold)
                        }
                        IconButton(
                            onClick = { viewModel.updateItemStatus("vocab", word.id, LearnContentStatus.ARCHIVED, word.publishDate) }
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Archive", tint = VdaaError)
                        }
                    }
                }
            }
        }
        if (state.versionHistory.isNotEmpty()) {
            item {
                Spacer(Modifier.height(8.dp))
                Text("Content Version History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            items(state.versionHistory.take(15), key = { it.id }) { ver ->
                Surface(shape = RoundedCornerShape(10.dp), color = VdaaSurface) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("${ver.entityType}:${ver.entityId} (v${ver.versionNumber})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("${ver.summary} · by ${ver.editedByEmail}", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                    }
                }
            }
        }
    }
}
