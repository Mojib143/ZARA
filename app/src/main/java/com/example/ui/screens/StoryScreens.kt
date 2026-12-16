package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.firebase.ChatRepository
import com.example.data.firebase.UserRepository
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.model.ZaraUser
import com.example.ui.components.Media3VideoPlayer
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraImage
import com.example.ui.viewmodel.ZaraSessionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerScreen(
    authorId: String,
    currentUserId: String,
    sessionViewModel: ZaraSessionViewModel,
    userRepository: UserRepository,
    chatRepository: ChatRepository,
    onClose: () -> Unit
) {
    val strings = zaraStrings
    val allStories by sessionViewModel.storiesState.collectAsStateWithLifecycle()
    val currentProfileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val currentUser = (currentProfileState as? UiState.Success)?.data
    val authorStories = remember(allStories, authorId) {
        allStories.filter { it.authorId == authorId }
    }

    var index by remember { mutableIntStateOf(0) }
    var progress by remember { mutableStateOf(0f) }
    var muted by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var showViewers by remember { mutableStateOf(false) }
    var viewerUsers by remember { mutableStateOf<List<ZaraUser>>(emptyList()) }
    val scope = rememberCoroutineScope()

    if (authorStories.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            ZaraEmptyState(
                title = strings.storyExpired,
                description = "",
                actionLabel = strings.backBtn,
                onAction = onClose
            )
        }
        return
    }

    val safeIndex = index.coerceIn(0, authorStories.lastIndex)
    val story = authorStories[safeIndex]

    LaunchedEffect(story.id) {
        sessionViewModel.markStoryViewed(story.id)
        progress = 0f
        val durationMs = if (story.storyType == "video") 12000L else 5000L
        val steps = 50
        repeat(steps) {
            delay(durationMs / steps)
            progress = (it + 1) / steps.toFloat()
        }
        if (safeIndex < authorStories.lastIndex) {
            index += 1
        } else {
            onClose()
        }
    }

    val bgColor = remember(story.backgroundHex) {
        try {
            Color(android.graphics.Color.parseColor(story.backgroundHex))
        } catch (_: Exception) {
            Color(0xFF6C2BD9)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (story.storyType == "text") bgColor else Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        when (story.storyType) {
            "video" -> Media3VideoPlayer(
                videoUrl = story.mediaUrl,
                isPlaying = true,
                isMuted = muted,
                onToggleMute = { muted = !muted },
                modifier = Modifier.fillMaxSize()
            )
            "image" -> ZaraImage(
                url = story.mediaUrl,
                contentDescription = story.textContent,
                modifier = Modifier.fillMaxSize()
            )
            else -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = story.textContent,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Tap left/right edges to navigate stories
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable { if (safeIndex > 0) index -= 1 }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable {
                        if (safeIndex < authorStories.lastIndex) index += 1 else onClose()
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                authorStories.forEachIndexed { idx, _ ->
                    val p = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { p },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(CircleShape),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.35f)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZaraAvatar(
                    avatarUrl = story.authorAvatarUrl,
                    displayName = story.authorUsername,
                    size = 38.dp
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "@${story.authorUsername}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_story_btn")) {
                    Icon(Icons.Default.Close, contentDescription = strings.backBtn, tint = Color.White)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (story.authorId == currentUserId) {
                OutlinedButton(
                    onClick = {
                        showViewers = true
                        scope.launch {
                            userRepository.getUsersByIds(story.viewerIds).onSuccess { viewerUsers = it }
                        }
                    },
                    modifier = Modifier.testTag("story_viewers_btn")
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("${story.viewerIds.size} ${strings.viewersLabel}", color = Color.White)
                }
            } else {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it.take(300) },
                    placeholder = { Text(strings.storyReplyHint, color = Color.White.copy(alpha = 0.7f)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val me = currentUser ?: return@IconButton
                        if (replyText.isNotBlank()) {
                            val txt = replyText
                            replyText = ""
                            scope.launch {
                                val targetUser = userRepository.getUsersByIds(listOf(story.authorId)).getOrNull()?.firstOrNull()
                                if (targetUser != null) {
                                    chatRepository.getOrCreateConversation(me, targetUser).onSuccess { convId ->
                                        chatRepository.sendMessage(
                                            conversationId = convId,
                                            participantIds = listOf(me.userId, targetUser.userId).sorted(),
                                            text = "Replied to story: $txt"
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.replyLabel, tint = Color.White)
                }
                IconButton(
                    onClick = { sessionViewModel.reactToStory(story) },
                    modifier = Modifier.testTag("story_react_btn")
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = strings.likeLabel, tint = Color(0xFFEC4899))
                }
            }
        }
    }

    if (showViewers) {
        ModalBottomSheet(onDismissRequest = { showViewers = false }) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(strings.viewersLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                if (viewerUsers.isEmpty()) {
                    Text(strings.emptyGenericTitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    viewerUsers.forEach { viewer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZaraAvatar(viewer.avatarUrl, viewer.displayName, size = 38.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("@${viewer.username}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryCreationScreen(
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onCreated: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()
    var textContent by remember { mutableStateOf("") }
    val colors = listOf("#6C2BD9", "#2563EB", "#EC4899", "#1E1B2E")
    var selectedHex by remember { mutableStateOf(colors.first()) }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var privacy by remember { mutableStateOf("everyone") }
    var publishing by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) { videoUri = null; imageUri = uri } }
    )
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) { imageUri = null; videoUri = uri } }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.createStoryTitle) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (imageUri != null) {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "Story preview",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                OutlinedTextField(
                    value = textContent,
                    onValueChange = { textContent = it.take(500) },
                    placeholder = { Text(strings.storyTextHint) },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_text_input")
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colors.forEach { hex ->
                    val c = Color(android.graphics.Color.parseColor(hex))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (selectedHex == hex) 3.dp else 0.dp,
                                color = MaterialTheme.colorScheme.onBackground,
                                shape = CircleShape
                            )
                            .clickable { selectedHex = hex }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addPhotos)
                }
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addVideo)
                }
            }

            Text(strings.storyPrivacyLabel, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = privacy == "everyone",
                    onClick = { privacy = "everyone" },
                    label = { Text(strings.privacyEveryone) }
                )
                FilterChip(
                    selected = privacy == "followers",
                    onClick = { privacy = "followers" },
                    label = { Text(strings.privacyFollowers) }
                )
            }

            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    if (textContent.isBlank() && imageUri == null && videoUri == null) return@Button
                    publishing = true
                    scope.launch {
                        val res = sessionViewModel.createStory(
                            textContent = textContent,
                            backgroundHex = selectedHex,
                            imageUri = imageUri,
                            videoUri = videoUri,
                            privacy = privacy
                        )
                        publishing = false
                        res.onSuccess { onCreated() }
                    }
                },
                enabled = !publishing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("publish_story_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (publishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(strings.publishStory, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
