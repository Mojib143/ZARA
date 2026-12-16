package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.model.ZaraComment
import com.example.model.ZaraPost
import com.example.model.ZaraUser
import com.example.ui.components.PostCard
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraLoadingState
import com.example.ui.components.ZaraWordmark
import com.example.ui.components.formatTimestamp
import com.example.ui.viewmodel.PostDetailViewModel
import com.example.ui.viewmodel.ZaraSessionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeFeedScreen(
    sessionViewModel: ZaraSessionViewModel,
    unreadNotificationCount: Int,
    onOpenNotifications: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenStoryViewer: (String) -> Unit,
    onOpenCreateStory: () -> Unit,
    onOpenCreatePost: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenReport: (targetId: String, targetType: String, ownerId: String) -> Unit,
    onOpenHashtagSearch: (String) -> Unit
) {
    val strings = zaraStrings
    val feedState by sessionViewModel.feedState.collectAsStateWithLifecycle()
    val stories by sessionViewModel.storiesState.collectAsStateWithLifecycle()
    val currentProfileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val followingIds by sessionViewModel.followingIds.collectAsStateWithLifecycle()
    val likedIds by sessionViewModel.likedIds.collectAsStateWithLifecycle()
    val bookmarkedIds by sessionViewModel.bookmarkedIds.collectAsStateWithLifecycle()

    val currentUser = (currentProfileState as? UiState.Success)?.data
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Following, 2 = Latest
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 5 && lastVisible >= total - 2
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            sessionViewModel.loadMoreFeed()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { ZaraWordmark() },
            actions = {
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("home_notifications_btn")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadNotificationCount > 0) {
                                Badge { Text("$unreadNotificationCount") }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = strings.notificationsTitle
                        )
                    }
                }
                IconButton(
                    onClick = onOpenMessages,
                    modifier = Modifier.testTag("home_messages_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = strings.messagesTitle
                    )
                }
            }
        )

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                scope.launch {
                    delay(500L)
                    refreshing = false
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            when (val state = feedState) {
                is UiState.Loading -> ZaraLoadingState()
                is UiState.Error -> ZaraErrorState(message = state.message)
                is UiState.Success -> {
                    val displayedPosts = remember(state.data, selectedTab, followingIds) {
                        when (selectedTab) {
                            1 -> state.data.filter { it.authorId in followingIds }
                            2 -> state.data.sortedByDescending { it.createdAt?.seconds ?: 0L }
                            else -> state.data
                        }
                    }

                    val storyGroups = remember(stories) {
                        stories.groupBy { it.authorId }.values.map { it.first() }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "stories_strip") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                item(key = "add_story") {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(72.dp)
                                            .clickable { onOpenCreateStory() }
                                            .testTag("add_story_button")
                                    ) {
                                        Box(contentAlignment = Alignment.BottomEnd) {
                                            ZaraAvatar(
                                                avatarUrl = currentUser?.avatarUrl ?: "",
                                                displayName = currentUser?.displayName ?: "You",
                                                size = 62.dp
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = strings.yourStory,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = strings.yourStory,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                items(storyGroups, key = { it.id }) { story ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(72.dp)
                                            .clickable { onOpenStoryViewer(story.authorId) }
                                            .testTag("story_item_${story.authorId}")
                                    ) {
                                        ZaraAvatar(
                                            avatarUrl = story.authorAvatarUrl,
                                            displayName = story.authorUsername,
                                            size = 62.dp,
                                            hasStoryRing = true
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = story.authorUsername,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "feed_tabs") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(strings.forYou, strings.followingTab, strings.latestTab).forEachIndexed { idx, label ->
                                    FilterChip(
                                        selected = selectedTab == idx,
                                        onClick = { selectedTab = idx },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("feed_tab_$idx")
                                    )
                                }
                            }
                        }

                        if (displayedPosts.isEmpty()) {
                            item(key = "empty_feed") {
                                ZaraEmptyState(
                                    title = strings.emptyFeedTitle,
                                    description = strings.emptyFeedDesc,
                                    actionLabel = strings.createFirstPost,
                                    onAction = onOpenCreatePost
                                )
                            }
                        } else {
                            items(displayedPosts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    isLiked = post.id in likedIds,
                                    isSaved = post.id in bookmarkedIds,
                                    onAuthorClick = onOpenUserProfile,
                                    onPostClick = onOpenPostDetails,
                                    onLikeClick = { sessionViewModel.toggleLike(post) },
                                    onCommentClick = onOpenComments,
                                    onSaveClick = { sessionViewModel.toggleBookmark(post.id) },
                                    onReportClick = { reported ->
                                        onOpenReport(reported.id, "post", reported.authorId)
                                    },
                                    onHashtagClick = onOpenHashtagSearch
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostScreen(
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onPublished: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()
    var caption by remember { mutableStateOf("") }
    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var isReel by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                videoUri = null
                imageUris = uris
            }
        }
    )

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                imageUris = emptyList()
                videoUri = uri
                isReel = true
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.createPostTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(2200) },
                placeholder = { Text(strings.captionHint) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_post_caption_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_post_photos_btn")
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addPhotos)
                }
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_post_video_btn")
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addVideo)
                }
            }

            if (imageUris.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(imageUris) { uri ->
                        Box {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Selected photo",
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                            IconButton(
                                onClick = { imageUris = imageUris - uri },
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Remove",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (videoUri != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = videoUri?.lastPathSegment ?: "Selected Video",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { videoUri = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Remove video")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(strings.markAsReel, style = MaterialTheme.typography.titleSmall)
                Switch(
                    checked = isReel,
                    onCheckedChange = { isReel = it },
                    modifier = Modifier.testTag("mark_as_reel_switch")
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (caption.isBlank() && imageUris.isEmpty() && videoUri == null) {
                        errorMsg = strings.captionHint
                        return@Button
                    }
                    errorMsg = null
                    publishing = true
                    scope.launch {
                        val res = sessionViewModel.createPost(caption, imageUris, videoUri, isReel)
                        publishing = false
                        res.onSuccess { onPublished() }
                            .onFailure { errorMsg = it.localizedMessage ?: strings.errorGenericTitle }
                    }
                },
                enabled = !publishing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_post_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (publishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(strings.publishPost, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailsScreen(
    postDetailViewModel: PostDetailViewModel,
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenReport: (targetId: String, targetType: String, ownerId: String) -> Unit
) {
    val strings = zaraStrings
    val postState by postDetailViewModel.postState.collectAsStateWithLifecycle()
    val commentsState by postDetailViewModel.commentsState.collectAsStateWithLifecycle()
    val likedIds by sessionViewModel.likedIds.collectAsStateWithLifecycle()
    val bookmarkedIds by sessionViewModel.bookmarkedIds.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.postDetailsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        when (val state = postState) {
            is UiState.Loading -> ZaraLoadingState(Modifier.padding(padding))
            is UiState.Error -> ZaraErrorState(state.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                val post = state.data
                if (post == null) {
                    ZaraEmptyState(strings.emptyGenericTitle, "", modifier = Modifier.padding(padding))
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        item {
                            PostCard(
                                post = post,
                                isLiked = post.id in likedIds,
                                isSaved = post.id in bookmarkedIds,
                                onAuthorClick = onOpenUserProfile,
                                onPostClick = {},
                                onLikeClick = { sessionViewModel.toggleLike(post) },
                                onCommentClick = onOpenComments,
                                onSaveClick = { sessionViewModel.toggleBookmark(post.id) },
                                onReportClick = { onOpenReport(it.id, "post", it.authorId) }
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.commentsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { onOpenComments(post.id) }) {
                                    Text(strings.addCommentHint)
                                }
                            }
                        }
                        val comments = (commentsState as? UiState.Success)?.data ?: emptyList()
                        items(comments, key = { it.id }) { comment ->
                            CommentRow(
                                comment = comment,
                                onAuthorClick = onOpenUserProfile,
                                onReplyClick = { onOpenComments(post.id) },
                                onReportClick = { onOpenReport(comment.id, "comment", comment.authorId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsScreen(
    postDetailViewModel: PostDetailViewModel,
    currentUser: ZaraUser?,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenReport: (targetId: String, targetType: String, ownerId: String) -> Unit
) {
    val strings = zaraStrings
    val commentsState by postDetailViewModel.commentsState.collectAsStateWithLifecycle()
    val replyingTo by postDetailViewModel.replyingTo.collectAsStateWithLifecycle()
    var commentText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.commentsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when (val state = commentsState) {
                    is UiState.Loading -> ZaraLoadingState()
                    is UiState.Error -> ZaraErrorState(state.message)
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            ZaraEmptyState(strings.commentsTitle, strings.addCommentHint)
                        } else {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(state.data, key = { it.id }) { comment ->
                                    CommentRow(
                                        comment = comment,
                                        onAuthorClick = onOpenUserProfile,
                                        onReplyClick = { postDetailViewModel.setReplyingTo(comment) },
                                        onReportClick = { onOpenReport(comment.id, "comment", comment.authorId) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (replyingTo != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${strings.replyingTo} @${replyingTo?.authorUsername}",
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(onClick = { postDetailViewModel.setReplyingTo(null) }) {
                        Icon(Icons.Default.Close, contentDescription = strings.cancelBtn)
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it.take(1000) },
                    placeholder = { Text(strings.addCommentHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val user = currentUser ?: return@IconButton
                        if (commentText.isNotBlank()) {
                            val txt = commentText
                            commentText = ""
                            postDetailViewModel.addComment(user, txt)
                        }
                    },
                    modifier = Modifier.testTag("send_comment_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.commentLabel,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: ZaraComment,
    onAuthorClick: (String) -> Unit,
    onReplyClick: () -> Unit,
    onReportClick: () -> Unit
) {
    val strings = zaraStrings
    val isReply = comment.parentCommentId != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isReply) 48.dp else 16.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 8.dp
            ),
        verticalAlignment = Alignment.Top
    ) {
        ZaraAvatar(
            avatarUrl = comment.authorAvatarUrl,
            displayName = comment.authorUsername,
            size = 34.dp,
            modifier = Modifier.clickable { onAuthorClick(comment.authorId) }
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "@${comment.authorUsername}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = formatTimestamp(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onReplyClick, contentPadding = PaddingValues(0.dp)) {
                Text(strings.replyLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
        IconButton(onClick = onReportClick) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = strings.reportLabel,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
