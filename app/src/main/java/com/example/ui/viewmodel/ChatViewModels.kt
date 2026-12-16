package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.NotificationRepository
import com.example.data.firebase.UserRepository
import com.example.data.firebase.unwrapFirestoreThrowable
import com.example.model.UiState
import com.example.model.ZaraConversation
import com.example.model.ZaraMessage
import com.example.model.ZaraUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatListViewModel(
    private val currentUserId: String,
    private val chatRepository: ChatRepository
) : ViewModel() {

    val conversationsState: StateFlow<UiState<List<ZaraConversation>>> =
        chatRepository.observeConversations(currentUserId)
            .map<List<ZaraConversation>, UiState<List<ZaraConversation>>> { UiState.Success(it) }
            .catch { err ->
                val root = unwrapFirestoreThrowable(err) ?: throw err
                emit(UiState.Error(root.localizedMessage ?: "Failed to load chats"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    suspend fun startOrOpenChat(me: ZaraUser, other: ZaraUser): Result<String> =
        chatRepository.getOrCreateConversation(me, other)
}

class ChatDetailViewModel(
    private val conversationId: String,
    private val currentUserId: String,
    private val chatRepository: ChatRepository,
    private val userRepository: UserRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    val conversation: StateFlow<ZaraConversation?> = chatRepository.observeConversation(conversationId)
        .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val messagesState: StateFlow<UiState<List<ZaraMessage>>> =
        chatRepository.observeMessages(conversationId, currentUserId)
            .map<List<ZaraMessage>, UiState<List<ZaraMessage>>> { UiState.Success(it) }
            .catch { err ->
                val root = unwrapFirestoreThrowable(err) ?: throw err
                emit(UiState.Error(root.localizedMessage ?: "Failed to load messages"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _replyTarget = MutableStateFlow<ZaraMessage?>(null)
    val replyTarget = _replyTarget.asStateFlow()

    fun setReplyTarget(msg: ZaraMessage?) {
        _replyTarget.value = msg
    }

    fun markRead(messages: List<ZaraMessage>) {
        viewModelScope.launch {
            chatRepository.markConversationRead(conversationId, messages)
        }
    }

    fun setTyping(isTyping: Boolean) {
        viewModelScope.launch {
            chatRepository.setTyping(conversationId, isTyping)
        }
    }

    fun sendMessage(
        actor: ZaraUser?,
        text: String,
        imageUri: Uri? = null,
        videoUri: Uri? = null
    ) {
        val conv = conversation.value ?: return
        val reply = _replyTarget.value
        _replyTarget.value = null
        viewModelScope.launch {
            val res = chatRepository.sendMessage(
                conversationId = conversationId,
                participantIds = conv.participantIds,
                text = text,
                imageUri = imageUri,
                videoUri = videoUri,
                replyToMessage = reply
            )
            if (res.isSuccess && actor != null) {
                val otherId = conv.participantIds.firstOrNull { it != currentUserId }
                if (otherId != null) {
                    notificationRepository.sendNotification(
                        recipientId = otherId,
                        actor = actor,
                        type = "message",
                        targetId = conversationId,
                        message = text.ifBlank { "sent media" }.take(120)
                    )
                }
            }
        }
    }

    fun react(messageId: String, emoji: String) {
        viewModelScope.launch {
            chatRepository.toggleReaction(messageId, emoji)
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            chatRepository.deleteMessage(messageId)
        }
    }

    fun blockOtherUser(otherId: String, otherUsername: String, onDone: () -> Unit) {
        viewModelScope.launch {
            userRepository.blockUser(otherId, otherUsername).onSuccess { onDone() }
        }
    }
}
