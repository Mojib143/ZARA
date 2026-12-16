package com.example.ui.navigation

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.firebase.ZaraAppContainer
import com.example.data.firebase.authStateFlow
import com.example.data.preferences.AppPreferences
import com.example.localization.AppLanguage
import com.example.localization.zaraStrings
import com.example.model.UiState
import com.example.ui.components.ZaraErrorState
import com.example.ui.components.ZaraLoadingState
import com.example.ui.screens.BlockedAccountsScreen
import com.example.ui.screens.ChatDetailsScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.CommentsScreen
import com.example.ui.screens.CreatePostScreen
import com.example.ui.screens.EditProfileScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FollowListScreen
import com.example.ui.screens.FollowRequestsScreen
import com.example.ui.screens.ForgotPasswordScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.LanguageSelectionScreen
import com.example.ui.screens.LanguageSettingsScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.OtpVerificationScreen
import com.example.ui.screens.PostDetailsScreen
import com.example.ui.screens.PrivacySettingsScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.ReelsScreen
import com.example.ui.screens.ReportContentScreen
import com.example.ui.screens.SavedPostsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StoryCreationScreen
import com.example.ui.screens.StoryViewerScreen
import com.example.ui.screens.ThemeSelectionScreen
import com.example.ui.screens.ThemeSettingsScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.ChatListViewModel
import com.example.ui.viewmodel.ExploreViewModel
import com.example.ui.viewmodel.PostDetailViewModel
import com.example.ui.viewmodel.UserProfileViewModel
import com.example.ui.viewmodel.ZaraSessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private data class TopTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun ZaraNavigationRoot(
    container: ZaraAppContainer,
    prefs: AppPreferences
) {
    val authUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    var splashDone by remember { mutableStateOf(false) }

    if (!splashDone) {
        SplashScreen(onFinished = { splashDone = true })
        return
    }

    val user = authUser
    if (user == null) {
        PreAuthNavHost(container = container, prefs = prefs)
    } else {
        key(user.uid) {
            AuthenticatedZaraApp(
                uid = user.uid,
                container = container,
                prefs = prefs
            )
        }
    }
}

@Composable
private fun PreAuthNavHost(
    container: ZaraAppContainer,
    prefs: AppPreferences
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val startDestination: Any = if (prefs.onboardingCompleted) LoginRoute(false) else LanguageSelectRoute

    NavHost(navController = navController, startDestination = startDestination) {
        composable<LanguageSelectRoute> {
            LanguageSelectionScreen(
                selectedLanguage = prefs.language,
                onSelectLanguage = { lang ->
                    scope.launch { container.preferencesRepository.setLanguage(lang) }
                },
                onContinue = { navController.navigate(ThemeSelectRoute) }
            )
        }
        composable<ThemeSelectRoute> {
            ThemeSelectionScreen(
                selectedTheme = prefs.themeMode,
                onSelectTheme = { mode ->
                    scope.launch { container.preferencesRepository.setThemeMode(mode) }
                },
                onContinue = { navController.navigate(OnboardingRoute) }
            )
        }
        composable<OnboardingRoute> {
            OnboardingScreen(
                onFinish = {
                    scope.launch {
                        container.preferencesRepository.setOnboardingCompleted(true)
                        navController.navigate(LoginRoute(false)) {
                            popUpTo(LanguageSelectRoute) { inclusive = true }
                        }
                    }
                }
            )
        }
        composable<LoginRoute> { entry ->
            val args = entry.toRoute<LoginRoute>()
            var registerMode by remember { mutableStateOf(args.registerMode) }
            LoginScreen(
                isRegistrationMode = registerMode,
                onToggleMode = { registerMode = !registerMode },
                onOpenPhoneOtp = { navController.navigate(OtpVerificationRoute) },
                onOpenRecovery = { navController.navigate(ForgotPasswordRoute) },
                onAuthSuccess = {
                    scope.launch { container.preferencesRepository.setOnboardingCompleted(true) }
                }
            )
        }
        composable<OtpVerificationRoute> {
            OtpVerificationScreen(
                onBack = { navController.popBackStack() },
                onContinueGoogle = { navController.popBackStack() }
            )
        }
        composable<ForgotPasswordRoute> {
            ForgotPasswordScreen(
                onBack = { navController.popBackStack() },
                onContinueGoogle = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun AuthenticatedZaraApp(
    uid: String,
    container: ZaraAppContainer,
    prefs: AppPreferences
) {
    val sessionViewModel: ZaraSessionViewModel = viewModel(
        key = "session_$uid",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                ZaraSessionViewModel(
                    currentUserId = uid,
                    userRepository = container.userRepository,
                    feedRepository = container.feedRepository,
                    notificationRepository = container.notificationRepository
                ) as T
        }
    )

    LaunchedEffect(uid) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (!token.isNullOrBlank()) {
                container.userRepository.saveFcmToken(token)
            }
        } catch (e: Exception) {
            Log.d("ZaraNav", "FCM token fetch skipped: ${e.message}")
        }
    }

    val profileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()

    when (val state = profileState) {
        is UiState.Loading -> ZaraLoadingState()
        is UiState.Error -> ZaraErrorState(message = state.message)
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                ProfileSetupScreen(
                    userRepository = container.userRepository,
                    languageCode = prefs.language.code,
                    themeMode = prefs.themeMode.key,
                    onProfileCreated = {}
                )
            } else {
                AuthenticatedNavScaffold(
                    uid = uid,
                    container = container,
                    prefs = prefs,
                    sessionViewModel = sessionViewModel
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNavScaffold(
    uid: String,
    container: ZaraAppContainer,
    prefs: AppPreferences,
    sessionViewModel: ZaraSessionViewModel
) {
    val strings = zaraStrings
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val notificationsState by sessionViewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotifications = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
    val followingIds by sessionViewModel.followingIds.collectAsStateWithLifecycle()
    val followerIds by sessionViewModel.followerIds.collectAsStateWithLifecycle()
    val currentProfileState by sessionViewModel.currentProfile.collectAsStateWithLifecycle()
    val currentUser = (currentProfileState as? UiState.Success)?.data
    val userSettings by sessionViewModel.userSettings.collectAsStateWithLifecycle()

    val tabs = listOf(
        TopTab(HomeRoute, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "tab_home"),
        TopTab(ExploreRoute, strings.navExplore, Icons.Filled.Explore, Icons.Outlined.Explore, "tab_explore"),
        TopTab(CreatePostRoute, strings.navCreate, Icons.Filled.AddBox, Icons.Outlined.AddBox, "tab_create"),
        TopTab(ReelsRoute, strings.navReels, Icons.Filled.Movie, Icons.Outlined.Movie, "tab_reels"),
        TopTab(MyProfileRoute, strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person, "tab_profile")
    )

    val isTopLevel = currentDest?.let { dest ->
        dest.hasRoute(HomeRoute::class) ||
            dest.hasRoute(ExploreRoute::class) ||
            dest.hasRoute(CreatePostRoute::class) ||
            dest.hasRoute(ReelsRoute::class) ||
            dest.hasRoute(MyProfileRoute::class)
    } ?: true

    fun navigateTopTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp && isTopLevel

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Spacer(Modifier.weight(0.2f))
                    tabs.forEach { tab ->
                        val selected = currentDest?.hasRoute(tab.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                bottomBar = {
                    if (isTopLevel && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentDest?.hasRoute(tab.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute
                    ) {
                        composable<HomeRoute> {
                            HomeFeedScreen(
                                sessionViewModel = sessionViewModel,
                                unreadNotificationCount = unreadNotifications,
                                onOpenNotifications = { navController.navigate(NotificationsRoute) },
                                onOpenMessages = { navController.navigate(ChatListRoute) },
                                onOpenStoryViewer = { authorId -> navController.navigate(StoryViewerRoute(authorId)) },
                                onOpenCreateStory = { navController.navigate(CreateStoryRoute) },
                                onOpenCreatePost = { navigateTopTab(CreatePostRoute) },
                                onOpenPostDetails = { postId -> navController.navigate(PostDetailsRoute(postId)) },
                                onOpenComments = { postId -> navController.navigate(CommentsRoute(postId)) },
                                onOpenUserProfile = { userId ->
                                    if (userId == uid) navigateTopTab(MyProfileRoute)
                                    else navController.navigate(UserProfileRoute(userId))
                                },
                                onOpenReport = { targetId, targetType, ownerId ->
                                    navController.navigate(ReportContentRoute(targetId, targetType, ownerId))
                                },
                                onOpenHashtagSearch = { tag -> navController.navigate(SearchRoute("#$tag")) }
                            )
                        }

                        composable<ExploreRoute> {
                            val exploreVm: ExploreViewModel = viewModel(
                                key = "explore_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        ExploreViewModel(uid, container.userRepository, container.feedRepository) as T
                                }
                            )
                            ExploreScreen(
                                exploreViewModel = exploreVm,
                                sessionViewModel = sessionViewModel,
                                onOpenSearch = { q -> navController.navigate(SearchRoute(q)) },
                                onOpenUserProfile = { userId ->
                                    if (userId == uid) navigateTopTab(MyProfileRoute)
                                    else navController.navigate(UserProfileRoute(userId))
                                },
                                onOpenPostDetails = { postId -> navController.navigate(PostDetailsRoute(postId)) }
                            )
                        }

                        composable<CreatePostRoute> {
                            CreatePostScreen(
                                sessionViewModel = sessionViewModel,
                                onBack = { navigateTopTab(HomeRoute) },
                                onPublished = { navigateTopTab(HomeRoute) }
                            )
                        }

                        composable<ReelsRoute> {
                            ReelsScreen(
                                sessionViewModel = sessionViewModel,
                                onOpenComments = { postId -> navController.navigate(CommentsRoute(postId)) },
                                onOpenUserProfile = { userId ->
                                    if (userId == uid) navigateTopTab(MyProfileRoute)
                                    else navController.navigate(UserProfileRoute(userId))
                                },
                                onOpenCreateReel = { navigateTopTab(CreatePostRoute) }
                            )
                        }

                        composable<MyProfileRoute> {
                            val profileVm: UserProfileViewModel = viewModel(
                                key = "profile_${uid}_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        UserProfileViewModel(uid, uid, container.userRepository, container.feedRepository) as T
                                }
                            )
                            UserProfileScreen(
                                isOwnProfile = true,
                                targetUserId = uid,
                                profileViewModel = profileVm,
                                sessionViewModel = sessionViewModel,
                                feedRepository = container.feedRepository,
                                chatRepository = container.chatRepository,
                                onBack = null,
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onOpenEditProfile = { navController.navigate(EditProfileRoute) },
                                onOpenFollowers = { u -> navController.navigate(FollowersRoute(u)) },
                                onOpenFollowing = { u -> navController.navigate(FollowingRoute(u)) },
                                onOpenFollowRequests = { navController.navigate(FollowRequestsRoute) },
                                onOpenSavedPosts = { navController.navigate(SavedPostsRoute) },
                                onOpenPostDetails = { postId -> navController.navigate(PostDetailsRoute(postId)) },
                                onOpenChat = { convId -> navController.navigate(ChatDetailsRoute(convId)) }
                            )
                        }

                        composable<UserProfileRoute> { entry ->
                            val args = entry.toRoute<UserProfileRoute>()
                            val profileVm: UserProfileViewModel = viewModel(
                                key = "profile_${args.userId}_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        UserProfileViewModel(args.userId, uid, container.userRepository, container.feedRepository) as T
                                }
                            )
                            UserProfileScreen(
                                isOwnProfile = args.userId == uid,
                                targetUserId = args.userId,
                                profileViewModel = profileVm,
                                sessionViewModel = sessionViewModel,
                                feedRepository = container.feedRepository,
                                chatRepository = container.chatRepository,
                                onBack = { navController.popBackStack() },
                                onOpenSettings = { navController.navigate(SettingsRoute) },
                                onOpenEditProfile = { navController.navigate(EditProfileRoute) },
                                onOpenFollowers = { u -> navController.navigate(FollowersRoute(u)) },
                                onOpenFollowing = { u -> navController.navigate(FollowingRoute(u)) },
                                onOpenFollowRequests = { navController.navigate(FollowRequestsRoute) },
                                onOpenSavedPosts = { navController.navigate(SavedPostsRoute) },
                                onOpenPostDetails = { postId -> navController.navigate(PostDetailsRoute(postId)) },
                                onOpenChat = { convId -> navController.navigate(ChatDetailsRoute(convId)) }
                            )
                        }

                        composable<StoryViewerRoute> { entry ->
                            val args = entry.toRoute<StoryViewerRoute>()
                            StoryViewerScreen(
                                authorId = args.authorId,
                                currentUserId = uid,
                                sessionViewModel = sessionViewModel,
                                userRepository = container.userRepository,
                                chatRepository = container.chatRepository,
                                onClose = { navController.popBackStack() }
                            )
                        }

                        composable<CreateStoryRoute> {
                            StoryCreationScreen(
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() },
                                onCreated = { navController.popBackStack() }
                            )
                        }

                        composable<PostDetailsRoute> { entry ->
                            val args = entry.toRoute<PostDetailsRoute>()
                            val postVm: PostDetailViewModel = viewModel(
                                key = "post_${args.postId}_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        PostDetailViewModel(args.postId, container.feedRepository, container.notificationRepository) as T
                                }
                            )
                            PostDetailsScreen(
                                postDetailViewModel = postVm,
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenComments = { pid -> navController.navigate(CommentsRoute(pid)) },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) },
                                onOpenReport = { tid, tt, oid -> navController.navigate(ReportContentRoute(tid, tt, oid)) }
                            )
                        }

                        composable<CommentsRoute> { entry ->
                            val args = entry.toRoute<CommentsRoute>()
                            val postVm: PostDetailViewModel = viewModel(
                                key = "post_${args.postId}_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        PostDetailViewModel(args.postId, container.feedRepository, container.notificationRepository) as T
                                }
                            )
                            CommentsScreen(
                                postDetailViewModel = postVm,
                                currentUser = currentUser,
                                onBack = { navController.popBackStack() },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) },
                                onOpenReport = { tid, tt, oid -> navController.navigate(ReportContentRoute(tid, tt, oid)) }
                            )
                        }

                        composable<SearchRoute> { entry ->
                            val args = entry.toRoute<SearchRoute>()
                            val exploreVm: ExploreViewModel = viewModel(
                                key = "explore_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        ExploreViewModel(uid, container.userRepository, container.feedRepository) as T
                                }
                            )
                            SearchScreen(
                                initialQuery = args.initialQuery,
                                exploreViewModel = exploreVm,
                                onBack = { navController.popBackStack() },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) },
                                onOpenPostDetails = { pid -> navController.navigate(PostDetailsRoute(pid)) }
                            )
                        }

                        composable<EditProfileRoute> {
                            EditProfileScreen(
                                currentUser = currentUser,
                                userRepository = container.userRepository,
                                onBack = { navController.popBackStack() },
                                onSaved = { navController.popBackStack() }
                            )
                        }

                        composable<FollowersRoute> { entry ->
                            val args = entry.toRoute<FollowersRoute>()
                            val ids by remember(args.userId) {
                                container.userRepository.observeFollowerIds(args.userId)
                            }.collectAsStateWithLifecycle(initialValue = if (args.userId == uid) followerIds else emptySet())
                            FollowListScreen(
                                title = strings.followersLabel,
                                userIds = ids.toList(),
                                userRepository = container.userRepository,
                                onBack = { navController.popBackStack() },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) }
                            )
                        }

                        composable<FollowingRoute> { entry ->
                            val args = entry.toRoute<FollowingRoute>()
                            val ids by remember(args.userId) {
                                container.userRepository.observeFollowingIds(args.userId)
                            }.collectAsStateWithLifecycle(initialValue = if (args.userId == uid) followingIds else emptySet())
                            FollowListScreen(
                                title = strings.followingLabel,
                                userIds = ids.toList(),
                                userRepository = container.userRepository,
                                onBack = { navController.popBackStack() },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) }
                            )
                        }

                        composable<FollowRequestsRoute> {
                            FollowRequestsScreen(
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) }
                            )
                        }

                        composable<SavedPostsRoute> {
                            SavedPostsScreen(
                                currentUserId = uid,
                                feedRepository = container.feedRepository,
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenPostDetails = { pid -> navController.navigate(PostDetailsRoute(pid)) },
                                onOpenComments = { pid -> navController.navigate(CommentsRoute(pid)) },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) },
                                onOpenReport = { tid, tt, oid -> navController.navigate(ReportContentRoute(tid, tt, oid)) }
                            )
                        }

                        composable<ChatListRoute> {
                            val chatListVm: ChatListViewModel = viewModel(
                                key = "chatlist_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        ChatListViewModel(uid, container.chatRepository) as T
                                }
                            )
                            ChatListScreen(
                                currentUserId = uid,
                                chatListViewModel = chatListVm,
                                sessionViewModel = sessionViewModel,
                                userRepository = container.userRepository,
                                onBack = { navController.popBackStack() },
                                onOpenChat = { convId -> navController.navigate(ChatDetailsRoute(convId)) }
                            )
                        }

                        composable<ChatDetailsRoute> { entry ->
                            val args = entry.toRoute<ChatDetailsRoute>()
                            val chatVm: ChatDetailViewModel = viewModel(
                                key = "chat_${args.conversationId}_$uid",
                                factory = object : ViewModelProvider.Factory {
                                    @Suppress("UNCHECKED_CAST")
                                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                                        ChatDetailViewModel(
                                            conversationId = args.conversationId,
                                            currentUserId = uid,
                                            chatRepository = container.chatRepository,
                                            userRepository = container.userRepository,
                                            notificationRepository = container.notificationRepository
                                        ) as T
                                }
                            )
                            ChatDetailsScreen(
                                currentUserId = uid,
                                chatDetailViewModel = chatVm,
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) },
                                onOpenReport = { tid, tt, oid -> navController.navigate(ReportContentRoute(tid, tt, oid)) }
                            )
                        }

                        composable<NotificationsRoute> {
                            NotificationsScreen(
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() },
                                onOpenPostDetails = { pid -> navController.navigate(PostDetailsRoute(pid)) },
                                onOpenUserProfile = { u -> navController.navigate(UserProfileRoute(u)) },
                                onOpenFollowRequests = { navController.navigate(FollowRequestsRoute) },
                                onOpenChat = { convId -> navController.navigate(ChatDetailsRoute(convId)) }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                sessionViewModel = sessionViewModel,
                                userRepository = container.userRepository,
                                onBack = { navController.popBackStack() },
                                onOpenEditProfile = { navController.navigate(EditProfileRoute) },
                                onOpenSavedPosts = { navController.navigate(SavedPostsRoute) },
                                onOpenFollowRequests = { navController.navigate(FollowRequestsRoute) },
                                onOpenPrivacySettings = { navController.navigate(PrivacySettingsRoute) },
                                onOpenLanguageSettings = { navController.navigate(LanguageSettingsRoute) },
                                onOpenThemeSettings = { navController.navigate(ThemeSettingsRoute) },
                                onOpenBlockedAccounts = { navController.navigate(BlockedAccountsRoute) },
                                onOpenHelpSupport = { navController.navigate(HelpSupportRoute) },
                                onSignedOut = {}
                            )
                        }

                        composable<PrivacySettingsRoute> {
                            PrivacySettingsScreen(
                                currentUserId = uid,
                                sessionViewModel = sessionViewModel,
                                userRepository = container.userRepository,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<LanguageSettingsRoute> {
                            LanguageSettingsScreen(
                                currentLanguage = prefs.language,
                                preferencesRepository = container.preferencesRepository,
                                userRepository = container.userRepository,
                                currentSettings = userSettings,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<ThemeSettingsRoute> {
                            ThemeSettingsScreen(
                                currentTheme = prefs.themeMode,
                                preferencesRepository = container.preferencesRepository,
                                userRepository = container.userRepository,
                                currentSettings = userSettings,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<BlockedAccountsRoute> {
                            BlockedAccountsScreen(
                                sessionViewModel = sessionViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<ReportContentRoute> { entry ->
                            val args = entry.toRoute<ReportContentRoute>()
                            ReportContentScreen(
                                targetId = args.targetId,
                                targetType = args.targetType,
                                targetOwnerId = args.targetOwnerId,
                                notificationRepository = container.notificationRepository,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<HelpSupportRoute> {
                            HelpSupportScreen(
                                currentLanguage = prefs.language,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
