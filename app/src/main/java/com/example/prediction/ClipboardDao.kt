package com.example.prediction

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {

  @Query(
    """
    SELECT * FROM clipboard_items
    ORDER BY isPinned DESC, timestampMs DESC
    LIMIT :limit
    """,
  )
  fun observeRecentClips(limit: Int = 15): Flow<List<ClipboardItemEntity>>

  @Query(
    """
    SELECT * FROM clipboard_items
    ORDER BY isPinned DESC, timestampMs DESC
    LIMIT :limit
    """,
  )
  suspend fun getRecentClips(limit: Int = 15): List<ClipboardItemEntity>

  @Query("SELECT * FROM clipboard_items WHERE content = :content LIMIT 1")
  suspend fun findByContent(content: String): ClipboardItemEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertClip(item: ClipboardItemEntity)

  @Query("UPDATE clipboard_items SET timestampMs = :timestampMs WHERE id = :id")
  suspend fun updateClipTimestamp(id: Long, timestampMs: Long)

  @Query("UPDATE clipboard_items SET isPinned = :pinned WHERE id = :id")
  suspend fun setPinned(id: Long, pinned: Boolean)

  @Query("DELETE FROM clipboard_items WHERE id = :id")
  suspend fun deleteClip(id: Long)

  @Query(
    """
    DELETE FROM clipboard_items
    WHERE isPinned = 0 AND id NOT IN (
      SELECT id FROM clipboard_items
      WHERE isPinned = 0
      ORDER BY timestampMs DESC
      LIMIT :keepLimit
    )
    """,
  )
  suspend fun trimUnpinned(keepLimit: Int = 10)

  @Query("DELETE FROM clipboard_items WHERE isPinned = 0")
  suspend fun clearUnpinned()
}
