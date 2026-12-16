package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object LanguageSelectRoute

@Serializable
data object ThemeSelectRoute

@Serializable
data object OnboardingRoute

@Serializable
data class LoginRoute(val registerMode: Boolean = false)

@Serializable
data object OtpVerificationRoute

@Serializable
data object ForgotPasswordRoute

@Serializable
data object HomeRoute

@Serializable
data object ExploreRoute

@Serializable
data object CreatePostRoute

@Serializable
data object ReelsRoute

@Serializable
data object MyProfileRoute

@Serializable
data class StoryViewerRoute(val authorId: String)

@Serializable
data object CreateStoryRoute

@Serializable
data class PostDetailsRoute(val postId: String)

@Serializable
data class CommentsRoute(val postId: String)

@Serializable
data class SearchRoute(val initialQuery: String = "")

@Serializable
data class UserProfileRoute(val userId: String)

@Serializable
data object EditProfileRoute

@Serializable
data class FollowersRoute(val userId: String)

@Serializable
data class FollowingRoute(val userId: String)

@Serializable
data object FollowRequestsRoute

@Serializable
data object SavedPostsRoute

@Serializable
data object ChatListRoute

@Serializable
data class ChatDetailsRoute(val conversationId: String)

@Serializable
data object NotificationsRoute

@Serializable
data object SettingsRoute

@Serializable
data object PrivacySettingsRoute

@Serializable
data object LanguageSettingsRoute

@Serializable
data object ThemeSettingsRoute

@Serializable
data object BlockedAccountsRoute

@Serializable
data class ReportContentRoute(
    val targetId: String,
    val targetType: String,
    val targetOwnerId: String
)

@Serializable
data object HelpSupportRoute
