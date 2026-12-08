package com.example.clipboard

import android.content.ClipboardManager
import android.content.Context
import com.example.prediction.ClipboardDao
import com.example.prediction.ClipboardItemEntity
import com.example.prediction.NuhPredictionDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pure in-memory helper for managing bounded, pin-aware local clipboard history.
 * Used both for fast unit testing and consistent normalization rules.
 */
class ClipboardHistoryBuffer(
  private val maxUnpinnedItems: Int = DEFAULT_MAX_UNPINNED,
) {
  private val items = mutableListOf<ClipboardItemEntity>()
  private var nextLocalId = 1L

  fun addOrUpdate(rawText: String, nowMs: Long = System.currentTimeMillis()): List<ClipboardItemEntity> {
    val clean = normalizeClipText(rawText) ?: return snapshot()
    val existingIndex = items.indexOfFirst { it.content == clean }
    if (existingIndex >= 0) {
      val existing = items[existingIndex]
      items[existingIndex] = existing.copy(timestampMs = nowMs)
    } else {
      items.add(
        ClipboardItemEntity(
          id = nextLocalId++,
          content = clean,
          timestampMs = nowMs,
          isPinned = false,
        ),
      )
    }
    trimUnpinnedInternal()
    return snapshot()
  }

  fun togglePin(id: Long): List<ClipboardItemEntity> {
    val idx = items.indexOfFirst { it.id == id }
    if (idx >= 0) {
      val target = items[idx]
      items[idx] = target.copy(isPinned = !target.isPinned)
      trimUnpinnedInternal()
    }
    return snapshot()
  }

  fun delete(id: Long): List<ClipboardItemEntity> {
    items.removeAll { it.id == id }
    return snapshot()
  }

  fun clearUnpinned(): List<ClipboardItemEntity> {
    items.removeAll { !it.isPinned }
    return snapshot()
  }

  fun snapshot(): List<ClipboardItemEntity> =
    items.sortedWith(compareByDescending<ClipboardItemEntity> { it.isPinned }.thenByDescending { it.timestampMs })

  private fun trimUnpinnedInternal() {
    val unpinnedIdsToKeep = items
      .filter { !it.isPinned }
      .sortedByDescending { it.timestampMs }
      .take(maxUnpinnedItems)
      .map { it.id }
      .toSet()
    items.removeAll { !it.isPinned && it.id !in unpinnedIdsToKeep }
  }

  companion object {
    const val DEFAULT_MAX_UNPINNED = 10
    const val MAX_CLIP_LENGTH = 2000

    fun normalizeClipText(raw: String): String? {
      if (raw.isBlank()) return null
      val trimmed = raw.trim('\u0000')
      if (trimmed.isBlank()) return null
      return if (trimmed.length > MAX_CLIP_LENGTH) trimmed.take(MAX_CLIP_LENGTH) else trimmed
    }
  }
}

class ClipboardRepository private constructor(
  appContext: Context,
  private val dao: ClipboardDao,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val systemClipboard =
    appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

  private val _recentClips = MutableStateFlow<List<ClipboardItemEntity>>(emptyList())
  val recentClips: StateFlow<List<ClipboardItemEntity>> = _recentClips.asStateFlow()

  private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
    syncFromSystemClipboard(appContext)
  }

  init {
    scope.launch {
      dao.observeRecentClips(MAX_DISPLAY_CLIPS).collect { list ->
        _recentClips.value = list
      }
    }
    runCatching {
      systemClipboard?.addPrimaryClipChangedListener(clipListener)
    }
    syncFromSystemClipboard(appContext)
  }

  fun observeRecentClips(): Flow<List<ClipboardItemEntity>> =
    dao.observeRecentClips(MAX_DISPLAY_CLIPS)

  fun syncFromSystemClipboard(context: Context) {
    val cm = (context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
      ?: systemClipboard
      ?: return
    val text = runCatching {
      if (!cm.hasPrimaryClip()) return@runCatching null
      val clip = cm.primaryClip ?: return@runCatching null
      if (clip.itemCount <= 0) return@runCatching null
      clip.getItemAt(0).coerceToText(context)?.toString()
    }.getOrNull() ?: return

    val normalized = ClipboardHistoryBuffer.normalizeClipText(text) ?: return
    val newestUnpinned = _recentClips.value.firstOrNull { !it.isPinned }
    if (newestUnpinned?.content == normalized) return
    recordCopiedText(normalized)
  }

  fun recordCopiedText(rawText: String) {
    val normalized = ClipboardHistoryBuffer.normalizeClipText(rawText) ?: return
    val now = System.currentTimeMillis()
    scope.launch {
      val existing = dao.findByContent(normalized)
      if (existing != null) {
        dao.updateClipTimestamp(existing.id, now)
      } else {
        dao.insertClip(
          ClipboardItemEntity(
            content = normalized,
            timestampMs = now,
            isPinned = false,
          ),
        )
      }
      dao.trimUnpinned(MAX_UNPINNED_CLIPS)
    }
  }

  fun togglePin(item: ClipboardItemEntity) {
    scope.launch {
      dao.setPinned(item.id, !item.isPinned)
    }
  }

  fun deleteClip(id: Long) {
    scope.launch {
      dao.deleteClip(id)
    }
  }

  fun clearUnpinned() {
    scope.launch {
      dao.clearUnpinned()
    }
  }

  companion object {
    private const val MAX_UNPINNED_CLIPS = 10
    private const val MAX_DISPLAY_CLIPS = 15

    @Volatile
    private var instance: ClipboardRepository? = null

    fun getInstance(context: Context): ClipboardRepository {
      return instance ?: synchronized(this) {
        instance ?: ClipboardRepository(
          appContext = context.applicationContext,
          dao = NuhPredictionDatabase.getInstance(context).clipboardDao(),
        ).also { instance = it }
      }
    }
  }
}
