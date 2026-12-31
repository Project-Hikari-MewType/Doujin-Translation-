package com.yuu18id.mangatranslator.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Input
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yuu18id.mangatranslator.R
import com.yuu18id.mangatranslator.data.ml.local.LocalModelCatalog
import com.yuu18id.mangatranslator.data.ml.local.LocalModelInfo
import com.yuu18id.mangatranslator.data.ml.local.LocalModelState
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModel
import com.yuu18id.mangatranslator.data.ml.ocr.chimahon.ChimahonOcrModelState
import com.yuu18id.mangatranslator.data.translation.prompt.LlmPromptConfig
import com.yuu18id.mangatranslator.domain.model.Language
import com.yuu18id.mangatranslator.domain.model.TranslatorType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val autoDetectLabel = stringResource(R.string.translate_source_auto)

    var showClearHistoryDialog by remember { mutableStateOf(false) }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.settings_dialog_clear_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.settings_dialog_clear_msg)) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        showClearHistoryDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_clear_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = stringResource(R.string.settings_title), 
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold 
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Language & Translation Defaults
            SettingsSection(
                title = stringResource(R.string.settings_language_engine),
                icon = Icons.Default.Translate
            ) {
                SettingsDropdownItem(
                    label = stringResource(R.string.settings_default_source_lang),
                    icon = Icons.AutoMirrored.Filled.Input,
                    options = remember { listOf<Language?>(null) + Language.values() },
                    selectedOption = uiState.config.translator.sourceLang,
                    onOptionSelected = viewModel::updateSourceLanguage,
                    optionLabel = { it?.displayName ?: autoDetectLabel }
                )

                if (uiState.config.translator.sourceLang != null &&
                    uiState.config.translator.sourceLang != Language.JPN
                ) {
                    Text(
                        text = stringResource(R.string.translate_source_ocr_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsDropdownItem(
                    label = stringResource(R.string.settings_default_target_lang),
                    icon = Icons.Default.Check,
                    options = remember { Language.values().toList() },
                    selectedOption = uiState.config.translator.targetLang,
                    onOptionSelected = viewModel::updateTargetLanguage,
                    optionLabel = { it.displayName }
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsDropdownItem(
                    label = stringResource(R.string.settings_default_translator),
                    icon = Icons.Default.SmartToy,
                    options = remember { TranslatorType.values().toList() },
                    selectedOption = uiState.config.translator.translatorType,
                    onOptionSelected = viewModel::updateTranslator,
                    optionLabel = { it.displayName }
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsDropdownItem(
                    label = stringResource(R.string.settings_default_ocr_engine),
                    icon = Icons.Default.TextFields,
                    options = remember { com.yuu18id.mangatranslator.domain.model.OcrType.values().toList() },
                    selectedOption = uiState.config.ocr.ocrType,
                    onOptionSelected = viewModel::updateOcrType,
                    optionLabel = { context.getString(it.titleResId) }
                )
            }

            // 2. AI Translation Engines & Dynamic API Models
            ApiKeysSettingsSection(viewModel = viewModel, uiState = uiState)

            // 2b. On-device local AI models (Hugging Face downloads)
            LocalAiSettingsSection(viewModel = viewModel, uiState = uiState)

            // 2c. Optional local OCR models (Chimahon Paddle OCR / ScreenAI)
            LocalOcrSettingsSection(viewModel = viewModel, uiState = uiState)

            // 3. LLM Custom System Prompt
            CustomSystemPromptSection(viewModel = viewModel, uiState = uiState)

            // 4. Storage Management
            SettingsSection(
                title = stringResource(R.string.settings_storage),
                icon = Icons.Default.Storage
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearHistoryDialog = true }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_clear_history_btn),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = stringResource(R.string.settings_storage_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. About & App Info
            AboutAppSection()

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun ApiKeysSettingsSection(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState
) {
    var expandedProvider by remember { mutableStateOf<TranslatorType?>(uiState.config.translator.translatorType) }

    SettingsSection(
        title = stringResource(R.string.settings_api_keys),
        icon = Icons.Default.Key
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_api_keys_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )

            // Providers list
            val providers = remember {
                listOf(
                    Triple(TranslatorType.GROQ, "Groq", "https://console.groq.com/keys"),
                    Triple(TranslatorType.GEMINI, "Google Gemini", "https://aistudio.google.com/app/apikey"),
                    Triple(TranslatorType.OPENROUTER, "OpenRouter", "https://openrouter.ai/keys"),
                    Triple(TranslatorType.CLAUDE, "Anthropic Claude", "https://console.anthropic.com/settings/keys"),
                    Triple(TranslatorType.DEEPSEEK, "DeepSeek", "https://platform.deepseek.com/api_keys"),
                    Triple(TranslatorType.GLM, "Zhipu AI (GLM)", "https://open.bigmodel.cn/usercenter/apikeys"),
                    Triple(TranslatorType.OPENAI, "OpenAI", "https://platform.openai.com/api-keys"),
                    Triple(TranslatorType.CUSTOM, "Custom (OpenAI-Compatible)", ""),
                    Triple(TranslatorType.DEEPL, "DeepL", "https://www.deepl.com/pro-api"),
                    Triple(TranslatorType.PAPAGO, "Naver Papago", "https://developers.naver.com/main/")
                )
            }

            providers.forEach { (type, name, portalUrl) ->
                val currentKey = uiState.apiKeys[type] ?: ""
                val isCurrentDefault = uiState.config.translator.translatorType == type
                val isExpanded = expandedProvider == type

                ProviderApiKeyCard(
                    providerType = type,
                    title = name,
                    portalUrl = portalUrl,
                    currentKey = currentKey,
                    isDefault = isCurrentDefault,
                    isExpanded = isExpanded,
                    onToggleExpand = {
                        expandedProvider = if (isExpanded) null else type
                    },
                    onKeySaved = { viewModel.saveApiKey(type, it) },
                    extraContent = if (type.isLlm) {
                        {
                            if (type == TranslatorType.CUSTOM) {
                                var localUrl by remember(uiState.customBaseUrl) { mutableStateOf(uiState.customBaseUrl) }
                                OutlinedTextField(
                                    value = localUrl,
                                    onValueChange = {
                                        localUrl = it
                                        viewModel.saveCustomBaseUrl(it)
                                    },
                                    label = { Text(stringResource(R.string.settings_custom_base_url)) },
                                    placeholder = { Text(stringResource(R.string.settings_custom_base_url_hint)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            val activeModel = uiState.selectedModels[type] ?: type.defaultModel
                            val cachedList = uiState.cachedModels[type] ?: emptyList()
                            val isFetching = uiState.isFetchingModels[type] == true
                            val fetchErr = uiState.fetchError[type]

                            DynamicModelSelector(
                                providerType = type,
                                currentModel = activeModel,
                                availableModels = cachedList,
                                isFetching = isFetching,
                                fetchError = fetchErr,
                                onModelSelected = { modelId -> viewModel.selectModel(type, modelId) },
                                onFetchModels = { viewModel.fetchModels(type) }
                            )
                        }
                    } else null
                )
            }
        }
    }
}

@Composable
fun ProviderApiKeyCard(
    providerType: TranslatorType,
    title: String,
    portalUrl: String,
    currentKey: String,
    isDefault: Boolean,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onKeySaved: (String) -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val hasKey = currentKey.isNotBlank() || providerType == TranslatorType.CUSTOM

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDefault) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (isDefault) 2.dp else 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    // Status dot
                    Surface(
                        shape = CircleShape,
                        color = if (hasKey) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.size(10.dp)
                    ) {}
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (isDefault) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_key_active),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (hasKey) stringResource(R.string.settings_key_configured) else stringResource(R.string.settings_key_none),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasKey) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (portalUrl.isNotBlank()) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl))
                                    context.startActivity(intent)
                                }
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = stringResource(R.string.settings_get_key),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleExpand,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (isExpanded) stringResource(R.string.action_collapse) else stringResource(R.string.action_expand),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ApiKeyInputField(
                        label = if (providerType == TranslatorType.CUSTOM) "API Key (Optional)" else "$title API Key",
                        value = currentKey,
                        onValueChange = onKeySaved
                    )

                    extraContent?.invoke()
                }
            }
        }
    }
}

@Composable
fun ApiKeyInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var localValue by remember(value) { mutableStateOf(value) }

    OutlinedTextField(
        value = localValue,
        onValueChange = { localValue = it },
        label = { Text(label) },
        placeholder = { Text(stringResource(R.string.settings_paste_key_hint)) },
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                if (!focusState.isFocused && localValue != value) {
                    onValueChange(localValue.trim())
                }
            },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (localValue.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            localValue = ""
                            onValueChange("")
                        }
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.settings_clear_key), modifier = Modifier.size(18.dp))
                    }
                }
                val icon = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(if (passwordVisible) R.string.settings_hide_key else R.string.settings_show_key),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SettingsDropdownItem(
    label: String,
    icon: ImageVector,
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    optionLabel: (T) -> String
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = optionLabel(selectedOption),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
        }

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                DropdownMenuItem(
                    text = {
                        Text(
                            text = optionLabel(option),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    onClick = {
                        onOptionSelected(option)
                        expanded = false
                    },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else null
                )
            }
        }
    }
}

@Composable
fun LocalAiSettingsSection(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState
) {
    SettingsSection(
        title = stringResource(R.string.settings_local_ai),
        icon = Icons.Default.Memory
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_local_ai_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Text(
                text = stringResource(R.string.settings_local_ai_ram_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            LocalModelCatalog.models.forEach { model ->
                LocalModelCard(
                    model = model,
                    state = uiState.localModelStates[model.id] ?: LocalModelState.NotDownloaded,
                    isSelected = uiState.selectedLocalModelId == model.id,
                    onSelect = { viewModel.selectLocalModel(model.id) },
                    onDownload = { viewModel.downloadLocalModel(model.id) },
                    onDelete = { viewModel.deleteLocalModel(model.id) }
                )
            }

            Text(
                text = stringResource(R.string.settings_local_model_no_model),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun LocalOcrSettingsSection(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState
) {
    SettingsSection(
        title = stringResource(R.string.settings_local_ocr),
        icon = Icons.Default.DocumentScanner
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_local_ocr_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
            ChimahonOcrModel.entries.forEach { model ->
                val state = uiState.ocrModelStates[model] ?: ChimahonOcrModelState.NotDownloaded
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = model.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${localFormatBytes(model.downloadSizeBytes)} • ${model.description}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        when (state) {
                            is ChimahonOcrModelState.NotDownloaded -> {
                                OutlinedButton(
                                    onClick = { viewModel.downloadOcrModel(model) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.settings_local_model_download))
                                }
                            }
                            is ChimahonOcrModelState.Downloading -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LinearProgressIndicator(
                                        progress = { state.progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.settings_local_model_downloaded_bytes,
                                            localFormatBytes(state.downloadedBytes),
                                            localFormatBytes(state.totalBytes)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            is ChimahonOcrModelState.Downloaded -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF2E7D32),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.settings_local_model_ready),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF2E7D32)
                                        )
                                    }
                                    TextButton(onClick = { viewModel.deleteOcrModel(model) }) {
                                        Text(
                                            text = stringResource(R.string.settings_local_model_delete),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            is ChimahonOcrModelState.Failed -> {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedButton(
                                    onClick = { viewModel.downloadOcrModel(model) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.settings_local_model_retry))
                                }
                            }
                        }
                    }
                }
            }
            Text(
                text = stringResource(R.string.settings_local_ocr_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun LocalModelCard(
    model: LocalModelInfo,
    state: LocalModelState,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (isSelected) 2.dp else 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSelect),
                verticalAlignment = Alignment.Top
            ) {
                RadioButton(
                    selected = isSelected,
                    onClick = onSelect
                )
                Spacer(modifier = Modifier.width(4.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (model.recommended) {
                            LocalModelBadge(
                                text = stringResource(R.string.settings_local_model_recommended),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (model.uncensored) {
                            LocalModelBadge(
                                text = stringResource(R.string.settings_local_model_uncensored),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (isSelected) {
                            LocalModelBadge(
                                text = stringResource(R.string.settings_local_model_selected),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                    Text(
                        text = stringResource(
                            R.string.settings_local_model_size,
                            localFormatBytes(model.sizeBytes),
                            model.minRamGb
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = model.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (state) {
                is LocalModelState.NotDownloaded -> {
                    OutlinedButton(
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_local_model_download))
                    }
                }

                is LocalModelState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_local_model_downloaded_bytes,
                                localFormatBytes(state.downloadedBytes),
                                localFormatBytes(state.totalBytes)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is LocalModelState.Downloaded -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.settings_local_model_ready),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF2E7D32)
                            )
                        }
                        TextButton(onClick = onDelete) {
                            Text(
                                text = stringResource(R.string.settings_local_model_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                is LocalModelState.Failed -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(
                        onClick = onDownload,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.settings_local_model_retry))
                    }
                }
            }
        }
    }
}

@Composable
fun LocalModelBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

fun localFormatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(
        java.util.Locale.US,
        "%.1f GB",
        bytes / (1024.0 * 1024.0 * 1024.0)
    )
    bytes >= 1024L * 1024L -> String.format(
        java.util.Locale.US,
        "%.0f MB",
        bytes / (1024.0 * 1024.0)
    )
    else -> "${bytes / 1024L} KB"
}

@Composable
fun AboutAppSection() {
    val context = LocalContext.current
    SettingsSection(
        title = stringResource(R.string.settings_about),
        icon = Icons.Default.Info
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.settings_version, com.yuu18id.mangatranslator.BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.settings_developed_by, "Yuu18id"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            Surface(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Yuu18id/manga-image-translator-android"))
                    context.startActivity(intent)
                },
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "GitHub Repository",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CustomSystemPromptSection(
    viewModel: SettingsViewModel,
    uiState: SettingsUiState
) {
    val isCustomActive = uiState.config.translator.useCustomSystemPrompt
    val currentSavedPrompt = uiState.config.translator.systemPrompt

    var localCustomText by remember(isCustomActive) {
        mutableStateOf(
            if (currentSavedPrompt.isNotBlank()) {
                currentSavedPrompt
            } else if (isCustomActive) {
                LlmPromptConfig.getDefaultTemplate()
            } else {
                ""
            }
        )
    }

    SettingsSection(
        title = stringResource(R.string.settings_prompt_section_title),
        icon = Icons.Default.Psychology
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row with Title, Subtitle, and Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_prompt_switch_label),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            if (isCustomActive) R.string.settings_prompt_switch_active_desc
                            else R.string.settings_prompt_switch_inactive_desc
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = isCustomActive,
                    onCheckedChange = { isChecked ->
                        viewModel.setUseCustomSystemPrompt(isChecked)
                        if (isChecked && currentSavedPrompt.isBlank()) {
                            val template = LlmPromptConfig.getDefaultTemplate()
                            localCustomText = template
                            viewModel.updateCustomSystemPrompt(template)
                        }
                    }
                )
            }

            // Custom Prompt Editor (Smoothly expands when Switch is ON)
            AnimatedVisibility(
                visible = isCustomActive,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.padding(bottom = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )

                    OutlinedTextField(
                        value = localCustomText,
                        onValueChange = {
                            localCustomText = it
                            viewModel.updateCustomSystemPrompt(it)
                        },
                        label = { Text(stringResource(R.string.settings_prompt_input_label)) },
                        placeholder = { Text(stringResource(R.string.settings_prompt_input_placeholder)) },
                        minLines = 4,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.settings_prompt_placeholder_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = {
                                val template = LlmPromptConfig.getDefaultTemplate()
                                localCustomText = template
                                viewModel.updateCustomSystemPrompt(template)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.settings_prompt_load_template),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}
