package com.ainotes.app.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ainotes.app.data.ai.AiAssistantService
import com.ainotes.app.data.ai.ImageEncoder
import com.ainotes.app.data.local.AiConfig
import com.ainotes.app.data.local.AiSettingsStore
import com.ainotes.app.data.local.NoteEntity
import com.ainotes.app.data.repository.NoteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val noteId: Long? = null,
    val title: String = "",
    val content: String = "",
    val category: String = "",
    val isPinned: Boolean = false,
    val isLoading: Boolean = false,
    val isAiBusy: Boolean = false,
    val aiPreviewTitle: String = "",
    val aiPreviewContent: String? = null,
    val aiPreviewCanReplace: Boolean = false,
    val statusMessage: String? = null
)

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String
)

data class AiAssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val input: String = "",
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

class NotesViewModel(
    private val repository: NoteRepository,
    private val aiService: AiAssistantService,
    private val settingsStore: AiSettingsStore
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val notes: StateFlow<List<NoteEntity>> = _searchQuery
        .flatMapLatest { query -> repository.observeNotes(query) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val _aiState = MutableStateFlow(AiAssistantUiState())
    val aiState: StateFlow<AiAssistantUiState> = _aiState.asStateFlow()

    private val _aiConfig = MutableStateFlow(settingsStore.loadConfig())
    val aiConfig: StateFlow<AiConfig> = _aiConfig.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            repository.togglePin(note)
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }

    fun loadNoteForEditor(noteId: Long?) {
        if (noteId == null || noteId <= 0L) {
            _editorState.value = EditorUiState()
            return
        }

        viewModelScope.launch {
            _editorState.update { it.copy(isLoading = true, statusMessage = null) }
            val note = repository.getNoteById(noteId)
            if (note != null) {
                _editorState.value = EditorUiState(
                    noteId = note.id,
                    title = note.title,
                    content = note.content,
                    category = note.category,
                    isPinned = note.isPinned
                )
            } else {
                _editorState.value = EditorUiState(statusMessage = "未找到该笔记")
            }
        }
    }

    fun updateEditorTitle(value: String) {
        _editorState.update { it.copy(title = value) }
    }

    fun updateEditorContent(value: String) {
        _editorState.update { it.copy(content = value) }
    }

    fun updateEditorCategory(value: String) {
        _editorState.update { it.copy(category = value) }
    }

    fun toggleEditorPin() {
        _editorState.update { it.copy(isPinned = !it.isPinned) }
    }

    fun saveCurrentNote(onSaved: () -> Unit = {}) {
        val state = _editorState.value
        if (state.title.isBlank() && state.content.isBlank()) {
            _editorState.update { it.copy(statusMessage = "标题和内容不能同时为空") }
            return
        }

        viewModelScope.launch {
            val savedId = repository.saveNote(
                id = state.noteId,
                title = state.title,
                content = state.content,
                category = state.category,
                isPinned = state.isPinned
            )
            _editorState.update { it.copy(noteId = savedId, statusMessage = "已保存") }
            onSaved()
        }
    }

    fun deleteCurrentNote(onDeleted: () -> Unit) {
        val noteId = _editorState.value.noteId ?: return
        viewModelScope.launch {
            repository.deleteNoteById(noteId)
            onDeleted()
        }
    }

    fun extractKeyPointsForEditor() {
        val state = _editorState.value
        if (state.content.isBlank()) {
            _editorState.update { it.copy(statusMessage = "请先输入笔记内容") }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isAiBusy = true, statusMessage = null) }
            val tempNote = NoteEntity(
                id = state.noteId ?: 0L,
                title = state.title,
                content = state.content,
                category = state.category
            )
            val result = aiService.extractKeyPoints(listOf(tempNote))
            result.fold(
                onSuccess = { summary ->
                    _editorState.update {
                        it.copy(
                            isAiBusy = false,
                            aiPreviewTitle = "AI 要点提取结果",
                            aiPreviewContent = summary,
                            aiPreviewCanReplace = false
                        )
                    }
                },
                onFailure = { error ->
                    _editorState.update {
                        it.copy(isAiBusy = false, statusMessage = error.message)
                    }
                }
            )
        }
    }

    fun organizeCurrentNoteWithAi() {
        val state = _editorState.value
        if (state.content.isBlank()) {
            _editorState.update { it.copy(statusMessage = "请先输入笔记内容") }
            return
        }
        viewModelScope.launch {
            _editorState.update { it.copy(isAiBusy = true, statusMessage = null) }
            val result = aiService.organizeNote(state.title, state.content)
            result.fold(
                onSuccess = { organized ->
                    _editorState.update {
                        it.copy(
                            isAiBusy = false,
                            aiPreviewTitle = "AI 笔记整理结果",
                            aiPreviewContent = organized,
                            aiPreviewCanReplace = true
                        )
                    }
                },
                onFailure = { error ->
                    _editorState.update {
                        it.copy(isAiBusy = false, statusMessage = error.message)
                    }
                }
            )
        }
    }

    fun recognizeHandwriting(context: Context, imageUri: Uri) {
        viewModelScope.launch {
            _editorState.update { it.copy(isAiBusy = true, statusMessage = null) }
            val encodeResult = ImageEncoder.encodeUriToJpegBase64(context, imageUri)
            val base64 = encodeResult.getOrElse { error ->
                _editorState.update {
                    it.copy(isAiBusy = false, statusMessage = error.message)
                }
                return@launch
            }

            val aiResult = aiService.recognizeHandwritingFromImage(base64)
            aiResult.fold(
                onSuccess = { recognizedText ->
                    _editorState.update {
                        it.copy(
                            isAiBusy = false,
                            aiPreviewTitle = "AI 手写笔记识别结果",
                            aiPreviewContent = recognizedText,
                            aiPreviewCanReplace = true
                        )
                    }
                },
                onFailure = { error ->
                    _editorState.update {
                        it.copy(isAiBusy = false, statusMessage = error.message)
                    }
                }
            )
        }
    }

    fun recognizeHandwritingBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _editorState.update { it.copy(isAiBusy = true, statusMessage = null) }
            val encodeResult = ImageEncoder.encodeBitmapToJpegBase64(bitmap)
            val base64 = encodeResult.getOrElse { error ->
                _editorState.update {
                    it.copy(isAiBusy = false, statusMessage = error.message)
                }
                return@launch
            }

            val aiResult = aiService.recognizeHandwritingFromImage(base64)
            aiResult.fold(
                onSuccess = { recognizedText ->
                    _editorState.update {
                        it.copy(
                            isAiBusy = false,
                            aiPreviewTitle = "AI 手写笔记识别结果",
                            aiPreviewContent = recognizedText,
                            aiPreviewCanReplace = true
                        )
                    }
                },
                onFailure = { error ->
                    _editorState.update {
                        it.copy(isAiBusy = false, statusMessage = error.message)
                    }
                }
            )
        }
    }

    fun applyAiPreviewReplace() {
        val preview = _editorState.value.aiPreviewContent ?: return
        _editorState.update {
            it.copy(
                content = preview,
                aiPreviewContent = null,
                statusMessage = "已替换当前正文，记得点击保存"
            )
        }
    }

    fun appendAiPreviewToNote() {
        val preview = _editorState.value.aiPreviewContent ?: return
        _editorState.update { state ->
            val separator = if (state.content.isBlank()) "" else "\n\n---\n\n"
            state.copy(
                content = state.content + separator + preview,
                aiPreviewContent = null,
                statusMessage = "已追加到当前笔记，记得点击保存"
            )
        }
    }

    fun saveAiTextAsNewNote(title: String, content: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveNote(
                id = null,
                title = title,
                content = content,
                category = "AI 整理",
                isPinned = false
            )
            _editorState.update {
                it.copy(aiPreviewContent = null, statusMessage = "已存为新笔记")
            }
            _aiState.update { it.copy(statusMessage = "已保存为新笔记") }
            onSaved()
        }
    }

    fun dismissAiPreview() {
        _editorState.update { it.copy(aiPreviewContent = null) }
    }

    fun clearEditorStatus() {
        _editorState.update { it.copy(statusMessage = null) }
    }

    fun updateAiInput(value: String) {
        _aiState.update { it.copy(input = value) }
    }

    fun askAiFromNotes(questionOverride: String? = null) {
        val question = (questionOverride ?: _aiState.value.input).trim()
        if (question.isEmpty() || _aiState.value.isBusy) return

        val userMsg = ChatMessage(isUser = true, text = question)
        _aiState.update {
            it.copy(
                messages = it.messages + userMsg,
                input = if (questionOverride == null) "" else it.input,
                isBusy = true,
                statusMessage = null
            )
        }

        viewModelScope.launch {
            val allNotes = repository.getAllNotes()
            val relevantNotes = repository.selectRelevantNotes(allNotes, question)
            val result = aiService.answerQuestionFromNotes(question, relevantNotes)
            result.fold(
                onSuccess = { answer ->
                    val aiMsg = ChatMessage(isUser = false, text = answer)
                    _aiState.update {
                        it.copy(messages = it.messages + aiMsg, isBusy = false)
                    }
                },
                onFailure = { error ->
                    _aiState.update {
                        it.copy(isBusy = false, statusMessage = error.message)
                    }
                }
            )
        }
    }

    fun extractAllNotesKeyPoints() {
        if (_aiState.value.isBusy) return
        val userMsg = ChatMessage(isUser = true, text = "提取全部笔记的核心要点与待办")
        _aiState.update {
            it.copy(
                messages = it.messages + userMsg,
                isBusy = true,
                statusMessage = null
            )
        }

        viewModelScope.launch {
            val allNotes = repository.getAllNotes()
            val selected = repository.selectRelevantNotes(allNotes, "")
            val result = aiService.extractKeyPoints(selected)
            result.fold(
                onSuccess = { summary ->
                    val aiMsg = ChatMessage(isUser = false, text = summary)
                    _aiState.update {
                        it.copy(messages = it.messages + aiMsg, isBusy = false)
                    }
                },
                onFailure = { error ->
                    _aiState.update {
                        it.copy(isBusy = false, statusMessage = error.message)
                    }
                }
            )
        }
    }

    fun clearAiStatus() {
        _aiState.update { it.copy(statusMessage = null) }
    }

    fun saveAiConfig(baseUrl: String, apiKey: String, model: String) {
        val config = AiConfig(
            baseUrl = baseUrl.ifBlank { AiConfig.DEFAULT_BASE_URL },
            apiKey = apiKey,
            model = model.ifBlank { AiConfig.DEFAULT_MODEL }
        )
        settingsStore.saveConfig(config)
        _aiConfig.value = settingsStore.loadConfig()
    }

    class Factory(
        private val repository: NoteRepository,
        private val aiService: AiAssistantService,
        private val settingsStore: AiSettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NotesViewModel(repository, aiService, settingsStore) as T
        }
    }
}
