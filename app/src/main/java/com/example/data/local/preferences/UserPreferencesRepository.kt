package com.example.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ZorvexThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import java.io.IOException

private val Context.zorvexPreferencesDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "zorvex_user_preferences")

data class ZorvexUserPreferences(
  val themeMode: ZorvexThemeMode = ZorvexThemeMode.DARK,
  val notifyLikes: Boolean = true,
  val notifyComments: Boolean = true,
  val notifyFollows: Boolean = true,
  val notifyMessages: Boolean = true,
  val appLanguage: String = "English (US)",
  val verifiedRevealSeenUids: Set<String> = emptySet(),
  val chatWallpapers: Map<String, String> = emptyMap(),
  val mutedConversationIds: Set<String> = emptySet(),
  val inboxThemeId: String = "obsidian_cyan",
  val inboxBubbleStyle: String = "glass",
  val inboxReadReceipts: Boolean = true,
  val inboxShowActiveStatus: Boolean = true,
  val inboxSoundEffects: Boolean = true,
  val claimedTaskIds: Set<String> = emptySet(),
) {
  companion object {
    val supportedLanguages: List<String> =
      listOf("English (US)", "English (UK)", "Español", "Français", "Deutsch", "日本語")
  }
}

interface UserPreferencesRepository {
  fun observePreferences(): Flow<ZorvexUserPreferences>

  suspend fun setThemeMode(mode: ZorvexThemeMode)

  suspend fun setNotificationPreference(
    likes: Boolean? = null,
    comments: Boolean? = null,
    follows: Boolean? = null,
    messages: Boolean? = null,
  )

  suspend fun setAppLanguage(language: String)

  suspend fun markVerifiedRevealSeen(uid: String) {}

  suspend fun setChatWallpaper(convId: String, wallpaperSpec: String) {}

  suspend fun toggleMuteConversation(convId: String, muted: Boolean) {}

  suspend fun setInboxThemeId(themeId: String) {}

  suspend fun setInboxBubbleStyle(styleId: String) {}

  suspend fun updateInboxProSettings(
    readReceipts: Boolean? = null,
    showActiveStatus: Boolean? = null,
    soundEffects: Boolean? = null,
  ) {}

  suspend fun markTaskClaimed(taskId: String) {}
}

class DataStoreUserPreferencesRepository(
  private val context: Context,
) : UserPreferencesRepository {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val NOTIFY_LIKES = booleanPreferencesKey("notify_likes")
    val NOTIFY_COMMENTS = booleanPreferencesKey("notify_comments")
    val NOTIFY_FOLLOWS = booleanPreferencesKey("notify_follows")
    val NOTIFY_MESSAGES = booleanPreferencesKey("notify_messages")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val VERIFIED_REVEAL_SEEN_UIDS = stringSetPreferencesKey("verified_reveal_seen_uids")
    val CHAT_WALLPAPERS_JSON = stringPreferencesKey("chat_wallpapers_json")
    val MUTED_CONVERSATION_IDS = stringSetPreferencesKey("muted_conversation_ids")
    val INBOX_THEME_ID = stringPreferencesKey("inbox_theme_id")
    val INBOX_BUBBLE_STYLE = stringPreferencesKey("inbox_bubble_style")
    val INBOX_READ_RECEIPTS = booleanPreferencesKey("inbox_read_receipts")
    val INBOX_ACTIVE_STATUS = booleanPreferencesKey("inbox_active_status")
    val INBOX_SOUND_EFFECTS = booleanPreferencesKey("inbox_sound_effects")
    val CLAIMED_TASK_IDS = stringSetPreferencesKey("claimed_task_ids")
  }

  override fun observePreferences(): Flow<ZorvexUserPreferences> =
    context.zorvexPreferencesDataStore.data
      .catch { exception ->
        if (exception is IOException) {
          emit(androidx.datastore.preferences.core.emptyPreferences())
        } else {
          throw exception
        }
      }
      .map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val theme =
          ZorvexThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ZorvexThemeMode.DARK
        ZorvexUserPreferences(
          themeMode = theme,
          notifyLikes = prefs[Keys.NOTIFY_LIKES] ?: true,
          notifyComments = prefs[Keys.NOTIFY_COMMENTS] ?: true,
          notifyFollows = prefs[Keys.NOTIFY_FOLLOWS] ?: true,
          notifyMessages = prefs[Keys.NOTIFY_MESSAGES] ?: true,
          appLanguage = prefs[Keys.APP_LANGUAGE] ?: "English (US)",
          verifiedRevealSeenUids = prefs[Keys.VERIFIED_REVEAL_SEEN_UIDS] ?: emptySet(),
          chatWallpapers = decodeWallpaperMap(prefs[Keys.CHAT_WALLPAPERS_JSON]),
          mutedConversationIds = prefs[Keys.MUTED_CONVERSATION_IDS] ?: emptySet(),
          inboxThemeId = prefs[Keys.INBOX_THEME_ID] ?: "obsidian_cyan",
          inboxBubbleStyle = prefs[Keys.INBOX_BUBBLE_STYLE] ?: "glass",
          inboxReadReceipts = prefs[Keys.INBOX_READ_RECEIPTS] ?: true,
          inboxShowActiveStatus = prefs[Keys.INBOX_ACTIVE_STATUS] ?: true,
          inboxSoundEffects = prefs[Keys.INBOX_SOUND_EFFECTS] ?: true,
          claimedTaskIds = prefs[Keys.CLAIMED_TASK_IDS] ?: emptySet(),
        )
      }

  override suspend fun setThemeMode(mode: ZorvexThemeMode) {
    context.zorvexPreferencesDataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
  }

  override suspend fun setNotificationPreference(
    likes: Boolean?,
    comments: Boolean?,
    follows: Boolean?,
    messages: Boolean?,
  ) {
    context.zorvexPreferencesDataStore.edit { prefs ->
      likes?.let { prefs[Keys.NOTIFY_LIKES] = it }
      comments?.let { prefs[Keys.NOTIFY_COMMENTS] = it }
      follows?.let { prefs[Keys.NOTIFY_FOLLOWS] = it }
      messages?.let { prefs[Keys.NOTIFY_MESSAGES] = it }
    }
  }

  override suspend fun setAppLanguage(language: String) {
    val safeLang = language.trim().take(40).ifBlank { "English (US)" }
    context.zorvexPreferencesDataStore.edit { prefs -> prefs[Keys.APP_LANGUAGE] = safeLang }
  }

  override suspend fun markVerifiedRevealSeen(uid: String) {
    if (uid.isBlank()) return
    context.zorvexPreferencesDataStore.edit { prefs ->
      val current = prefs[Keys.VERIFIED_REVEAL_SEEN_UIDS] ?: emptySet()
      prefs[Keys.VERIFIED_REVEAL_SEEN_UIDS] = current + uid
    }
  }

  override suspend fun setChatWallpaper(convId: String, wallpaperSpec: String) {
    if (convId.isBlank()) return
    context.zorvexPreferencesDataStore.edit { prefs ->
      val map = decodeWallpaperMap(prefs[Keys.CHAT_WALLPAPERS_JSON]).toMutableMap()
      if (wallpaperSpec.isBlank()) {
        map.remove(convId)
      } else {
        map[convId] = wallpaperSpec
      }
      prefs[Keys.CHAT_WALLPAPERS_JSON] = encodeWallpaperMap(map)
    }
  }

  override suspend fun toggleMuteConversation(convId: String, muted: Boolean) {
    if (convId.isBlank()) return
    context.zorvexPreferencesDataStore.edit { prefs ->
      val current = prefs[Keys.MUTED_CONVERSATION_IDS] ?: emptySet()
      prefs[Keys.MUTED_CONVERSATION_IDS] = if (muted) current + convId else current - convId
    }
  }

  override suspend fun setInboxThemeId(themeId: String) {
    val safeId = themeId.trim().take(32).ifBlank { "obsidian_cyan" }
    context.zorvexPreferencesDataStore.edit { prefs -> prefs[Keys.INBOX_THEME_ID] = safeId }
  }

  override suspend fun setInboxBubbleStyle(styleId: String) {
    val safeStyle = styleId.trim().take(24).ifBlank { "glass" }
    context.zorvexPreferencesDataStore.edit { prefs -> prefs[Keys.INBOX_BUBBLE_STYLE] = safeStyle }
  }

  override suspend fun updateInboxProSettings(
    readReceipts: Boolean?,
    showActiveStatus: Boolean?,
    soundEffects: Boolean?,
  ) {
    context.zorvexPreferencesDataStore.edit { prefs ->
      readReceipts?.let { prefs[Keys.INBOX_READ_RECEIPTS] = it }
      showActiveStatus?.let { prefs[Keys.INBOX_ACTIVE_STATUS] = it }
      soundEffects?.let { prefs[Keys.INBOX_SOUND_EFFECTS] = it }
    }
  }

  override suspend fun markTaskClaimed(taskId: String) {
    if (taskId.isBlank()) return
    context.zorvexPreferencesDataStore.edit { prefs ->
      val current = prefs[Keys.CLAIMED_TASK_IDS] ?: emptySet()
      prefs[Keys.CLAIMED_TASK_IDS] = current + taskId
    }
  }

  private fun decodeWallpaperMap(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    return runCatching {
      val obj = JSONObject(raw)
      buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val v = obj.optString(k)
          if (k.isNotBlank() && v.isNotBlank()) put(k, v)
        }
      }
    }.getOrDefault(emptyMap())
  }

  private fun encodeWallpaperMap(map: Map<String, String>): String =
    JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()
}

class InMemoryUserPreferencesRepository(
  initial: ZorvexUserPreferences = ZorvexUserPreferences(),
) : UserPreferencesRepository {
  private val state = MutableStateFlow(initial)

  override fun observePreferences(): Flow<ZorvexUserPreferences> = state.asStateFlow()

  override suspend fun setThemeMode(mode: ZorvexThemeMode) {
    state.update { it.copy(themeMode = mode) }
  }

  override suspend fun setNotificationPreference(
    likes: Boolean?,
    comments: Boolean?,
    follows: Boolean?,
    messages: Boolean?,
  ) {
    state.update { current ->
      current.copy(
        notifyLikes = likes ?: current.notifyLikes,
        notifyComments = comments ?: current.notifyComments,
        notifyFollows = follows ?: current.notifyFollows,
        notifyMessages = messages ?: current.notifyMessages,
      )
    }
  }

  override suspend fun setAppLanguage(language: String) {
    state.update { it.copy(appLanguage = language.ifBlank { "English (US)" }) }
  }

  override suspend fun markVerifiedRevealSeen(uid: String) {
    if (uid.isBlank()) return
    state.update { it.copy(verifiedRevealSeenUids = it.verifiedRevealSeenUids + uid) }
  }

  override suspend fun setChatWallpaper(convId: String, wallpaperSpec: String) {
    if (convId.isBlank()) return
    state.update { cur ->
      val next = cur.chatWallpapers.toMutableMap()
      if (wallpaperSpec.isBlank()) next.remove(convId) else next[convId] = wallpaperSpec
      cur.copy(chatWallpapers = next)
    }
  }

  override suspend fun toggleMuteConversation(convId: String, muted: Boolean) {
    if (convId.isBlank()) return
    state.update { cur ->
      cur.copy(
        mutedConversationIds =
          if (muted) cur.mutedConversationIds + convId else cur.mutedConversationIds - convId,
      )
    }
  }

  override suspend fun setInboxThemeId(themeId: String) {
    state.update { it.copy(inboxThemeId = themeId.ifBlank { "obsidian_cyan" }) }
  }

  override suspend fun setInboxBubbleStyle(styleId: String) {
    state.update { it.copy(inboxBubbleStyle = styleId.ifBlank { "glass" }) }
  }

  override suspend fun updateInboxProSettings(
    readReceipts: Boolean?,
    showActiveStatus: Boolean?,
    soundEffects: Boolean?,
  ) {
    state.update { cur ->
      cur.copy(
        inboxReadReceipts = readReceipts ?: cur.inboxReadReceipts,
        inboxShowActiveStatus = showActiveStatus ?: cur.inboxShowActiveStatus,
        inboxSoundEffects = soundEffects ?: cur.inboxSoundEffects,
      )
    }
  }

  override suspend fun markTaskClaimed(taskId: String) {
    if (taskId.isBlank()) return
    state.update { it.copy(claimedTaskIds = it.claimedTaskIds + taskId) }
  }
}
