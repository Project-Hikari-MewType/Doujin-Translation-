package com.yuu18id.mangatranslator.ui.subtitle

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yuu18id.mangatranslator.R
import com.yuu18id.mangatranslator.ui.translate.LanguageEngineSelectorBar

/**
 * Plain-text subtitle editor. No video import/export: the user opens .srt,
 * .ass, .ssa, .vtt or .txt, edits the text and saves it back to a text file.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleScreen(
    viewModel: SubtitleViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.open(uri) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) viewModel.export(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(state.fileName.ifBlank { stringResource(R.string.subtitle_title) })
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                actions = {
                    if (state.hasFile) {
                        IconButton(onClick = viewModel::resetToOriginal) {
                            Icon(
                                Icons.Default.RestartAlt,
                                contentDescription = stringResource(R.string.subtitle_reset)
                            )
                        }
                        IconButton(
                            onClick = {
                                saveLauncher.launch("${state.fileName.substringBeforeLast('.')}-id.txt")
                            },
                            enabled = !state.isTranslating
                        ) {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = stringResource(R.string.subtitle_export)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.subtitle_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Same language + engine selector as the manga translation screen.
            LanguageEngineSelectorBar(
                sourceLang = state.sourceLang,
                targetLang = state.targetLang,
                translatorType = state.translatorType,
                isTranslating = state.isTranslating,
                showReviewToggle = false,
                showOcrNote = false,
                onSourceLangChanged = viewModel::setSourceLang,
                onTargetLangChanged = viewModel::setTargetLang,
                onTranslatorTypeChanged = viewModel::setTranslatorType
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        openLauncher.launch(
                            arrayOf(
                                "application/x-subrip",
                                "text/plain",
                                "text/vtt",
                                "*/*"
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.subtitle_open))
                }
                Button(
                    onClick = viewModel::translate,
                    enabled = state.hasFile && !state.isTranslating,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Translate, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.subtitle_translate))
                }
            }

            if (state.stageMessage.isNotBlank() && !state.isTranslating) {
                Text(
                    text = state.stageMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.isTranslating) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(state.stageMessage, style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = state.editorText,
                onValueChange = viewModel::edit,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                label = { Text(stringResource(R.string.subtitle_editor_label)) },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                singleLine = false
            )

            if (state.hasTranslation) {
                OutlinedButton(
                    onClick = viewModel::resetToOriginal,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.subtitle_reset))
                }
            }
        }
    }

    state.error?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearError,
            confirmButton = {
                TextButton(onClick = viewModel::clearError) {
                    Text(stringResource(R.string.action_close))
                }
            },
            title = { Text(stringResource(R.string.subtitle_error_title)) },
            text = { Text(message) }
        )
    }

    state.savedName?.let { name ->
        AlertDialog(
            onDismissRequest = viewModel::clearSavedNotice,
            confirmButton = {
                TextButton(onClick = viewModel::clearSavedNotice) {
                    Text(stringResource(R.string.action_close))
                }
            },
            title = { Text(stringResource(R.string.subtitle_saved_title)) },
            text = { Text(stringResource(R.string.subtitle_saved_message, name)) }
        )
    }
}
