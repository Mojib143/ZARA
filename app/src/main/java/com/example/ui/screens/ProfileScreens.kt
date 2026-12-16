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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.FeedRepository
import com.example.data.firebase.UserRepository
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.model.ZaraPost
import com.example.model.ZaraUser
import com.example.ui.components.PostCard
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraImage
import com.example.ui.components.ZaraLoadingState
import com.example.ui.theme.ZaraBrandGradient
import com.example.ui.viewmodel.UserProfileViewModel
import com.example.ui.viewmodel.ZaraSessionViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    isOwnProfile: Boolean,
    targetUserId: String,
    profileViewModel: UserProfileViewModel,
    sessionViewModel: ZaraSessionViewModel,
    feedRepository: FeedRepository,
    chatRepository: ChatRepository,
    onBack: (() -> Unit)? = null,
    onOpenSettings: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenFollowers: (String) -> Unit,
    onOpenFollowing: (String) -> Unit,
    onOpenFollowRequests: () -> Unit,
    onOpenSavedPosts: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenChat: (String) -> Unit
) {
    val strings = zaraStrings
    val userState by profileViewModel.userState.collectAsStateWithLifecycle()
    val postsState by profileViewModel.postsState.collectAsStateWithLifecycle()
    val currentProfileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val followingIds by sessionViewModel.followingIds.collectAsStateWithLifecycle()
    val sentRequests by sessionViewModel.sentRequestIds.collectAsStateWithLifecycle()
    val incomingRequests by sessionViewModel.incomingFollowRequests.collectAsStateWithLifecycle()

    val currentUser = (currentProfileState as? UiState.Success)?.data
    var savedPosts by remember { mutableStateOf<List<ZaraPost>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Posts, 1 = Saved
    val scope = rememberCoroutineScope()

    LaunchedEffect(selectedTab, isOwnProfile) {
        if (isOwnProfile && selectedTab == 1) {
            feedRepository.getSavedPosts(targetUserId).onSuccess { savedPosts = it }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val user = (userState as? UiState.Success)?.data
                    Text(
                        text = if (user != null) "@${user.username}" else strings.navProfile,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                        }
                    }
                },
                actions = {
                    if (isOwnProfile) {
                        if (incomingRequests.isNotEmpty()) {
                            IconButton(
                                onClick = onOpenFollowRequests,
                                modifier = Modifier.testTag("follow_requests_btn")
                            ) {
                                Icon(Icons.Default.PersonAdd, contentDescription = strings.followRequestsTitle)
                            }
                        }
                        IconButton(
                            onClick = onOpenSavedPosts,
                            modifier = Modifier.testTag("saved_posts_btn")
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = strings.savedPostsTitle)
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("profile_settings_btn")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle)
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        when (val state = userState) {
            is UiState.Loading -> ZaraLoadingState(Modifier.padding(padding))
            is UiState.Error -> ZaraErrorState(state.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                val profile = state.data
                if (profile == null) {
                    ZaraEmptyState(strings.emptyGenericTitle, "", modifier = Modifier.padding(padding))
                } else {
                    val isFollowing = profile.userId in followingIds
                    val isRequested = profile.userId in sentRequests
                    val canViewPosts = isOwnProfile || !profile.privateAccount || isFollowing

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        item(key = "profile_header") {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .background(ZaraBrandGradient)
                                ) {
                                    if (profile.coverUrl.isNotBlank()) {
                                        ZaraImage(
                                            url = profile.coverUrl,
                                            contentDescription = "Cover",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ZaraAvatar(
                                        avatarUrl = profile.avatarUrl,
                                        displayName = profile.displayName,
                                        size = 78.dp
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        StatColumn("${profile.postsCount}", strings.postsCountLabel) {}
                                        StatColumn("${profile.followersCount}", strings.followersLabel) {
                                            if (canViewPosts) onOpenFollowers(profile.userId)
                                        }
                                        StatColumn("${profile.followingCount}", strings.followingLabel) {
                                            if (canViewPosts) onOpenFollowing(profile.userId)
                                        }
                                    }
                                }

                                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = profile.displayName,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (profile.verified) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                Icons.Default.Verified,
                                                contentDescription = "Verified",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (profile.privateAccount) {
                                            Spacer(Modifier.width(6.dp))
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = strings.privateAccountBadge,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (profile.bio.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(profile.bio, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (profile.website.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = profile.website,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))

                                    if (isOwnProfile) {
                                        OutlinedButton(
                                            onClick = onOpenEditProfile,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("edit_profile_btn"),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(strings.editProfile)
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (isFollowing || isRequested) {
                                                OutlinedButton(
                                                    onClick = { sessionViewModel.followOrUnfollow(profile) },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(14.dp)
                                                ) {
                                                    Text(if (isFollowing) strings.followingBtn else strings.requestedBtn)
                                                }
                                            } else {
                                                Button(
                                                    onClick = { sessionViewModel.followOrUnfollow(profile) },
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(14.dp)
                                                ) {
                                                    Text(strings.followBtn)
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val me = currentUser ?: return@OutlinedButton
                                                    scope.launch {
                                                        chatRepository.getOrCreateConversation(me, profile)
                                                            .onSuccess { convId -> onOpenChat(convId) }
                                                    }
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("profile_message_btn"),
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Text(strings.messageBtn)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isOwnProfile) {
                            item(key = "profile_tabs") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedTab == 0,
                                        onClick = { selectedTab = 0 },
                                        label = { Text(strings.postsCountLabel) }
                                    )
                                    FilterChip(
                                        selected = selectedTab == 1,
                                        onClick = { selectedTab = 1 },
                                        label = { Text(strings.savedTab) }
                                    )
                                }
                            }
                        }

                        if (!canViewPosts) {
                            item(key = "private_lock") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(44.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        strings.privateAccountLocked,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        strings.requestFollowDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            val listToShow = if (selectedTab == 1 && isOwnProfile) {
                                savedPosts
                            } else {
                                (postsState as? UiState.Success)?.data ?: emptyList()
                            }
                            if (listToShow.isEmpty()) {
                                item(key = "no_posts") {
                                    ZaraEmptyState(strings.noPostsYet, "")
                                }
                            } else {
                                val rows = listToShow.chunked(3)
                                items(rows) { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        row.forEach { post ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(ZaraBrandGradient)
                                                    .clickable { onOpenPostDetails(post.id) }
                                            ) {
                                                val thumb = post.mediaUrls.firstOrNull()
                                                if (!thumb.isNullOrBlank() && post.mediaType != "video") {
                                                    ZaraImage(thumb, post.caption, Modifier.fillMaxSize())
                                                } else {
                                                    Text(
                                                        post.caption.ifBlank { "Reel" },
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.align(Alignment.Center).padding(6.dp)
                                                    )
                                                }
                                            }
                                        }
                                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatColumn(count: String, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Text(count, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    currentUser: ZaraUser?,
    userRepository: UserRepository,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()
    var username by remember(currentUser) { mutableStateOf(currentUser?.username ?: "") }
    var displayName by remember(currentUser) { mutableStateOf(currentUser?.displayName ?: "") }
    var bio by remember(currentUser) { mutableStateOf(currentUser?.bio ?: "") }
    var website by remember(currentUser) { mutableStateOf(currentUser?.website ?: "") }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var saving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) avatarUri = it
    }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) coverUri = it
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.editProfile) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Change Avatar") }
                OutlinedButton(
                    onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f)
                ) { Text("Change Cover") }
            }
            OutlinedTextField(
                value = username,
                onValueChange = { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(24) },
                label = { Text(strings.usernameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text(strings.fullNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(200) },
                label = { Text(strings.bioLabel) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = website,
                onValueChange = { website = it.take(120) },
                label = { Text(strings.websiteLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (errorMsg != null) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val user = currentUser ?: return@Button
                    saving = true
                    scope.launch {
                        val res = userRepository.updateProfile(user, username, displayName, bio, website, avatarUri, coverUri)
                        saving = false
                        res.onSuccess { onSaved() }
                            .onFailure { errorMsg = it.localizedMessage }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                else Text(strings.confirmBtn)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListScreen(
    title: String,
    userIds: List<String>,
    userRepository: UserRepository,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val strings = zaraStrings
    var users by remember { mutableStateOf<List<ZaraUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(userIds) {
        loading = true
        userRepository.getUsersByIds(userIds).onSuccess { users = it }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        when {
            loading -> ZaraLoadingState(Modifier.padding(padding))
            users.isEmpty() -> ZaraEmptyState(strings.emptyGenericTitle, "", modifier = Modifier.padding(padding))
            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(users, key = { it.userId }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUserProfile(user.userId) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZaraAvatar(user.avatarUrl, user.displayName, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(user.displayName, fontWeight = FontWeight.Bold)
                            Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowRequestsScreen(
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val strings = zaraStrings
    val requests by sessionViewModel.incomingFollowRequests.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.followRequestsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        if (requests.isEmpty()) {
            ZaraEmptyState(strings.emptyGenericTitle, "", modifier = Modifier.padding(padding))
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(requests, key = { it.id }) { req ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZaraAvatar(
                                req.fromAvatarUrl,
                                req.fromUsername,
                                size = 44.dp,
                                modifier = Modifier.clickable { onOpenUserProfile(req.fromUserId) }
                            )
                            Spacer(Modifier.width(12.dp))
                            Text("@${req.fromUsername}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Button(onClick = { sessionViewModel.respondFollowRequest(req, true) }) {
                                Text(strings.acceptBtn)
                            }
                            Spacer(Modifier.width(6.dp))
                            OutlinedButton(onClick = { sessionViewModel.respondFollowRequest(req, false) }) {
                                Text(strings.rejectBtn)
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
fun SavedPostsScreen(
    currentUserId: String,
    feedRepository: FeedRepository,
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenReport: (String, String, String) -> Unit
) {
    val strings = zaraStrings
    var posts by remember { mutableStateOf<List<ZaraPost>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val likedIds by sessionViewModel.likedIds.collectAsStateWithLifecycle()
    val bookmarkedIds by sessionViewModel.bookmarkedIds.collectAsStateWithLifecycle()

    LaunchedEffect(currentUserId, bookmarkedIds) {
        feedRepository.getSavedPosts(currentUserId).onSuccess { posts = it }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.savedPostsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        when {
            loading -> ZaraLoadingState(Modifier.padding(padding))
            posts.isEmpty() -> ZaraEmptyState(strings.emptyGenericTitle, "", modifier = Modifier.padding(padding))
            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(posts, key = { it.id }) { post ->
                    PostCard(
                        post = post,
                        isLiked = post.id in likedIds,
                        isSaved = post.id in bookmarkedIds,
                        onAuthorClick = onOpenUserProfile,
                        onPostClick = onOpenPostDetails,
                        onLikeClick = { sessionViewModel.toggleLike(post) },
                        onCommentClick = onOpenComments,
                        onSaveClick = { sessionViewModel.toggleBookmark(post.id) },
                        onReportClick = { onOpenReport(it.id, "post", it.authorId) }
                    )
                }
            }
        }
    }
}
