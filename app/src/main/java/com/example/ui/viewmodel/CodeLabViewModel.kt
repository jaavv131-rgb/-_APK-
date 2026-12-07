package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CodeFileEntity
import com.example.data.local.CodeProjectEntity
import com.example.domain.model.CodeLanguage
import com.example.repository.CodeLabRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CodeLabViewModel(
    private val repository: CodeLabRepository
) : ViewModel() {

    val projects: StateFlow<List<CodeProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedProjectId = MutableStateFlow<Long?>(null)
    val selectedProjectId: StateFlow<Long?> = _selectedProjectId.asStateFlow()

    val files: StateFlow<List<CodeFileEntity>> = selectedProjectId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else repository.filesForProject(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedFileId = MutableStateFlow<Long?>(null)
    val selectedFileId: StateFlow<Long?> = _selectedFileId.asStateFlow()

    private val _editorText = MutableStateFlow("")
    val editorText: StateFlow<String> = _editorText.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureStarterProject()
        }
    }

    fun ensureSelection(projectList: List<CodeProjectEntity>, fileList: List<CodeFileEntity>) {
        if (_selectedProjectId.value == null && projectList.isNotEmpty()) {
            _selectedProjectId.value = projectList.first().id
        }
        if ((_selectedFileId.value == null || fileList.none { it.id == _selectedFileId.value }) && fileList.isNotEmpty()) {
            selectFile(fileList.first())
        }
    }

    fun selectProject(projectId: Long) {
        _selectedProjectId.value = projectId
        _selectedFileId.value = null
    }

    fun selectFile(file: CodeFileEntity) {
        _selectedFileId.value = file.id
        _editorText.value = file.content
    }

    fun updateEditorText(newText: String) {
        _editorText.value = newText
    }

    fun saveCurrentFile(file: CodeFileEntity) {
        viewModelScope.launch {
            repository.saveFile(file, _editorText.value)
            _statusMessage.value = "تم حفظ ${file.fileName}"
        }
    }

    fun createProject(name: String, description: String) {
        viewModelScope.launch {
            val id = repository.createProject(name, description)
            _selectedProjectId.value = id
            _statusMessage.value = "تم إنشاء المشروع"
        }
    }

    fun createFile(fileName: String, language: CodeLanguage, initialContent: String = "") {
        val projectId = _selectedProjectId.value ?: return
        viewModelScope.launch {
            val id = repository.createFile(projectId, fileName, language, initialContent)
            _selectedFileId.value = id
            _editorText.value = initialContent
            _statusMessage.value = "تم إنشاء الملف"
        }
    }

    fun importFile(fileName: String, content: String) {
        val projectId = _selectedProjectId.value ?: return
        val ext = fileName.substringAfterLast('.', "txt")
        val lang = CodeLanguage.fromExtension(ext)
        viewModelScope.launch {
            val id = repository.createFile(projectId, fileName, lang, content)
            _selectedFileId.value = id
            _editorText.value = content
            _statusMessage.value = "تم استيراد $fileName"
        }
    }

    fun deleteFile(fileId: Long) {
        viewModelScope.launch {
            repository.deleteFile(fileId)
            if (_selectedFileId.value == fileId) {
                _selectedFileId.value = null
                _editorText.value = ""
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}
