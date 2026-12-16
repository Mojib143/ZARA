package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.AuthHelper
import com.example.data.firebase.NotificationRepository
import com.example.data.firebase.UserRepository
import com.example.data.preferences.PreferencesRepository
import com.example.localization.AppLanguage
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.model.ZaraUserSettings
import com.example.ui.components.ZaraEmptyState
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ZaraSessionViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    sessionViewModel: ZaraSessionViewModel,
    userRepository: UserRepository,
    onBack: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onOpenSavedPosts: () -> Unit,
    onOpenFollowRequests: () -> Unit,
    onOpenPrivacySettings: () -> Unit,
    onOpenLanguageSettings: () -> Unit,
    onOpenThemeSettings: () -> Unit,
    onOpenBlockedAccounts: () -> Unit,
    onOpenHelpSupport: () -> Unit,
    onSignedOut: () -> Unit
) {
    val strings = zaraStrings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val profileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val currentUser = (profileState as? UiState.Success)?.data

    var showDeactivateDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.settingsTitle, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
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
            if (statusNotice != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(statusNotice ?: "", modifier = Modifier.padding(12.dp))
                }
            }

            SectionHeader(strings.accountSection)
            SettingsRowCard(Icons.Default.Edit, strings.editProfile, "settings_edit_profile", onClick = onOpenEditProfile)
            SettingsRowCard(Icons.Default.Bookmark, strings.savedPostsTitle, "settings_saved_posts", onClick = onOpenSavedPosts)
            SettingsRowCard(Icons.Default.PersonAdd, strings.followRequestsTitle, "settings_follow_requests", onClick = onOpenFollowRequests)

            SectionHeader(strings.preferencesSection)
            SettingsRowCard(Icons.Default.Language, strings.languageSettingsTitle, "settings_language", onClick = onOpenLanguageSettings)
            SettingsRowCard(Icons.Default.DarkMode, strings.themeSettingsTitle, "settings_theme", onClick = onOpenThemeSettings)

            SectionHeader(strings.privacySafetySection)
            SettingsRowCard(Icons.Default.Lock, strings.privacySettingsTitle, "settings_privacy", onClick = onOpenPrivacySettings)
            SettingsRowCard(Icons.Default.Block, strings.blockedAccountsTitle, "settings_blocked", onClick = onOpenBlockedAccounts)

            SectionHeader(strings.supportLegalSection)
            SettingsRowCard(Icons.Default.Help, strings.helpSupportTitle, "settings_help", onClick = onOpenHelpSupport)
            SettingsRowCard(Icons.Default.Download, strings.downloadDataTitle, "settings_export_data") {
                scope.launch {
                    userRepository.exportAccountDataJson()
                        .onSuccess { json ->
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TEXT, json)
                                putExtra(Intent.EXTRA_SUBJECT, "ZARA Account Data Export")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, strings.downloadDataTitle))
                        }
                        .onFailure { statusNotice = it.localizedMessage }
                }
            }
            SettingsRowCard(Icons.Default.PauseCircle, strings.deactivateAccountTitle, "settings_deactivate") {
                showDeactivateDialog = true
            }
            SettingsRowCard(
                icon = Icons.Default.DeleteForever,
                title = strings.deleteAccountTitle,
                tag = "settings_delete_account",
                isDestructive = true
            ) {
                showDeleteDialog = true
            }

            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = {
                    AuthHelper.signOut(credentialManager, scope, onSignedOut)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_btn"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.signOutBtn, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showDeactivateDialog) {
        AlertDialog(
            onDismissRequest = { showDeactivateDialog = false },
            title = { Text(strings.deactivateAccountTitle) },
            text = { Text(strings.requestFollowDesc) },
            confirmButton = {
                Button(onClick = {
                    showDeactivateDialog = false
                    scope.launch {
                        userRepository.deactivateAccount().onSuccess {
                            AuthHelper.signOut(credentialManager, scope, onSignedOut)
                        }
                    }
                }) { Text(strings.confirmBtn) }
            },
            dismissButton = {
                TextButton(onClick = { showDeactivateDialog = false }) { Text(strings.cancelBtn) }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(strings.deleteAccountTitle) },
            text = { Text(strings.downloadDataDesc) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showDeleteDialog = false
                        val uname = currentUser?.username ?: ""
                        scope.launch {
                            userRepository.deleteAccountData(uname)
                                .onSuccess { AuthHelper.signOut(credentialManager, scope, onSignedOut) }
                                .onFailure { statusNotice = it.localizedMessage }
                        }
                    }
                ) { Text(strings.confirmBtn) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(strings.cancelBtn) }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsRowCard(
    icon: ImageVector,
    title: String,
    tag: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    currentUserId: String,
    sessionViewModel: ZaraSessionViewModel,
    userRepository: UserRepository,
    onBack: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()
    val savedSettings by sessionViewModel.userSettings.collectAsStateWithLifecycle()
    val s = savedSettings ?: ZaraUserSettings(userId = currentUserId)

    fun save(updated: ZaraUserSettings) {
        scope.launch { userRepository.updateUserSettings(updated) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.privacySettingsTitle) },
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
            Card(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.privateAccountToggle, fontWeight = FontWeight.Bold)
                        Text(
                            strings.privateAccountDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = s.privateAccount,
                        onCheckedChange = { save(s.copy(privateAccount = it)) },
                        modifier = Modifier.testTag("private_account_switch")
                    )
                }
            }

            Text(strings.storyPrivacyLabel, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = s.storyPrivacy == "everyone",
                    onClick = { save(s.copy(storyPrivacy = "everyone")) },
                    label = { Text(strings.privacyEveryone) }
                )
                FilterChip(
                    selected = s.storyPrivacy == "followers",
                    onClick = { save(s.copy(storyPrivacy = "followers")) },
                    label = { Text(strings.privacyFollowers) }
                )
            }

            Text(strings.chatPrivacyLabel, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("everyone" to strings.privacyEveryone, "followers" to strings.privacyFollowers).forEach { (key, label) ->
                    FilterChip(
                        selected = s.chatPrivacy == key,
                        onClick = { save(s.copy(chatPrivacy = key)) },
                        label = { Text(label) }
                    )
                }
            }

            SectionHeader(strings.notificationPrefsTitle)
            ToggleCard(strings.notifyLikes, s.notifyLikes) { save(s.copy(notifyLikes = it)) }
            ToggleCard(strings.notifyComments, s.notifyComments) { save(s.copy(notifyComments = it)) }
            ToggleCard(strings.notifyFollows, s.notifyFollows) { save(s.copy(notifyFollows = it)) }
            ToggleCard(strings.notifyMessages, s.notifyMessages) { save(s.copy(notifyMessages = it)) }
        }
    }
}

@Composable
private fun ToggleCard(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsScreen(
    currentLanguage: AppLanguage,
    preferencesRepository: PreferencesRepository,
    userRepository: UserRepository,
    currentSettings: ZaraUserSettings?,
    onBack: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.languageSettingsTitle) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppLanguage.entries.forEach { lang ->
                val selected = lang == currentLanguage
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                preferencesRepository.setLanguage(lang)
                                currentSettings?.let {
                                    userRepository.updateUserSettings(it.copy(languageCode = lang.code))
                                }
                            }
                        }
                        .testTag("settings_lang_${lang.code}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lang.nativeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(lang.englishLabel, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(
                            if (selected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                            contentDescription = lang.englishLabel,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsScreen(
    currentTheme: ThemeMode,
    preferencesRepository: PreferencesRepository,
    userRepository: UserRepository,
    currentSettings: ZaraUserSettings?,
    onBack: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()
    val options = listOf(
        Triple(ThemeMode.SYSTEM, strings.themeSystem, strings.themeSystemDesc),
        Triple(ThemeMode.LIGHT, strings.themeLight, strings.themeLightDesc),
        Triple(ThemeMode.DARK, strings.themeDark, strings.themeDarkDesc)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.themeSettingsTitle) },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            options.forEach { (mode, title, desc) ->
                val selected = mode == currentTheme
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            scope.launch {
                                preferencesRepository.setThemeMode(mode)
                                currentSettings?.let {
                                    userRepository.updateUserSettings(it.copy(themeMode = mode.key))
                                }
                            }
                        }
                        .testTag("settings_theme_${mode.key}"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(desc, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(
                            if (selected) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                            contentDescription = title,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedAccountsScreen(
    sessionViewModel: ZaraSessionViewModel,
    onBack: () -> Unit
) {
    val strings = zaraStrings
    val blocked by sessionViewModel.blockedUsers.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.blockedAccountsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backBtn)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        if (blocked.isEmpty()) {
            ZaraEmptyState(strings.noBlockedAccounts, "", modifier = Modifier.padding(padding))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(blocked, key = { it.id }) { block ->
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "@${block.blockedUsername.ifBlank { block.blockedId }}",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(onClick = { sessionViewModel.unblockUser(block.blockedId) }) {
                                Text(strings.unblockUser)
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
fun ReportContentScreen(
    targetId: String,
    targetType: String,
    targetOwnerId: String,
    notificationRepository: NotificationRepository,
    onBack: () -> Unit
) {
    val strings = zaraStrings
    val scope = rememberCoroutineScope()
    val reasons = listOf(
        "Spam or misleading",
        "Harassment or bullying",
        "Hate speech or discrimination",
        "Nudity or child safety violation",
        "Impersonation",
        "Violence or dangerous content"
    )
    var selectedReason by remember { mutableStateOf(reasons.first()) }
    var details by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.reportContentTitle) },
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (submitted) {
                ZaraEmptyState(
                    title = strings.reportSubmitted,
                    description = strings.guidelinesTitle,
                    actionLabel = strings.backBtn,
                    onAction = onBack
                )
            } else {
                Text(strings.reportReasonLabel, fontWeight = FontWeight.Bold)
                reasons.forEach { reason ->
                    val active = reason == selectedReason
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedReason = reason },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(reason, modifier = Modifier.weight(1f))
                            Icon(
                                if (active) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                contentDescription = reason,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it.take(1000) },
                    label = { Text(strings.reportDetailsHint) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error)
                }
                Button(
                    onClick = {
                        submitting = true
                        scope.launch {
                            val res = notificationRepository.submitReport(
                                targetId = targetId,
                                targetType = targetType,
                                targetOwnerId = targetOwnerId,
                                reason = selectedReason,
                                details = details
                            )
                            submitting = false
                            res.onSuccess { submitted = true }
                                .onFailure { errorMsg = it.localizedMessage }
                        }
                    },
                    enabled = !submitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_report_btn"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(strings.submitReport, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportScreen(
    currentLanguage: AppLanguage,
    onBack: () -> Unit
) {
    val strings = zaraStrings
    val isHindi = currentLanguage == AppLanguage.HINDI

    val sections = if (isHindi) {
        listOf(
            strings.privacyPolicyTitle to "ZARA भारत के डिजिटल व्यक्तिगत डेटा संरक्षण (DPDP) अधिनियम 2023 का पालन करता है। आप किसी भी समय सेटिंग्स से अपना डेटा JSON के रूप में डाउनलोड कर सकते हैं या अपना खाता स्थायी रूप से हटा सकते हैं। हम आपकी निजी जानकारी किसी तीसरे पक्ष को नहीं बेचते।",
            strings.termsTitle to "ZARA का उपयोग करने के लिए आपकी आयु कम से कम 13 वर्ष होनी चाहिए। केवल वही सामग्री साझा करें जिसके अधिकार आपके पास हैं। दुरुपयोग या स्पैम करने पर खाता निलंबित किया जा सकता है।",
            strings.guidelinesTitle to "दयालु और रचनात्मक रहें। उत्पीड़न, नफ़रत फैलाने वाले भाषण, प्रतिरूपण और हिंसा पर सख्त प्रतिबंध है। किसी भी संदिग्ध सामग्री की तुरंत रिपोर्ट करें।",
            strings.childSafetyTitle to "बाल यौन शोषण (CSAE) के प्रति ZARA की शून्य-सहिष्णुता नीति है। ऐसे किसी भी कंटेंट की तुरंत रिपोर्ट करें — मॉडरेशन टीम द्वारा इसे स्थायी रूप से हटाया जाता है।"
        )
    } else {
        listOf(
            strings.privacyPolicyTitle to "ZARA complies with India's Digital Personal Data Protection (DPDP) Act 2023. You have full rights to export your account data in JSON format or permanently delete your profile and associated records anytime from Settings. ZARA never sells personal user data.",
            strings.termsTitle to "You must be at least 13 years old (or the applicable minimum age in your jurisdiction) to use ZARA. Only upload content you own or have rights to share. Spam, scraping, and impersonation result in account suspension.",
            strings.guidelinesTitle to "Keep ZARA creative, respectful, and inclusive. Harassment, hate speech, non-consensual media, and misinformation are prohibited. Use the in-app Report button on any post, comment, or profile.",
            strings.childSafetyTitle to "ZARA enforces a strict zero-tolerance policy against Child Sexual Abuse and Exploitation (CSAE). Any suspected violation is immediately escalated, removed, and the offending account permanently banned."
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.helpSupportTitle) },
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
            sections.forEach { (heading, body) ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(heading, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
