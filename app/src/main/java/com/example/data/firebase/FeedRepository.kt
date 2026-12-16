package com.example.data.firebase

import android.net.Uri
import com.example.model.ZaraBookmark
import com.example.model.ZaraComment
import com.example.model.ZaraHashtag
import com.example.model.ZaraLike
import com.example.model.ZaraPost
import com.example.model.ZaraStory
import com.example.model.ZaraUser
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class FeedRepository(
    private val db: FirebaseFirestore,
    private val mediaHelper: MediaCompressionHelper
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observePublicPosts(limitCount: Long = 30L): Flow<List<ZaraPost>> = flow {
        requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "active" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeReels(limitCount: Long = 25L): Flow<List<ZaraPost>> = flow {
        requireUserId()
        emitAll(
            db.collection("posts")
                .whereEqualTo("visibility", "public")
                .limit(limitCount * 2)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "active" && it.reel }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(limitCount.toInt())
                }
        )
    }

    fun observeUserPosts(authorId: String, currentUserId: String, isApprovedFollower: Boolean): Flow<List<ZaraPost>> = flow {
        requireUserId()
        val query = if (authorId == currentUserId) {
            db.collection("posts").whereEqualTo("authorId", authorId)
        } else if (isApprovedFollower) {
            db.collection("posts")
                .whereEqualTo("authorId", authorId)
                .whereArrayContains("approvedFollowerIds", currentUserId)
        } else {
            db.collection("posts")
                .whereEqualTo("authorId", authorId)
                .whereEqualTo("visibility", "public")
        }
        emitAll(
            query.snapshots().map { snap ->
                snap.toObjects(ZaraPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "active" }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        )
    }

    fun observePost(postId: String): Flow<ZaraPost?> = flow {
        requireUserId()
        emitAll(
            db.collection("posts").document(postId)
                .snapshots()
                .map { snap -> snap.toObject(ZaraPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeComments(postId: String): Flow<List<ZaraComment>> = flow {
        requireUserId()
        emitAll(
            db.collection("comments")
                .whereEqualTo("postId", postId)
                .whereEqualTo("status", "active")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeLikedTargetIds(userId: String): Flow<Set<String>> = flow {
        requireUserId()
        emitAll(
            db.collection("likes")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.targetId }
                        .toSet()
                }
        )
    }

    fun observeBookmarkedPostIds(userId: String): Flow<Set<String>> = flow {
        requireUserId()
        emitAll(
            db.collection("bookmarks")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.postId }
                        .toSet()
                }
        )
    }

    fun observeActiveStories(currentUserId: String): Flow<List<ZaraStory>> = flow {
        requireUserId()
        emitAll(
            db.collection("stories")
                .whereEqualTo("privacy", "everyone")
                .snapshots()
                .map { snap ->
                    val now = Date()
                    snap.toObjects(ZaraStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { story ->
                            val exp = story.expiresAt?.toDate()
                            exp == null || exp.after(now)
                        }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeTrendingHashtags(limitCount: Long = 15L): Flow<List<ZaraHashtag>> = flow {
        requireUserId()
        emitAll(
            db.collection("hashtags")
                .whereGreaterThanOrEqualTo("postsCount", 1L)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraHashtag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.postsCount }
                }
        )
    }

    suspend fun getSavedPosts(userId: String): Result<List<ZaraPost>> {
        return try {
            requireUserId()
            val bookmarks = db.collection("bookmarks")
                .whereEqualTo("userId", userId)
                .get()
                .await()
                .toObjects(ZaraBookmark::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            val posts = mutableListOf<ZaraPost>()
            for (b in bookmarks) {
                val postSnap = db.collection("posts").document(b.postId).get().await()
                postSnap.toObject(ZaraPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.let {
                    if (it.status == "active") posts += it
                }
            }
            Result.success(posts.sortedByDescending { it.createdAt ?: Timestamp(0, 0) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "bookmarks")
            Result.failure(e)
        }
    }

    suspend fun createPost(
        author: ZaraUser,
        caption: String,
        imageUris: List<Uri>,
        videoUri: Uri?,
        isReel: Boolean,
        followerIds: Set<String>
    ): Result<String> {
        return try {
            val uid = requireUserId()
            check(uid == author.userId)
            val cleanCaption = caption.trim().take(2200)
            require(cleanCaption.isNotEmpty() || imageUris.isNotEmpty() || videoUri != null) {
                "Add a caption, photo, or video before publishing"
            }

            val mediaUrls = mutableListOf<String>()
            var mediaType = "text"
            if (videoUri != null) {
                val videoUrl = mediaHelper.uploadVideo(videoUri, "posts/$uid")
                mediaUrls += videoUrl
                mediaType = "video"
            } else if (imageUris.isNotEmpty()) {
                for (uri in imageUris.take(5)) {
                    mediaUrls += mediaHelper.uploadImageOrCompress(uri, "posts/$uid", 1080, 74)
                }
                mediaType = if (mediaUrls.size > 1) "carousel" else "image"
            }

            val hashtags = Regex("#([a-zA-Z0-9_]{1,40})")
                .findAll(cleanCaption)
                .map { it.groupValues[1].lowercase() }
                .distinct()
                .take(15)
                .toList()

            val mentions = Regex("@([a-zA-Z0-9_]{3,24})")
                .findAll(cleanCaption)
                .map { it.groupValues[1].lowercase() }
                .distinct()
                .take(15)
                .toList()

            val visibility = if (author.privateAccount) "followers" else "public"
            val docRef = db.collection("posts").document()

            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to author.username,
                "authorAvatarUrl" to author.avatarUrl,
                "caption" to cleanCaption,
                "mediaUrls" to mediaUrls,
                "mediaType" to mediaType,
                "hashtags" to hashtags,
                "mentions" to mentions,
                "taggedUserIds" to emptyList<String>(),
                "visibility" to visibility,
                "approvedFollowerIds" to followerIds.take(500),
                "reel" to (isReel || mediaType == "video"),
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "viewsCount" to 0L,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(docRef, payload)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            for (tag in hashtags) {
                upsertHashtag(tag)
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "posts")
            Result.failure(e)
        }
    }

    private suspend fun upsertHashtag(tag: String) {
        try {
            val tagRef = db.collection("hashtags").document(tag)
            val snap = tagRef.get().await()
            if (snap.exists()) {
                tagRef.update(
                    mapOf(
                        "postsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                tagRef.set(
                    mapOf(
                        "tag" to tag,
                        "postsCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "hashtags/$tag")
        }
    }

    suspend fun toggleLike(post: ZaraPost, currentlyLiked: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val likeId = "${uid}_${post.id}"
            val batch = db.batch()
            val likeRef = db.collection("likes").document(likeId)
            val postRef = db.collection("posts").document(post.id)
            if (currentlyLiked) {
                batch.delete(likeRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "targetId" to post.id,
                        "targetType" to "post",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "likes")
            Result.failure(e)
        }
    }

    suspend fun toggleBookmark(postId: String, currentlySaved: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            val bookmarkId = "${uid}_$postId"
            val ref = db.collection("bookmarks").document(bookmarkId)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "bookmarks")
            Result.failure(e)
        }
    }

    suspend fun incrementPostView(postId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("posts").document(postId)
                .update(
                    mapOf(
                        "viewsCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
            Result.failure(e)
        }
    }

    suspend fun addComment(
        postId: String,
        author: ZaraUser,
        text: String,
        parentCommentId: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val clean = text.trim().take(1000)
            require(clean.isNotEmpty())
            val commentRef = db.collection("comments").document()
            val payload = mapOf(
                "postId" to postId,
                "authorId" to uid,
                "authorUsername" to author.username,
                "authorAvatarUrl" to author.avatarUrl,
                "text" to clean,
                "parentCommentId" to parentCommentId,
                "likesCount" to 0L,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                db.collection("posts").document(postId),
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "comments")
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: ZaraUser,
        textContent: String,
        backgroundHex: String,
        imageUri: Uri?,
        videoUri: Uri?,
        privacy: String,
        followerIds: Set<String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            var storyType = "text"
            var mediaUrl = ""
            if (videoUri != null) {
                mediaUrl = mediaHelper.uploadVideo(videoUri, "stories/$uid")
                storyType = "video"
            } else if (imageUri != null) {
                mediaUrl = mediaHelper.uploadImageOrCompress(imageUri, "stories/$uid", 1080, 74)
                storyType = "image"
            }
            require(mediaUrl.isNotEmpty() || textContent.isNotBlank()) { "Story needs text or media" }

            val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
            db.collection("stories").document().set(
                mapOf(
                    "authorId" to uid,
                    "authorUsername" to author.username,
                    "authorAvatarUrl" to author.avatarUrl,
                    "mediaUrl" to mediaUrl,
                    "textContent" to textContent.trim().take(500),
                    "backgroundHex" to backgroundHex.take(16),
                    "storyType" to storyType,
                    "privacy" to privacy,
                    "approvedFollowerIds" to followerIds.take(500),
                    "viewerIds" to emptyList<String>(),
                    "reactionsCount" to 0L,
                    "expiresAt" to expiresAt,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "stories")
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(storyId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("stories").document(storyId)
                .update("viewerIds", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "stories/$storyId")
            Result.failure(e)
        }
    }

    suspend fun reactToStory(storyId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("stories").document(storyId)
                .update("reactionsCount", FieldValue.increment(1L))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "stories/$storyId")
            Result.failure(e)
        }
    }
}
