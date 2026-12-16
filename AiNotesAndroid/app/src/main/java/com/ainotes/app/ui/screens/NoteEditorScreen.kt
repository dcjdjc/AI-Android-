package com.ainotes.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ainotes.app.ui.viewmodel.NotesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long?,
    viewModel: NotesViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.editorState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(noteId) {
        viewModel.loadNoteForEditor(noteId)
    }

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearEditorStatus()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (state.noteId == null) "新建笔记" else "编辑笔记") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::toggleEditorPin) {
                        Icon(
                            imageVector = if (state.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "置顶"
                        )
                    }
                    if (state.noteId != null) {
                        IconButton(onClick = { viewModel.deleteCurrentNote(onBack) }) {
                            Icon(Icons.Default.Delete, contentDescription = "删除")
                        }
                    }
                    IconButton(onClick = { viewModel.saveCurrentNote(onBack) }) {
                        Icon(Icons.Default.Check, contentDescription = "保存")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::updateEditorTitle,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("标题") },
                singleLine = true
            )

            OutlinedTextField(
                value = state.category,
                onValueChange = viewModel::updateEditorCategory,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("分类 / 标签（可选）") },
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = viewModel::extractKeyPointsForEditor,
                    enabled = !state.isAiBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Summarize, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("提取要点")
                }

                Button(
                    onClick = viewModel::organizeCurrentNoteWithAi,
                    enabled = !state.isAiBusy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI 整理")
                }
            }

            if (state.isAiBusy) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.height(20.dp).width(20.dp))
                    Text("AI 正在处理笔记内容…", style = MaterialTheme.typography.bodySmall)
                }
            }

            // Unconstrained multi-line editor: no maxLength or line cap
            OutlinedTextField(
                value = state.content,
                onValueChange = viewModel::updateEditorContent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 340.dp),
                label = { Text("正文（无篇幅与字数限制）") },
                singleLine = false
            )

            Text(
                text = "当前字数：${state.content.length} 字（无限制）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }
    }

    val previewText = state.aiPreviewContent
    if (previewText != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissAiPreview,
            title = { Text(state.aiPreviewTitle) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(previewText, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                if (state.aiPreviewCanReplace) {
                    TextButton(onClick = viewModel::applyAiPreviewReplace) {
                        Text("替换正文")
                    }
                } else {
                    TextButton(
                        onClick = {
                            val newTitle = "${state.title.ifBlank { "笔记" }} - 要点总结"
                            viewModel.saveAiTextAsNewNote(newTitle, previewText)
                        }
                    ) {
                        Text("存为新笔记")
                    }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = viewModel::appendAiPreviewToNote) {
                        Text("追加到末尾")
                    }
                    TextButton(onClick = viewModel::dismissAiPreview) {
                        Text("关闭")
                    }
                }
            }
        )
    }
}
