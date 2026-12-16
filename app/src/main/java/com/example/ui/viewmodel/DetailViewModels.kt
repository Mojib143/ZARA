package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FeedRepository
import com.example.data.firebase.NotificationRepository
import com.example.data.firebase.UserRepository
import com.example.data.firebase.unwrapFirestoreThrowable
import com.example.model.UiState
import com.example.model.ZaraComment
import com.example.model.ZaraPost
import com.example.model.ZaraUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PostDetailViewModel(
    private val postId: String,
    private val feedRepository: FeedRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    val postState: StateFlow<UiState<ZaraPost?>> = feedRepository.observePost(postId)
        .map<ZaraPost?, UiState<ZaraPost?>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load post"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val commentsState: StateFlow<UiState<List<ZaraComment>>> = feedRepository.observeComments(postId)
        .map<List<ZaraComment>, UiState<List<ZaraComment>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load comments"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _replyingTo = MutableStateFlow<ZaraComment?>(null)
    val replyingTo = _replyingTo.asStateFlow()

    fun setReplyingTo(comment: ZaraComment?) {
        _replyingTo.value = comment
    }

    fun addComment(actor: ZaraUser, text: String, onDone: () -> Unit = {}) {
        val parent = _replyingTo.value
        _replyingTo.value = null
        viewModelScope.launch {
            val res = feedRepository.addComment(postId, actor, text, parent?.id)
            if (res.isSuccess) {
                val post = (postState.value as? UiState.Success)?.data
                if (post != null && post.authorId != actor.userId) {
                    notificationRepository.sendNotification(
                        recipientId = post.authorId,
                        actor = actor,
                        type = if (parent != null) "reply" else "comment",
                        targetId = postId,
                        message = text.take(120)
                    )
                }
                onDone()
            }
        }
    }
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class UserProfileViewModel(
    private val targetUserId: String,
    private val currentUserId: String,
    private val userRepository: UserRepository,
    private val feedRepository: FeedRepository
) : ViewModel() {

    val userState: StateFlow<UiState<ZaraUser?>> = userRepository.observeUser(targetUserId)
        .map<ZaraUser?, UiState<ZaraUser?>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val postsState: StateFlow<UiState<List<ZaraPost>>> = userRepository.observeFollowingIds(currentUserId)
        .flatMapLatest { following ->
            val isApprovedFollower = targetUserId in following
            feedRepository.observeUserPosts(targetUserId, currentUserId, isApprovedFollower)
        }
        .map<List<ZaraPost>, UiState<List<ZaraPost>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load posts"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
}
