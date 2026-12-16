package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.UserRepository
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.model.ZaraMessage
import com.example.model.ZaraUser
import com.example.ui.components.Media3VideoPlayer
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraImage
import com.example.ui.components.ZaraLoadingState
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.ZaraBrandGradient
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.ChatListViewModel
import com.example.ui.viewmodel.ZaraSessionViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    currentUserId: String,
    chatListViewModel: ChatListViewModel,
    sessionViewModel: ZaraSessionViewModel,
    userRepository: UserRepository,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val strings = zaraStrings
    val conversationsState by chatListViewModel.conversationsState.collectAsStateWithLifecycle()
    val currentProfileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val creators by userRepository.observeActiveCreators(30L)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val me = (currentProfileState as? UiState.Success)?.data
    val scope = rememberCoroutineScope()
    var showNewChatSheet by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.messagesTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_list_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showNewChatSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("new_chat_fab")
            ) {
                Icon(Icons.Default.AddComment, contentDescription = strings.newChat, tint = Color.White)
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        when (val state = conversationsState) {
            is UiState.Loading -> ZaraLoadingState(Modifier.padding(padding))
            is UiState.Error -> ZaraErrorState(state.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                val convs = state.data
                if (convs.isEmpty()) {
                    ZaraEmptyState(
                        title = strings.noChatsTitle,
                        description = strings.noChatsDesc,
                        actionLabel = strings.newChat,
                        onAction = { showNewChatSheet = true },
                        modifier = Modifier.padding(padding)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(convs, key = { it.id }) { conv ->
                            val otherId = conv.participantIds.firstOrNull { it != currentUserId } ?: ""
                            val otherName = conv.participantNames[otherId] ?: "ZARA User"
                            val otherAvatar = conv.participantAvatars[otherId] ?: ""
                            val unread = conv.unreadCounts[currentUserId] ?: 0L
                            val isOtherTyping = otherId in conv.typingUserIds

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenChat(conv.id) }
                                    .testTag("conversation_card_${conv.id}"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ZaraAvatar(avatarUrl = otherAvatar, displayName = otherName, size = 50.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = otherName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isOtherTyping) strings.typingLabel else conv.lastMessage.ifBlank { strings.newChat },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isOtherTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatTimestamp(conv.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (unread > 0L) {
                                            Spacer(Modifier.height(4.dp))
                                            Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                                Text("$unread", color = Color.White)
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
    }

    if (showNewChatSheet) {
        ModalBottomSheet(onDismissRequest = { showNewChatSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = strings.newChat,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(12.dp))
                val candidates = creators.filter { it.userId != currentUserId }
                if (candidates.isEmpty()) {
                    Text(
                        text = strings.noSearchResults,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(candidates, key = { it.userId }) { user: ZaraUser ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val currentMe = me ?: return@clickable
                                        scope.launch {
                                            chatListViewModel.startOrOpenChat(currentMe, user)
                                                .onSuccess { convId ->
                                                    showNewChatSheet = false
                                                    onOpenChat(convId)
                                                }
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ZaraAvatar(user.avatarUrl, user.displayName, size = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.displayName, fontWeight = FontWeight.Bold)
                                    Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatDetailsScreen(
    currentUserId: String,
    chatDetailViewModel: ChatDetailViewModel,
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenReport: (String, String, String) -> Unit
) {
    val strings = zaraStrings
    val conv by chatDetailViewModel.conversation.collectAsStateWithLifecycle()
    val messagesState by chatDetailViewModel.messagesState.collectAsStateWithLifecycle()
    val replyTarget by chatDetailViewModel.replyTarget.collectAsStateWithLifecycle()
    val currentProfileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val actor = (currentProfileState as? UiState.Success)?.data

    val otherId = conv?.participantIds?.firstOrNull { it != currentUserId } ?: ""
    val otherName = conv?.participantNames?.get(otherId) ?: "Chat"
    val otherAvatar = conv?.participantAvatars?.get(otherId) ?: ""
    val isOtherTyping = otherId.isNotBlank() && otherId in (conv?.typingUserIds ?: emptyList())

    var draftText by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedMessageMenu by remember { mutableStateOf<ZaraMessage?>(null) }
    val listState = rememberLazyListState()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            chatDetailViewModel.sendMessage(actor = actor, text = draftText, imageUri = uri)
            draftText = ""
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            chatDetailViewModel.sendMessage(actor = actor, text = draftText, videoUri = uri)
            draftText = ""
        }
    }

    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            chatDetailViewModel.markRead(messages)
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.clickable(enabled = otherId.isNotBlank()) {
                            onOpenUserProfile(otherId)
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZaraAvatar(avatarUrl = otherAvatar, displayName = otherName, size = 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = otherName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isOtherTyping) strings.typingLabel else strings.onlineLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOtherTyping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                },
                actions = {
                    if (otherId.isNotBlank()) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Chat Options")
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.blockUser) },
                                    leadingIcon = { Icon(Icons.Default.Block, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        chatDetailViewModel.blockOtherUser(otherId, otherName, onDone = onBack)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.reportLabel) },
                                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenReport(otherId, "user", otherId)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .imePadding()
            ) {
                HorizontalDivider()
                if (replyTarget != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${strings.replyingTo}: ${replyTarget?.text?.take(50) ?: ""}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { chatDetailViewModel.setReplyTarget(null) }) {
                            Icon(Icons.Default.Close, contentDescription = strings.cancelBtn)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("chat_attach_image_btn")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = strings.addPhotos)
                    }
                    IconButton(
                        onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.testTag("chat_attach_video_btn")
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = strings.addVideo)
                    }
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = {
                            draftText = it
                            chatDetailViewModel.setTyping(it.isNotBlank())
                        },
                        placeholder = { Text(strings.typeMessageHint) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                chatDetailViewModel.sendMessage(actor = actor, text = draftText)
                                draftText = ""
                                chatDetailViewModel.setTyping(false)
                            }
                        },
                        enabled = draftText.isNotBlank(),
                        modifier = Modifier.testTag("chat_send_btn")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (draftText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        when (val state = messagesState) {
            is UiState.Loading -> ZaraLoadingState(Modifier.padding(padding))
            is UiState.Error -> ZaraErrorState(state.message, modifier = Modifier.padding(padding))
            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    ZaraEmptyState(
                        title = strings.newChat,
                        description = strings.onboardingDesc2,
                        modifier = Modifier.padding(padding)
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.data, key = { it.id }) { msg ->
                            val isMine = msg.senderId == currentUserId
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                            ) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 18.dp,
                                            bottomStart = if (isMine) 18.dp else 4.dp,
                                            bottomEnd = if (isMine) 4.dp else 18.dp
                                        ),
                                        color = if (isMine) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .widthIn(max = 290.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .then(
                                                if (isMine) Modifier.background(ZaraBrandGradient)
                                                else Modifier
                                            )
                                            .combinedClickable(
                                                onClick = { selectedMessageMenu = msg },
                                                onLongClick = { selectedMessageMenu = msg }
                                            )
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            if (!msg.replyPreview.isNullOrBlank()) {
                                                Surface(
                                                    color = Color.Black.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.padding(bottom = 6.dp)
                                                ) {
                                                    Text(
                                                        text = msg.replyPreview,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }

                                            if (msg.deleted) {
                                                Text(
                                                    text = strings.messageDeleted,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontStyle = FontStyle.Italic,
                                                    color = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                if (msg.mediaUrl.isNotBlank() && msg.mediaType == "image") {
                                                    ZaraImage(
                                                        url = msg.mediaUrl,
                                                        contentDescription = "Chat Photo",
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(180.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                    )
                                                    if (msg.text.isNotBlank()) Spacer(Modifier.height(6.dp))
                                                } else if (msg.mediaUrl.isNotBlank() && msg.mediaType == "video") {
                                                    Media3VideoPlayer(
                                                        videoUrl = msg.mediaUrl,
                                                        isPlaying = false,
                                                        isMuted = true,
                                                        onToggleMute = {},
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(200.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                    )
                                                    if (msg.text.isNotBlank()) Spacer(Modifier.height(6.dp))
                                                }
                                                if (msg.text.isNotBlank()) {
                                                    Text(
                                                        text = msg.text,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }

                                            Spacer(Modifier.height(4.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = formatTimestamp(msg.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (isMine && otherId.isNotBlank() && otherId in msg.readBy) {
                                                    Icon(
                                                        Icons.Default.DoneAll,
                                                        contentDescription = strings.readLabel,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (msg.reactions.isNotEmpty()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 2.dp,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = msg.reactions.values.joinToString(" "),
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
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

    val activeMsg = selectedMessageMenu
    if (activeMsg != null) {
        ModalBottomSheet(onDismissRequest = { selectedMessageMenu = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(listOf("❤️", "🔥", "😂", "👏", "😍", "😢")) { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    chatDetailViewModel.react(activeMsg.id, emoji)
                                    selectedMessageMenu = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable {
                            chatDetailViewModel.setReplyTarget(activeMsg)
                            selectedMessageMenu = null
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.replyLabel, style = MaterialTheme.typography.bodyLarge)
                }
                if (activeMsg.senderId == currentUserId && !activeMsg.deleted) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable {
                                chatDetailViewModel.deleteMessage(activeMsg.id)
                                selectedMessageMenu = null
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            strings.deleteMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
