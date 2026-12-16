package com.ainotes.app

import android.app.Application
import com.ainotes.app.data.ai.AiAssistantService
import com.ainotes.app.data.local.AiSettingsStore
import com.ainotes.app.data.local.NotesDatabase
import com.ainotes.app.data.repository.NoteRepository

class AiNotesApplication : Application() {

    val database by lazy { NotesDatabase.getInstance(this) }
    val noteRepository by lazy { NoteRepository(database.noteDao()) }
    val aiSettingsStore by lazy { AiSettingsStore(this) }
    val aiAssistantService by lazy { AiAssistantService(aiSettingsStore) }
}
