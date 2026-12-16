package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraImage
import com.example.ui.components.ZaraLoadingState
import com.example.ui.theme.ZaraBrandGradient
import com.example.ui.viewmodel.ExploreViewModel
import com.example.ui.viewmodel.ZaraSessionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    exploreViewModel: ExploreViewModel,
    sessionViewModel: ZaraSessionViewModel,
    onOpenSearch: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenPostDetails: (String) -> Unit
) {
    val strings = zaraStrings
    val exploreState by exploreViewModel.exploreState.collectAsStateWithLifecycle()
    val followingIds by sessionViewModel.followingIds.collectAsStateWithLifecycle()
    val sentRequests by sessionViewModel.sentRequestIds.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(strings.exploreTitle, fontWeight = FontWeight.Bold) })

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clickable { onOpenSearch("") }
                .testTag("explore_search_bar"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = strings.searchPlaceholder)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = strings.searchPlaceholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        when (val state = exploreState) {
            is UiState.Loading -> ZaraLoadingState()
            is UiState.Error -> ZaraErrorState(state.message)
            is UiState.Success -> {
                val data = state.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (data.trendingHashtags.isNotEmpty()) {
                        item(key = "trending_tags") {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Text(
                                    text = strings.trendingHashtags,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(data.trendingHashtags, key = { it.tag }) { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.clickable { onOpenSearch("#${tag.tag}") }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.Tag,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "${tag.tag} (${tag.postsCount})",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (data.popularCreators.isNotEmpty()) {
                        item(key = "popular_creators") {
                            Column {
                                Text(
                                    text = strings.popularCreators,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(data.popularCreators, key = { it.userId }) { creator ->
                                        val isFollowing = creator.userId in followingIds
                                        val isRequested = creator.userId in sentRequests
                                        Card(
                                            modifier = Modifier
                                                .width(154.dp)
                                                .clickable { onOpenUserProfile(creator.userId) }
                                                .testTag("creator_card_${creator.userId}"),
                                            shape = RoundedCornerShape(20.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                ZaraAvatar(
                                                    avatarUrl = creator.avatarUrl,
                                                    displayName = creator.displayName,
                                                    size = 56.dp
                                                )
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = creator.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "@${creator.username}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                                Spacer(Modifier.height(10.dp))
                                                if (isFollowing || isRequested) {
                                                    OutlinedButton(
                                                        onClick = { sessionViewModel.followOrUnfollow(creator) },
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            if (isFollowing) strings.followingBtn else strings.requestedBtn,
                                                            maxLines = 1
                                                        )
                                                    }
                                                } else {
                                                    Button(
                                                        onClick = { sessionViewModel.followOrUnfollow(creator) },
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(strings.followBtn, maxLines = 1)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "trending_posts_header") {
                        Text(
                            text = strings.trendingPosts,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    if (data.trendingPosts.isEmpty()) {
                        item(key = "explore_empty") {
                            ZaraEmptyState(strings.emptyGenericTitle, strings.emptyFeedDesc)
                        }
                    } else {
                        val rows = data.trendingPosts.chunked(3)
                        items(rows) { rowPosts ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowPosts.forEach { post ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(ZaraBrandGradient)
                                            .clickable { onOpenPostDetails(post.id) }
                                    ) {
                                        val thumb = post.mediaUrls.firstOrNull()
                                        if (!thumb.isNullOrBlank() && post.mediaType != "video") {
                                            ZaraImage(
                                                url = thumb,
                                                contentDescription = post.caption,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                text = post.caption.ifBlank { "@${post.authorUsername}" },
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 4,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .align(Alignment.Center)
                                                    .padding(8.dp)
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowPosts.size) {
                                    Spacer(Modifier.weight(1f))
                                }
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
fun SearchScreen(
    initialQuery: String,
    exploreViewModel: ExploreViewModel,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenPostDetails: (String) -> Unit
) {
    val strings = zaraStrings
    val query by exploreViewModel.searchQuery.collectAsStateWithLifecycle()
    val results by exploreViewModel.searchResults.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Creators, 1 = Posts, 2 = Tags

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            exploreViewModel.updateQuery(initialQuery)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { exploreViewModel.updateQuery(it) },
                        placeholder = { Text(strings.searchPlaceholder) },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { exploreViewModel.updateQuery("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_query_input")
                    )
                },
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(strings.usersTab, strings.postsTab, strings.tagsTab).forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(label) }
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    if (results.users.isEmpty()) {
                        ZaraEmptyState(strings.noSearchResults, "")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(results.users, key = { it.userId }) { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenUserProfile(user.userId) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ZaraAvatar(user.avatarUrl, user.displayName, size = 46.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(user.displayName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "@${user.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (results.posts.isEmpty()) {
                        ZaraEmptyState(strings.noSearchResults, "")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(results.posts, key = { it.id }) { post ->
                                Box(
                                    modifier = Modifier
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
                                            post.caption.ifBlank { "@${post.authorUsername}" },
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 3,
                                            modifier = Modifier.align(Alignment.Center).padding(6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (results.hashtags.isEmpty()) {
                        ZaraEmptyState(strings.noSearchResults, "")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(results.hashtags, key = { it.tag }) { tag ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            exploreViewModel.updateQuery("#${tag.tag}")
                                            selectedTab = 1
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("#${tag.tag}", fontWeight = FontWeight.Bold)
                                    Text(
                                        "${tag.postsCount} ${strings.postsCountLabel}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
