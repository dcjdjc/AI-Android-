package com.ainotes.app.data.repository

import com.ainotes.app.data.local.NoteDao
import com.ainotes.app.data.local.NoteEntity
import kotlinx.coroutines.flow.Flow

class NoteRepository(private val noteDao: NoteDao) {

    fun observeNotes(query: String): Flow<List<NoteEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            noteDao.observeAllNotes()
        } else {
            noteDao.searchNotes(trimmed)
        }
    }

    suspend fun getAllNotes(): List<NoteEntity> = noteDao.getAllNotesSnapshot()

    suspend fun getNoteById(id: Long): NoteEntity? = noteDao.getNoteById(id)

    suspend fun saveNote(
        id: Long?,
        title: String,
        content: String,
        category: String,
        isPinned: Boolean
    ): Long {
        val now = System.currentTimeMillis()
        return if (id == null || id <= 0L) {
            noteDao.insertNote(
                NoteEntity(
                    title = title,
                    content = content,
                    category = category.trim(),
                    isPinned = isPinned,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = noteDao.getNoteById(id)
            val entity = NoteEntity(
                id = id,
                title = title,
                content = content,
                category = category.trim(),
                isPinned = isPinned,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            noteDao.updateNote(entity)
            id
        }
    }

    suspend fun togglePin(note: NoteEntity) {
        noteDao.updateNote(
            note.copy(
                isPinned = !note.isPinned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNote(note: NoteEntity) {
        noteDao.deleteNote(note)
    }

    suspend fun deleteNoteById(id: Long) {
        noteDao.deleteNoteById(id)
    }

    /**
     * Ranks notes by keyword overlap with the user's question so the AI assistant
     * receives the most relevant notes first while respecting a generous context budget.
     */
    fun selectRelevantNotes(
        notes: List<NoteEntity>,
        query: String,
        maxTotalChars: Int = 28_000
    ): List<NoteEntity> {
        if (notes.isEmpty()) return emptyList()

        val tokens = query
            .lowercase()
            .split(Regex("[\\s,，。！？；：、/]+"))
            .filter { it.length >= 2 }
            .distinct()

        val ranked = if (tokens.isEmpty()) {
            notes
        } else {
            notes.sortedByDescending { note ->
                val haystack = "${note.title}\n${note.category}\n${note.content}".lowercase()
                var score = 0
                for (token in tokens) {
                    if (note.title.lowercase().contains(token)) score += 5
                    if (note.category.lowercase().contains(token)) score += 3
                    if (haystack.contains(token)) score += 2
                }
                if (note.isPinned) score += 1
                score
            }
        }

        val selected = mutableListOf<NoteEntity>()
        var usedChars = 0
        for (note in ranked) {
            val noteLength = note.title.length + note.content.length + 64
            if (selected.isNotEmpty() && usedChars + noteLength > maxTotalChars) {
                break
            }
            selected.add(note)
            usedChars += noteLength
        }
        return selected
    }
}
