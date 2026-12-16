package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.ui.components.Media3VideoPlayer
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraImage
import com.example.ui.components.ZaraLoadingState
import com.example.ui.theme.ZaraPink
import com.example.ui.viewmodel.ZaraSessionViewModel

@Composable
fun ReelsScreen(
    sessionViewModel: ZaraSessionViewModel,
    onOpenComments: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenCreateReel: () -> Unit
) {
    val strings = zaraStrings
    val reelsState by sessionViewModel.reelsState.collectAsStateWithLifecycle()
    val likedIds by sessionViewModel.likedIds.collectAsStateWithLifecycle()
    val followingIds by sessionViewModel.followingIds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var muted by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        when (val state = reelsState) {
            is UiState.Loading -> ZaraLoadingState()
            is UiState.Error -> ZaraErrorState(state.message)
            is UiState.Success -> {
                val reels = state.data
                if (reels.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        ZaraEmptyState(
                            title = strings.emptyReelsTitle,
                            description = strings.emptyReelsDesc,
                            actionLabel = strings.navCreate,
                            onAction = onOpenCreateReel
                        )
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { reels.size })
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val reel = reels[page]
                        val isVisible = pagerState.currentPage == page
                        val isLiked = reel.id in likedIds

                        LaunchedEffect(isVisible, reel.id) {
                            if (isVisible) {
                                sessionViewModel.incrementReelView(reel.id)
                            }
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            val mediaUrl = reel.mediaUrls.firstOrNull().orEmpty()
                            if (reel.mediaType == "video" && mediaUrl.isNotBlank()) {
                                Media3VideoPlayer(
                                    videoUrl = mediaUrl,
                                    isPlaying = isVisible,
                                    isMuted = muted,
                                    onToggleMute = { muted = !muted },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (mediaUrl.isNotBlank()) {
                                ZaraImage(
                                    url = mediaUrl,
                                    contentDescription = reel.caption,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFF4C1D95), Color(0xFF1E1B2E))
                                            )
                                        )
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                                        )
                                    )
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.clickable { onOpenUserProfile(reel.authorId) }
                                    ) {
                                        ZaraAvatar(
                                            avatarUrl = reel.authorAvatarUrl,
                                            displayName = reel.authorUsername,
                                            size = 38.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "@${reel.authorUsername}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (reel.authorId !in followingIds) {
                                            Spacer(Modifier.width(10.dp))
                                            OutlinedButton(
                                                onClick = { onOpenUserProfile(reel.authorId) },
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(strings.followBtn, color = Color.White)
                                            }
                                        }
                                    }
                                    if (reel.caption.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = reel.caption,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Visibility,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${reel.viewsCount} ${strings.viewsLabel}",
                                            color = Color.White.copy(alpha = 0.8f),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        IconButton(
                                            onClick = { sessionViewModel.toggleLike(reel) },
                                            modifier = Modifier.testTag("reel_like_btn_${reel.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                                contentDescription = strings.likeLabel,
                                                tint = if (isLiked) ZaraPink else Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                        }
                                        Text("${reel.likesCount}", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        IconButton(onClick = { onOpenComments(reel.id) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                                contentDescription = strings.commentLabel,
                                                tint = Color.White,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                        Text("${reel.commentsCount}", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "Watch @${reel.authorUsername}'s Reel on ZARA")
                                            }
                                            context.startActivity(Intent.createChooser(intent, strings.shareLabel))
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = strings.shareLabel,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenCreateReel,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .testTag("upload_reel_fab"),
            containerColor = MaterialTheme.colorScheme.primary
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.navCreate)
        }
    }
}
