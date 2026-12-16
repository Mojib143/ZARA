package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FeedRepository
import com.example.data.firebase.NotificationRepository
import com.example.data.firebase.UserRepository
import com.example.data.firebase.unwrapFirestoreThrowable
import com.example.model.UiState
import com.example.model.ZaraBlock
import com.example.model.ZaraFollowRequest
import com.example.model.ZaraNotification
import com.example.model.ZaraPost
import com.example.model.ZaraStory
import com.example.model.ZaraUser
import com.example.model.ZaraUserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ZaraSessionViewModel(
    private val currentUserId: String,
    private val userRepository: UserRepository,
    private val feedRepository: FeedRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    val currentProfile: StateFlow<UiState<ZaraUser?>> = userRepository.observeUser(currentUserId)
        .map<ZaraUser?, UiState<ZaraUser?>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            Log.w(TAG, "Profile stream error", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val userSettings: StateFlow<ZaraUserSettings?> = userRepository.observeUserSettings(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            Log.w(TAG, "Settings stream error", root)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val followingIds: StateFlow<Set<String>> = userRepository.observeFollowingIds(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            Log.w(TAG, "Following stream error", root)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val followerIds: StateFlow<Set<String>> = userRepository.observeFollowerIds(currentUserId)
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            Log.w(TAG, "Followers stream error", root)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val sentRequestIds: StateFlow<Set<String>> = userRepository.observeSentFollowRequestIds(currentUserId)
        .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val incomingFollowRequests: StateFlow<List<ZaraFollowRequest>> =
        userRepository.observeIncomingFollowRequests(currentUserId)
            .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsers: StateFlow<List<ZaraBlock>> = userRepository.observeBlockedUsers(currentUserId)
        .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val likedIds: StateFlow<Set<String>> = feedRepository.observeLikedTargetIds(currentUserId)
        .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val bookmarkedIds: StateFlow<Set<String>> = feedRepository.observeBookmarkedPostIds(currentUserId)
        .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    private val _feedLimit = MutableStateFlow(25L)
    val feedState: StateFlow<UiState<List<ZaraPost>>> = combine(
        feedRepository.observePublicPosts(60L),
        blockedUsers,
        _feedLimit
    ) { posts, blocks, limit ->
        val blockedSet = blocks.map { it.blockedId }.toSet()
        posts.filter { it.authorId !in blockedSet }.take(limit.toInt())
    }
        .map<List<ZaraPost>, UiState<List<ZaraPost>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            Log.w(TAG, "Feed stream error", root)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load feed"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reelsState: StateFlow<UiState<List<ZaraPost>>> = combine(
        feedRepository.observeReels(30L),
        blockedUsers
    ) { reels, blocks ->
        val blockedSet = blocks.map { it.blockedId }.toSet()
        reels.filter { it.authorId !in blockedSet }
    }
        .map<List<ZaraPost>, UiState<List<ZaraPost>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load reels"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val storiesState: StateFlow<List<ZaraStory>> = combine(
        feedRepository.observeActiveStories(currentUserId),
        blockedUsers
    ) { stories, blocks ->
        val blockedSet = blocks.map { it.blockedId }.toSet()
        stories.filter { it.authorId !in blockedSet }
    }
        .catch { err -> unwrapFirestoreThrowable(err) ?: throw err }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notificationsState: StateFlow<UiState<List<ZaraNotification>>> =
        notificationRepository.observeNotifications(currentUserId)
            .map<List<ZaraNotification>, UiState<List<ZaraNotification>>> { UiState.Success(it) }
            .catch { err ->
                val root = unwrapFirestoreThrowable(err) ?: throw err
                emit(UiState.Error(root.localizedMessage ?: "Failed to load notifications"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage = _actionMessage.asStateFlow()

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun loadMoreFeed() {
        _feedLimit.value += 20L
    }

    fun toggleLike(post: ZaraPost) {
        val actor = (currentProfile.value as? UiState.Success)?.data ?: return
        val liked = post.id in likedIds.value
        viewModelScope.launch {
            val res = feedRepository.toggleLike(post, liked)
            if (res.isSuccess && !liked && post.authorId != currentUserId) {
                notificationRepository.sendNotification(
                    recipientId = post.authorId,
                    actor = actor,
                    type = "like",
                    targetId = post.id,
                    message = "liked your post"
                )
            } else if (res.isFailure) {
                _actionMessage.value = res.exceptionOrNull()?.localizedMessage
            }
        }
    }

    fun toggleBookmark(postId: String) {
        val saved = postId in bookmarkedIds.value
        viewModelScope.launch {
            feedRepository.toggleBookmark(postId, saved)
        }
    }

    fun incrementReelView(postId: String) {
        viewModelScope.launch {
            feedRepository.incrementPostView(postId)
        }
    }

    fun followOrUnfollow(target: ZaraUser) {
        val actor = (currentProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val isFollowing = target.userId in followingIds.value
            val isRequested = target.userId in sentRequestIds.value
            if (isFollowing || isRequested) {
                userRepository.unfollowUser(target.userId)
            } else {
                val res = userRepository.followOrRequestUser(actor, target)
                res.onSuccess { status ->
                    notificationRepository.sendNotification(
                        recipientId = target.userId,
                        actor = actor,
                        type = if (status == "requested") "follow_request" else "follow",
                        targetId = actor.userId,
                        message = if (status == "requested") "requested to follow you" else "started following you"
                    )
                }
            }
        }
    }

    fun respondFollowRequest(req: ZaraFollowRequest, accept: Boolean) {
        viewModelScope.launch {
            userRepository.respondToFollowRequest(req, accept)
        }
    }

    fun markStoryViewed(storyId: String) {
        viewModelScope.launch {
            feedRepository.markStoryViewed(storyId)
        }
    }

    fun reactToStory(story: ZaraStory) {
        val actor = (currentProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val res = feedRepository.reactToStory(story.id)
            if (res.isSuccess && story.authorId != currentUserId) {
                notificationRepository.sendNotification(
                    recipientId = story.authorId,
                    actor = actor,
                    type = "story_reaction",
                    targetId = story.id,
                    message = "reacted to your story"
                )
            }
        }
    }

    fun markAllNotificationsRead() {
        val list = (notificationsState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            notificationRepository.markAllRead(list)
        }
    }

    fun blockUser(targetUserId: String, targetUsername: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            userRepository.blockUser(targetUserId, targetUsername).onSuccess { onDone() }
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            userRepository.unblockUser(targetUserId)
        }
    }

    suspend fun createPost(
        caption: String,
        imageUris: List<Uri>,
        videoUri: Uri?,
        isReel: Boolean
    ): Result<String> {
        val author = (currentProfile.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile not ready"))
        return feedRepository.createPost(author, caption, imageUris, videoUri, isReel, followerIds.value)
    }

    suspend fun createStory(
        textContent: String,
        backgroundHex: String,
        imageUri: Uri?,
        videoUri: Uri?,
        privacy: String
    ): Result<Unit> {
        val author = (currentProfile.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Profile not ready"))
        return feedRepository.createStory(
            author = author,
            textContent = textContent,
            backgroundHex = backgroundHex,
            imageUri = imageUri,
            videoUri = videoUri,
            privacy = privacy,
            followerIds = followerIds.value
        )
    }

    companion object {
        private const val TAG = "ZaraSessionVM"
    }
}
