package com.example.features.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.demo.DemoConversation
import com.example.data.demo.DemoSocialCatalog
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.ConversationThreadRecord
import com.example.domain.model.DirectMessageRecord
import com.example.domain.model.MessageMediaType
import com.example.domain.model.NotificationKind
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.UserNotificationRecord
import com.example.domain.model.buildCanonicalConversationId
import com.example.domain.repository.SocialRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class InboxSectionTab {
  MESSAGES,
  NOTIFICATIONS,
}

enum class InboxNotificationFilter(
  val label: String,
  val kindWire: String?,
) {
  ALL("All", null),
  LIKES("Likes", NotificationKind.LIKE.wireValue),
  COMMENTS("Comments", NotificationKind.COMMENT.wireValue),
  FOLLOWS("Follows", NotificationKind.FOLLOW.wireValue),
  MENTIONS("Mentions", NotificationKind.MENTION.wireValue),
  SYSTEM("System", NotificationKind.SYSTEM.wireValue),
}

data class InboxUiState(
  val activeSection: InboxSectionTab = InboxSectionTab.MESSAGES,
  val notificationFilter: InboxNotificationFilter = InboxNotificationFilter.ALL,
  val searchQuery: String = "",
  val conversations: List<DemoConversation> = DemoSocialCatalog.initialConversations,
  val notifications: List<UserNotificationRecord> = emptyList(),
  val selectedConversation: DemoConversation? = null,
  val activeThreadMessages: List<DirectMessageRecord> = emptyList(),
  val messageDraftText: String = "",
  val isSendingMessage: Boolean = false,
  val transientNotice: String? = null,
  val availableCreators: List<PublicUserProfile> = emptyList(),
  val verifiedUids: Set<String> = emptySet(),
  val adminBroadcasts: List<AdminBroadcastRecord> = emptyList(),
) {
  val filteredConversations: List<DemoConversation>
    get() {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) return conversations
      return conversations.filter { conv ->
        conv.senderName.lowercase().contains(q) ||
          conv.senderUsername.lowercase().contains(q) ||
          conv.groupName.lowercase().contains(q) ||
          conv.lastMessage.lowercase().contains(q)
      }
    }

  val filteredNotifications: List<UserNotificationRecord>
    get() {
      val kindFilter = notificationFilter.kindWire
      val byKind =
        if (kindFilter == null) notifications
        else notifications.filter { it.type.equals(kindFilter, ignoreCase = true) }
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) return byKind
      return byKind.filter { item ->
        item.title.lowercase().contains(q) ||
          item.body.lowercase().contains(q) ||
          item.actorUsername.lowercase().contains(q)
      }
    }

  val unreadMessagesCount: Int
    get() = conversations.sumOf { it.unreadCount }

  val unreadNotificationsCount: Int
    get() = notifications.count { !it.read }
}

class InboxViewModel(
  private val socialRepository: SocialRepository? = null,
  private val viewerProfileProvider: () -> PublicUserProfile? = { null },
) : ViewModel() {

  private val _uiState = MutableStateFlow(InboxUiState())
  val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

  private val localMessagesByConv = MutableStateFlow<Map<String, List<DirectMessageRecord>>>(emptyMap())
  private val firestoreThreads = MutableStateFlow<List<ConversationThreadRecord>>(emptyList())
  private val publicCreatorsByUid = MutableStateFlow<Map<String, PublicUserProfile>>(emptyMap())
  private val readThreadSignatures = MutableStateFlow<Map<String, String>>(emptyMap())
  private var threadJob: Job? = null

  init {
    if (socialRepository != null) {
      startObserving(socialRepository)
    }
  }

  private fun startObserving(repo: SocialRepository) {
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    if (viewerUid.isBlank()) return

    viewModelScope.launch {
      repo.observePublicCreators().collect { creators ->
        publicCreatorsByUid.value = creators.associateBy { it.uid }
        _uiState.update { state ->
          state.copy(
            availableCreators = creators.filter { it.uid != viewerUid },
            verifiedUids = creators.filter { it.verified }.map { it.uid }.toSet(),
          )
        }
      }
    }

    viewModelScope.launch {
      combine(
        repo.observeConversations(viewerUid),
        readThreadSignatures,
      ) { threads, readSignatures ->
        firestoreThreads.value = threads
        threads.mapNotNull { thread ->
          val isUnread =
            thread.lastSenderUid != viewerUid &&
              thread.lastSenderUid.isNotBlank() &&
              readSignatures[thread.convId] != thread.lastMessage &&
              _uiState.value.selectedConversation?.id != thread.convId
          if (thread.isGroup) {
            DemoConversation(
              id = thread.convId,
              senderName = thread.groupName.ifBlank { "ZORVEX Group" },
              senderUsername = "${thread.participantUids.size} members",
              lastMessage = thread.lastMessage,
              timestamp = "Live",
              unreadCount = if (isUnread) 1 else 0,
              peerUid = "",
              isFirestoreBacked = true,
              isGroup = true,
              groupName = thread.groupName,
              adminUid = thread.adminUid,
              participantUids = thread.participantUids,
              participantNames = thread.participantNames,
              participantUsernames = thread.participantUsernames,
            )
          } else {
            val peerIdx = thread.participantUids.indexOfFirst { it != viewerUid }
            if (peerIdx < 0) return@mapNotNull null
            val peerUid = thread.participantUids.getOrElse(peerIdx) { "" }
            val peerName = thread.participantNames.getOrElse(peerIdx) { "Creator" }
            val peerUsername = thread.participantUsernames.getOrElse(peerIdx) { "creator" }
            DemoConversation(
              id = thread.convId,
              senderName = peerName,
              senderUsername = peerUsername,
              lastMessage = thread.lastMessage,
              timestamp = "Live",
              unreadCount = if (isUnread) 1 else 0,
              peerUid = peerUid,
              isFirestoreBacked = true,
              participantUids = thread.participantUids,
              participantNames = thread.participantNames,
              participantUsernames = thread.participantUsernames,
            )
          }
        }
      }.collect { mapped ->
        val realIds = mapped.map { it.id }.toSet()
        _uiState.update { state ->
          val localKept =
            state.conversations.filterNot { it.isFirestoreBacked || it.id in realIds }
          state.copy(conversations = mapped + localKept)
        }
      }
    }

    viewModelScope.launch {
      repo.observeNotifications(viewerUid).collect { list ->
        _uiState.update { it.copy(notifications = list) }
      }
    }

    val viewerUsername = viewerProfileProvider()?.username.orEmpty()
    viewModelScope.launch {
      repo.observeAdminBroadcasts().collect { broadcasts ->
        val relevant =
          broadcasts.filter { item ->
            item.active &&
              (item.targetUsername.isBlank() || item.targetUsername.equals(viewerUsername, ignoreCase = true))
          }
        _uiState.update { it.copy(adminBroadcasts = relevant) }
      }
    }
  }

  fun selectSection(section: InboxSectionTab) {
    _uiState.update { it.copy(activeSection = section) }
  }

  fun selectNotificationFilter(filter: InboxNotificationFilter) {
    _uiState.update { it.copy(notificationFilter = filter) }
  }

  fun updateSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun createGroupChat(groupName: String, members: List<PublicUserProfile>) {
    val cleanTitle = groupName.trim().take(60).ifBlank { "ZORVEX Crew" }
    if (members.isEmpty()) {
      _uiState.update { it.copy(transientNotice = "Select at least one member for the group.") }
      return
    }
    val creator =
      viewerProfileProvider()
        ?: PublicUserProfile(
          documentId = "local_user",
          uid = "local_user",
          displayName = "You",
          username = "you",
        )

    if (socialRepository != null && creator.uid != "local_user") {
      viewModelScope.launch {
        socialRepository.createGroupConversation(creator, members, cleanTitle).fold(
          onSuccess = { thread ->
            val conv =
              DemoConversation(
                id = thread.convId,
                senderName = thread.groupName.ifBlank { cleanTitle },
                senderUsername = "${thread.participantUids.size} members",
                lastMessage = thread.lastMessage,
                timestamp = "Now",
                unreadCount = 0,
                isFirestoreBacked = true,
                isGroup = true,
                groupName = thread.groupName,
                adminUid = thread.adminUid,
                participantUids = thread.participantUids,
                participantNames = thread.participantNames,
                participantUsernames = thread.participantUsernames,
              )
            _uiState.update { cur ->
              val dedup = cur.conversations.filterNot { it.id == conv.id }
              cur.copy(
                activeSection = InboxSectionTab.MESSAGES,
                conversations = listOf(conv) + dedup,
              )
            }
            openConversationPreview(conv)
          },
          onFailure = { err ->
            _uiState.update { it.copy(transientNotice = err.message ?: "Unable to create group.") }
          },
        )
      }
    } else {
      val allMembers = (listOf(creator) + members).distinctBy { it.uid }
      val convId = "group_${UUID.randomUUID().toString().take(8)}"
      val conv =
        DemoConversation(
          id = convId,
          senderName = cleanTitle,
          senderUsername = "${allMembers.size} members",
          lastMessage = "Group \"$cleanTitle\" created",
          timestamp = "Now",
          unreadCount = 0,
          isFirestoreBacked = false,
          isGroup = true,
          groupName = cleanTitle,
          adminUid = creator.uid,
          participantUids = allMembers.map { it.uid },
          participantNames = allMembers.map { it.displayName.ifBlank { it.username } },
          participantUsernames = allMembers.map { it.username },
        )
      _uiState.update { cur ->
        cur.copy(
          activeSection = InboxSectionTab.MESSAGES,
          conversations = listOf(conv) + cur.conversations,
        )
      }
      openConversationPreview(conv)
    }
  }

  fun renameActiveGroup(newName: String) {
    val conv = _uiState.value.selectedConversation ?: return
    if (!conv.isGroup) return
    val clean = newName.trim().take(60)
    if (clean.isEmpty()) return

    _uiState.update { state ->
      val updatedConv = conv.copy(senderName = clean, groupName = clean)
      state.copy(
        selectedConversation = updatedConv,
        conversations = state.conversations.map { if (it.id == conv.id) updatedConv else it },
      )
    }
    if (conv.isFirestoreBacked && socialRepository != null) {
      viewModelScope.launch {
        socialRepository.renameGroupConversation(conv.id, clean).onFailure { err ->
          _uiState.update { state ->
            state.copy(
              selectedConversation =
                if (state.selectedConversation?.id == conv.id) conv else state.selectedConversation,
              conversations =
                state.conversations.map { if (it.id == conv.id) conv else it },
              transientNotice = err.message ?: "Unable to rename group.",
            )
          }
        }
      }
    }
  }

  fun openConversationWithCreator(target: PublicUserProfile) {
    val viewer = viewerProfileProvider() ?: return
    if (target.uid.isBlank() || target.uid == viewer.uid) return
    val convId = buildCanonicalConversationId(viewer.uid, target.uid)
    val existing = _uiState.value.conversations.firstOrNull { it.id == convId }
    val conv =
      existing
        ?: DemoConversation(
          id = convId,
          senderName = target.displayName.ifBlank { target.username },
          senderUsername = target.username,
          lastMessage = "Start a direct conversation with @${target.username}",
          timestamp = "New",
          unreadCount = 0,
          peerUid = target.uid,
          isFirestoreBacked = true,
          participantUids = listOf(viewer.uid, target.uid),
          participantNames = listOf(viewer.displayName.ifBlank { viewer.username }, target.displayName.ifBlank { target.username }),
          participantUsernames = listOf(viewer.username, target.username),
        )
    publicCreatorsByUid.update { it + (target.uid to target) }
    selectSection(InboxSectionTab.MESSAGES)
    openConversationPreview(conv)
  }

  fun openConversationPreview(conversation: DemoConversation) {
    threadJob?.cancel()
    val seedLocal =
      localMessagesByConv.value[conversation.id]
        ?: if (!conversation.isFirestoreBacked) {
          listOf(
            DirectMessageRecord(
              messageId = "seed_${conversation.id}",
              senderUid = conversation.id,
              senderDisplayName = conversation.senderName,
              senderUsername = conversation.senderUsername,
              participantUids = conversation.participantUids.ifEmpty { listOf("viewer", conversation.id) },
              text = conversation.lastMessage,
              createdAt = Timestamp.now(),
            ),
          )
        } else {
          emptyList()
        }
    localMessagesByConv.update { it + (conversation.id to seedLocal) }

    readThreadSignatures.update { it + (conversation.id to conversation.lastMessage) }

    _uiState.update { state ->
      state.copy(
        selectedConversation = conversation.copy(unreadCount = 0),
        activeThreadMessages = seedLocal,
        messageDraftText = "",
        conversations =
          state.conversations.map { item ->
            if (item.id == conversation.id) item.copy(unreadCount = 0) else item
          },
      )
    }

    val repo = socialRepository ?: return
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    if (conversation.isFirestoreBacked && viewerUid.isNotBlank()) {
      threadJob =
        viewModelScope.launch {
          repo.observeMessages(conversation.id, viewerUid).collect { msgs ->
            _uiState.update { state ->
              if (state.selectedConversation?.id == conversation.id) {
                state.copy(activeThreadMessages = msgs)
              } else {
                state
              }
            }
          }
        }
    }
  }

  fun onMessageDraftChanged(text: String) {
    _uiState.update { it.copy(messageDraftText = text.take(500)) }
  }

  fun sendMessageInActiveThread() {
    val text = _uiState.value.messageDraftText.trim()
    if (text.isBlank()) return
    sendRichMessage(
      text = text,
      messageType = MessageMediaType.TEXT,
    )
  }

  fun sendRichMessage(
    text: String,
    messageType: MessageMediaType,
    attachmentUri: String = "",
    attachmentName: String = "",
    voiceDurationMs: Long = 0L,
  ) {
    val state = _uiState.value
    val conv = state.selectedConversation ?: return
    if (state.isSendingMessage) return
    val cleanText =
      text.trim().ifBlank {
        when (messageType) {
          MessageMediaType.VOICE -> "Voice message"
          MessageMediaType.IMAGE -> "Photo attachment"
          MessageMediaType.DOCUMENT -> attachmentName.ifBlank { "Document" }
          MessageMediaType.CALL -> "Call ended"
          MessageMediaType.TEXT -> ""
        }
      }
    if (cleanText.isBlank()) return

    val sender =
      viewerProfileProvider()
        ?: PublicUserProfile(
          documentId = "local_user",
          uid = "local_user",
          displayName = "You",
          username = "you",
        )

    if (conv.isFirestoreBacked && socialRepository != null) {
      _uiState.update { it.copy(isSendingMessage = true) }
      viewModelScope.launch {
        val result =
          if (messageType == MessageMediaType.TEXT && !conv.isGroup && conv.peerUid.isNotBlank()) {
            val recipient =
              publicCreatorsByUid.value[conv.peerUid]
                ?: PublicUserProfile(
                  documentId = conv.peerUid,
                  uid = conv.peerUid,
                  displayName = conv.senderName,
                  username = conv.senderUsername,
                )
            socialRepository.sendDirectMessage(sender, recipient, cleanText)
          } else {
            val thread =
              firestoreThreads.value.firstOrNull { it.convId == conv.id }
                ?: ConversationThreadRecord(
                  convId = conv.id,
                  participantUids =
                    conv.participantUids.ifEmpty {
                      listOfNotNull(sender.uid, conv.peerUid.takeIf { it.isNotBlank() }).distinct()
                    },
                  participantNames = conv.participantNames.ifEmpty { listOf(sender.displayName, conv.senderName) },
                  participantUsernames = conv.participantUsernames.ifEmpty { listOf(sender.username, conv.senderUsername) },
                  isGroup = conv.isGroup,
                  groupName = conv.groupName,
                  adminUid = conv.adminUid.ifBlank { sender.uid },
                )
            socialRepository.sendConversationMessage(
              sender = sender,
              conversation = thread,
              text = cleanText,
              messageType = messageType,
              attachmentUri = attachmentUri,
              attachmentName = attachmentName,
              voiceDurationMs = voiceDurationMs,
            )
          }
        result.fold(
          onSuccess = {
            readThreadSignatures.update { it + (conv.id to cleanText) }
            _uiState.update { cur ->
              cur.copy(
                isSendingMessage = false,
                messageDraftText = if (messageType == MessageMediaType.TEXT) "" else cur.messageDraftText,
                conversations =
                  cur.conversations.map {
                    if (it.id == conv.id) it.copy(lastMessage = cleanText, timestamp = "Now", unreadCount = 0) else it
                  },
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isSendingMessage = false,
                transientNotice = err.message ?: "Unable to send message.",
              )
            }
          },
        )
      }
    } else {
      val msg =
        DirectMessageRecord(
          messageId = "msg_${UUID.randomUUID().toString().take(10)}",
          senderUid = sender.uid,
          senderDisplayName = sender.displayName.ifBlank { "You" },
          senderUsername = sender.username,
          participantUids = conv.participantUids.ifEmpty { listOf(sender.uid, conv.id) },
          text = cleanText,
          messageType = messageType.wireValue,
          attachmentUri = attachmentUri,
          attachmentName = attachmentName,
          voiceDurationMs = voiceDurationMs,
          createdAt = Timestamp.now(),
        )
      val updated = (localMessagesByConv.value[conv.id] ?: emptyList()) + msg
      localMessagesByConv.update { it + (conv.id to updated) }
      _uiState.update { cur ->
        cur.copy(
          messageDraftText = if (messageType == MessageMediaType.TEXT) "" else cur.messageDraftText,
          activeThreadMessages = updated,
          conversations =
            cur.conversations.map {
              if (it.id == conv.id) it.copy(lastMessage = cleanText, timestamp = "Now", unreadCount = 0)
              else it
            },
        )
      }
    }
  }

  fun dismissConversationPreview() {
    threadJob?.cancel()
    _uiState.update {
      it.copy(
        selectedConversation = null,
        activeThreadMessages = emptyList(),
        messageDraftText = "",
      )
    }
  }

  fun markNotificationRead(notifId: String) {
    _uiState.update { state ->
      state.copy(
        notifications =
          state.notifications.map { if (it.notifId == notifId) it.copy(read = true) else it },
      )
    }
    val repo = socialRepository ?: return
    val uid = viewerProfileProvider()?.uid ?: return
    viewModelScope.launch {
      repo.markNotificationRead(uid, notifId)
    }
  }

  fun markAllNotificationsRead() {
    _uiState.update { state ->
      state.copy(notifications = state.notifications.map { it.copy(read = true) })
    }
    val repo = socialRepository ?: return
    val uid = viewerProfileProvider()?.uid ?: return
    viewModelScope.launch {
      repo.markAllNotificationsRead(uid)
    }
  }

  fun dismissTransientNotice() {
    _uiState.update { it.copy(transientNotice = null) }
  }

  class Factory(
    private val socialRepository: SocialRepository? = null,
    private val viewerProfileProvider: () -> PublicUserProfile? = { null },
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      InboxViewModel(
        socialRepository = socialRepository,
        viewerProfileProvider = viewerProfileProvider,
      ) as T
  }
}
