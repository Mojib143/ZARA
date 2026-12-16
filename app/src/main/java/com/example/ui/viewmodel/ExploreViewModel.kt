package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.FeedRepository
import com.example.data.firebase.UserRepository
import com.example.data.firebase.unwrapFirestoreThrowable
import com.example.model.UiState
import com.example.model.ZaraHashtag
import com.example.model.ZaraPost
import com.example.model.ZaraUser
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn

data class ExploreData(
    val trendingPosts: List<ZaraPost> = emptyList(),
    val popularCreators: List<ZaraUser> = emptyList(),
    val trendingHashtags: List<ZaraHashtag> = emptyList()
)

data class SearchResults(
    val query: String = "",
    val users: List<ZaraUser> = emptyList(),
    val posts: List<ZaraPost> = emptyList(),
    val hashtags: List<ZaraHashtag> = emptyList()
)

@OptIn(FlowPreview::class)
class ExploreViewModel(
    private val currentUserId: String,
    userRepository: UserRepository,
    feedRepository: FeedRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    val exploreState: StateFlow<UiState<ExploreData>> = combine(
        feedRepository.observePublicPosts(50L),
        userRepository.observeActiveCreators(30L),
        feedRepository.observeTrendingHashtags(15L)
    ) { posts, creators, tags ->
        val activePosts = posts.sortedByDescending { it.likesCount + it.commentsCount * 2 }
        UiState.Success(
            ExploreData(
                trendingPosts = activePosts,
                popularCreators = creators.filter { it.userId != currentUserId },
                trendingHashtags = tags
            )
        ) as UiState<ExploreData>
    }
        .catch { err ->
            val root = unwrapFirestoreThrowable(err) ?: throw err
            emit(UiState.Error(root.localizedMessage ?: "Failed to load Explore"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val searchResults: StateFlow<SearchResults> = combine(
        _searchQuery.debounce(250L),
        exploreState
    ) { rawQuery, state ->
        val q = rawQuery.trim().lowercase().removePrefix("#").removePrefix("@")
        val data = (state as? UiState.Success)?.data ?: ExploreData()
        if (q.isEmpty()) {
            SearchResults(
                query = "",
                users = data.popularCreators.take(12),
                posts = data.trendingPosts.take(12),
                hashtags = data.trendingHashtags
            )
        } else {
            SearchResults(
                query = rawQuery,
                users = data.popularCreators.filter {
                    it.username.lowercase().contains(q) || it.displayName.lowercase().contains(q)
                },
                posts = data.trendingPosts.filter {
                    it.caption.lowercase().contains(q) ||
                        it.authorUsername.lowercase().contains(q) ||
                        it.hashtags.any { tag -> tag.lowercase().contains(q) }
                },
                hashtags = data.trendingHashtags.filter { it.tag.lowercase().contains(q) }
            )
        }
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SearchResults())

    fun updateQuery(query: String) {
        _searchQuery.value = query
    }
}
