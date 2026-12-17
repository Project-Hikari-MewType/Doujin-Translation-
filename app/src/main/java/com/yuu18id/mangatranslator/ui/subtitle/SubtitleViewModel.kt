package com.yuu18id.mangatranslator.ui.subtitle

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yuu18id.mangatranslator.data.storage.TextFileStore
import com.yuu18id.mangatranslator.domain.model.Language
import com.yuu18id.mangatranslator.domain.model.TranslatorType
import com.yuu18id.mangatranslator.domain.repository.SettingsRepository
import com.yuu18id.mangatranslator.domain.subtitle.describeForUser
import com.yuu18id.mangatranslator.domain.usecase.TranslateSubtitleUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SubtitleUiState(
    val fileName: String = "",
    val sourceText: String = "",
    val translatedText: String = "",
    val editorText: String = "",
    val hasFile: Boolean = false,
    val isTranslating: Boolean = false,
    val progress: Float = 0f,
    val stageMessage: String = "",
    val error: String? = null,
    val savedName: String? = null,
    val cueCount: Int = 0,
    val sourceLang: Language? = Language.JPN,
    val targetLang: Language = Language.IND,
    val translatorType: TranslatorType = TranslatorType.NONE
) {
    val hasTranslation: Boolean get() = translatedText.isNotBlank()
}

@HiltViewModel
class SubtitleViewModel @Inject constructor(
    private val useCase: TranslateSubtitleUseCase,
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubtitleUiState())
    val uiState: StateFlow<SubtitleUiState> = _uiState.asStateFlow()

    private companion object {
        const val TAG = "MangaTranslator"
    }

    init {
        viewModelScope.launch {
            val config = settingsRepository.getTranslationConfig().first()
            _uiState.update {
                it.copy(
                    sourceLang = config.translator.sourceLang ?: Language.JPN,
                    targetLang = config.translator.targetLang,
                    translatorType = config.translator.translatorType
                )
            }
        }
    }

    fun setSourceLang(lang: Language?) {
        _uiState.update { it.copy(sourceLang = lang) }
    }

    fun setTargetLang(lang: Language) {
        _uiState.update { it.copy(targetLang = lang) }
    }

    fun setTranslatorType(type: TranslatorType) {
        _uiState.update { it.copy(translatorType = type) }
    }

    fun open(uri: Uri) {
        viewModelScope.launch {
            try {
                val name = TextFileStore.displayName(context, uri) ?: "subtitle.txt"
                val text = withContext(Dispatchers.IO) { TextFileStore.read(context, uri) }
                val cueCount = useCase.extractCues(text).size
                _uiState.update {
                    it.copy(
                        fileName = name,
                        sourceText = text,
                        translatedText = "",
                        editorText = text,
                        hasFile = true,
                        cueCount = cueCount,
                        savedName = null,
                        error = null,
                        stageMessage = "$cueCount baris teks siap diterjemahkan"
                    )
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Gagal membuka subtitle", t)
                _uiState.update {
                    it.copy(error = "Gagal membuka subtitle: ${t.describeForUser()}")
                }
            }
        }
    }

    fun edit(text: String) {
        _uiState.update { it.copy(editorText = text) }
    }

    fun resetToOriginal() {
        _uiState.update {
            it.copy(editorText = it.sourceText, translatedText = "", stageMessage = "")
        }
    }

    fun translate() {
        val current = _uiState.value
        if (!current.hasFile) return
        if (current.editorText.isBlank()) {
            _uiState.update { it.copy(error = "Tidak ada teks subtitle untuk diterjemahkan") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isTranslating = true, error = null, progress = 0f, stageMessage = "Menyiapkan...")
            }
            try {
                val config = settingsRepository.getTranslationConfig().first().let { saved ->
                    saved.copy(
                        translator = saved.translator.copy(
                            sourceLang = current.sourceLang,
                            targetLang = current.targetLang,
                            translatorType = current.translatorType
                        )
                    )
                }
                val result = useCase.translate(
                    source = current.editorText,
                    config = config.translator,
                    onProgress = { progress, message ->
                        _uiState.update { it.copy(progress = progress, stageMessage = message) }
                    }
                )
                _uiState.update {
                    it.copy(
                        translatedText = result,
                        editorText = result,
                        isTranslating = false,
                        progress = 1f
                    )
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Gagal menerjemahkan subtitle", t)
                _uiState.update {
                    it.copy(
                        isTranslating = false,
                        error = t.describeForUser()
                    )
                }
            }
        }
    }

    fun export(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = _uiState.value.editorText
                val name = TextFileStore.displayName(context, uri)
                    ?: _uiState.value.fileName.ifBlank { "subtitle.txt" }
                withContext(Dispatchers.IO) { TextFileStore.write(context, uri, text) }
                _uiState.update { it.copy(savedName = name) }
            } catch (t: Throwable) {
                Log.e(TAG, "Gagal menyimpan subtitle", t)
                _uiState.update {
                    it.copy(error = "Gagal menyimpan subtitle: ${t.describeForUser()}")
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun clearSavedNotice() {
        _uiState.update { it.copy(savedName = null) }
    }
}
