package com.ainotes.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local note entity stored in SQLite via Room.
 * Uses unconstrained TEXT columns so notes have no length limit and no count limit.
 */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String = "",
    val content: String = "",
    val category: String = "",
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
