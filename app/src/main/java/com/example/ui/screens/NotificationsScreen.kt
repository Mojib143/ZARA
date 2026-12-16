package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.model.ZaraNotification
import com.example.ui.components.ZaraAvatar
import com.example.ui.components.ZaraEmptyState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraLoadingState
import com.example.ui.components.formatTimestamp
import com.example.ui.viewmodel.ZaraSessionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit,
    onOpenPostDetails: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onOpenFollowRequests: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    val strings = zaraStrings
    val context = LocalContext.current
    val notificationsState by sessionViewModel.notificationsState.collectAsStateWithLifecycle()

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.notificationsTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                },
                actions = {
                    TextButton(
                        onClick = { sessionViewModel.markAllNotificationsRead() },
                        modifier = Modifier.testTag("mark_all_read_btn")
                    ) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.markAllRead)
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
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.notifyMessages,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                            modifier = Modifier.testTag("enable_push_btn")
                        ) {
                            Text(strings.confirmBtn)
                        }
                    }
                }
            }

            when (val state = notificationsState) {
                is UiState.Loading -> ZaraLoadingState(Modifier.fillMaxSize())
                is UiState.Error -> ZaraErrorState(state.message, modifier = Modifier.fillMaxSize())
                is UiState.Success -> {
                    val itemsList = state.data
                    if (itemsList.isEmpty()) {
                        ZaraEmptyState(
                            title = strings.noNotificationsTitle,
                            description = strings.noNotificationsDesc,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(itemsList, key = { it.id }) { notif: ZaraNotification ->
                                val localizedAction = when (notif.type) {
                                    "like" -> strings.notifLiked
                                    "comment" -> strings.notifCommented
                                    "reply" -> strings.notifReplied
                                    "follow" -> strings.notifFollowed
                                    "follow_request" -> strings.notifFollowRequest
                                    "mention" -> strings.notifMentioned
                                    "story_reaction" -> strings.notifStoryReaction
                                    "message" -> strings.notifNewMessage
                                    else -> notif.message.ifBlank { strings.notifAlert }
                                }
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            when (notif.type) {
                                                "like", "comment", "reply", "mention" -> {
                                                    if (notif.targetId.isNotBlank()) onOpenPostDetails(notif.targetId)
                                                }
                                                "follow" -> onOpenUserProfile(notif.actorId)
                                                "follow_request" -> onOpenFollowRequests()
                                                "message" -> {
                                                    if (notif.targetId.isNotBlank()) onOpenChat(notif.targetId)
                                                }
                                                else -> onOpenUserProfile(notif.actorId)
                                            }
                                        }
                                        .testTag("notification_card_${notif.id}"),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (notif.read) MaterialTheme.colorScheme.surface
                                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ZaraAvatar(
                                            avatarUrl = notif.actorAvatarUrl,
                                            displayName = notif.actorUsername,
                                            size = 44.dp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = buildAnnotatedString {
                                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                        append("@${notif.actorUsername} ")
                                                    }
                                                    append(localizedAction)
                                                },
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            if (notif.message.isNotBlank() && notif.type in listOf("comment", "reply", "message", "alert")) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = notif.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = formatTimestamp(notif.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (!notif.read) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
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
    }
}
