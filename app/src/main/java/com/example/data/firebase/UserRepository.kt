package com.example.data.firebase

import android.net.Uri
import com.example.model.UserPrivateInfo
import com.example.model.ZaraBlock
import com.example.model.ZaraFollow
import com.example.model.ZaraFollowRequest
import com.example.model.ZaraUser
import com.example.model.ZaraUserSettings
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

class UserRepository(
    private val db: FirebaseFirestore,
    private val mediaHelper: MediaCompressionHelper
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUser(userId: String): Flow<ZaraUser?> = flow {
        requireUserId()
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(ZaraUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeUserSettings(userId: String): Flow<ZaraUserSettings?> = flow {
        requireUserId()
        emitAll(
            db.collection("userSettings").document(userId)
                .snapshots()
                .map { snap -> snap.toObject(ZaraUserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeActiveCreators(limitCount: Long = 30L): Flow<List<ZaraUser>> = flow {
        requireUserId()
        emitAll(
            db.collection("users")
                .whereEqualTo("suspended", false)
                .limit(limitCount)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
        )
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> = flow {
        requireUserId()
        emitAll(
            db.collection("follows")
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraFollow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.followingId }
                        .toSet()
                }
        )
    }

    fun observeFollowerIds(userId: String): Flow<Set<String>> = flow {
        requireUserId()
        emitAll(
            db.collection("follows")
                .whereEqualTo("followingId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraFollow::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.followerId }
                        .toSet()
                }
        )
    }

    fun observeIncomingFollowRequests(userId: String): Flow<List<ZaraFollowRequest>> = flow {
        requireUserId()
        emitAll(
            db.collection("followRequests")
                .whereEqualTo("toUserId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraFollowRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeSentFollowRequestIds(userId: String): Flow<Set<String>> = flow {
        requireUserId()
        emitAll(
            db.collection("followRequests")
                .whereEqualTo("fromUserId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraFollowRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                        .map { it.toUserId }
                        .toSet()
                }
        )
    }

    fun observeBlockedUsers(userId: String): Flow<List<ZaraBlock>> = flow {
        requireUserId()
        emitAll(
            db.collection("blocks")
                .whereEqualTo("blockerId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun getUsersByIds(ids: List<String>): Result<List<ZaraUser>> {
        return try {
            requireUserId()
            if (ids.isEmpty()) return Result.success(emptyList())
            val results = mutableListOf<ZaraUser>()
            for (id in ids.distinct().take(40)) {
                val snap = db.collection("users").document(id).get().await()
                val user = snap.toObject(ZaraUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (user != null && !user.suspended) {
                    results += user
                }
            }
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users")
            Result.failure(e)
        }
    }

    suspend fun isUsernameAvailable(username: String): Result<Boolean> {
        val clean = username.trim().lowercase()
        return try {
            val uid = requireUserId()
            val snap = db.collection("usernames").document(clean).get().await()
            val takenByOther = snap.exists() && snap.getString("userId") != uid
            Result.success(!takenByOther)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$clean")
            Result.failure(e)
        }
    }

    suspend fun createOrCompleteProfile(
        username: String,
        displayName: String,
        bio: String,
        website: String,
        avatarUri: Uri?,
        languageCode: String,
        themeMode: String
    ): Result<Unit> {
        val cleanUsername = username.trim().lowercase()
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val authedUid = requireUserId()
            require(cleanUsername.matches(Regex("^[a-z0-9_]{3,24}$"))) {
                "Username must be 3-24 lowercase letters, numbers, or underscores"
            }
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name is required" }

            val existingClaim = db.collection("usernames").document(cleanUsername).get().await()
            if (existingClaim.exists() && existingClaim.getString("userId") != authedUid) {
                return Result.failure(IllegalStateException("USERNAME_TAKEN"))
            }

            val avatarUrl = if (avatarUri != null) {
                mediaHelper.uploadImageOrCompress(avatarUri, "users/$authedUid/avatar", 512, 72)
            } else {
                auth.currentUser?.photoUrl?.toString()?.take(500) ?: ""
            }

            val userPayload = mapOf(
                "userId" to authedUid,
                "username" to cleanUsername,
                "displayName" to cleanName,
                "bio" to bio.trim().take(200),
                "website" to website.trim().take(120),
                "avatarUrl" to avatarUrl,
                "coverUrl" to "",
                "privateAccount" to false,
                "followersCount" to 0L,
                "followingCount" to 0L,
                "postsCount" to 0L,
                "suspended" to false,
                "verified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val privatePayload = mapOf(
                "userId" to authedUid,
                "email" to (auth.currentUser?.email ?: "").take(160),
                "phone" to (auth.currentUser?.phoneNumber ?: "").take(30),
                "fcmToken" to "",
                "deactivated" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val settingsPayload = mapOf(
                "userId" to authedUid,
                "themeMode" to themeMode,
                "languageCode" to languageCode,
                "privateAccount" to false,
                "storyPrivacy" to "everyone",
                "chatPrivacy" to "everyone",
                "notifyLikes" to true,
                "notifyComments" to true,
                "notifyFollows" to true,
                "notifyMessages" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            if (!existingClaim.exists()) {
                batch.set(
                    db.collection("usernames").document(cleanUsername),
                    mapOf(
                        "userId" to authedUid,
                        "username" to cleanUsername,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(db.collection("users").document(authedUid), userPayload)
            batch.set(db.collection("users").document(authedUid).collection("private").document("info"), privatePayload)
            batch.set(db.collection("userSettings").document(authedUid), settingsPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        currentUser: ZaraUser,
        newUsername: String,
        displayName: String,
        bio: String,
        website: String,
        newAvatarUri: Uri?,
        newCoverUri: Uri?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val authedUid = requireUserId()
            check(authedUid == currentUser.userId) { "Cannot edit another user's profile" }

            val cleanUsername = newUsername.trim().lowercase()
            require(cleanUsername.matches(Regex("^[a-z0-9_]{3,24}$"))) { "Invalid username" }
            val cleanName = displayName.trim().take(60)
            require(cleanName.isNotEmpty()) { "Display name required" }

            if (cleanUsername != currentUser.username) {
                val claim = db.collection("usernames").document(cleanUsername).get().await()
                if (claim.exists() && claim.getString("userId") != authedUid) {
                    return Result.failure(IllegalStateException("USERNAME_TAKEN"))
                }
            }

            val avatarUrl = if (newAvatarUri != null) {
                mediaHelper.uploadImageOrCompress(newAvatarUri, "users/$authedUid/avatar", 512, 72)
            } else {
                currentUser.avatarUrl
            }
            val coverUrl = if (newCoverUri != null) {
                mediaHelper.uploadImageOrCompress(newCoverUri, "users/$authedUid/cover", 960, 72)
            } else {
                currentUser.coverUrl
            }

            val batch = db.batch()
            if (cleanUsername != currentUser.username) {
                if (currentUser.username.isNotBlank()) {
                    batch.delete(db.collection("usernames").document(currentUser.username))
                }
                batch.set(
                    db.collection("usernames").document(cleanUsername),
                    mapOf(
                        "userId" to authedUid,
                        "username" to cleanUsername,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("users").document(authedUid),
                mapOf(
                    "username" to cleanUsername,
                    "displayName" to cleanName,
                    "bio" to bio.trim().take(200),
                    "website" to website.trim().take(120),
                    "avatarUrl" to avatarUrl,
                    "coverUrl" to coverUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateUserSettings(settings: ZaraUserSettings): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val authedUid = requireUserId()
            val payload = mapOf(
                "userId" to authedUid,
                "themeMode" to settings.themeMode,
                "languageCode" to settings.languageCode,
                "privateAccount" to settings.privateAccount,
                "storyPrivacy" to settings.storyPrivacy,
                "chatPrivacy" to settings.chatPrivacy,
                "notifyLikes" to settings.notifyLikes,
                "notifyComments" to settings.notifyComments,
                "notifyFollows" to settings.notifyFollows,
                "notifyMessages" to settings.notifyMessages,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            val settingsDoc = db.collection("userSettings").document(authedUid)
            val existing = settingsDoc.get().await()
            if (existing.exists()) {
                batch.update(settingsDoc, payload)
            } else {
                batch.set(
                    settingsDoc,
                    payload + ("createdAt" to FieldValue.serverTimestamp())
                )
            }
            batch.update(
                db.collection("users").document(authedUid),
                mapOf(
                    "privateAccount" to settings.privateAccount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "userSettings/$uid")
            Result.failure(e)
        }
    }

    suspend fun followOrRequestUser(actor: ZaraUser, target: ZaraUser): Result<String> {
        return try {
            val uid = requireUserId()
            require(uid == actor.userId && uid != target.userId)
            val followId = "${uid}_${target.userId}"
            val reqId = "${uid}_${target.userId}"
            if (target.privateAccount) {
                db.collection("followRequests").document(reqId).set(
                    mapOf(
                        "fromUserId" to uid,
                        "toUserId" to target.userId,
                        "fromUsername" to actor.username,
                        "fromAvatarUrl" to actor.avatarUrl,
                        "status" to "pending",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success("requested")
            } else {
                val batch = db.batch()
                batch.set(
                    db.collection("follows").document(followId),
                    mapOf(
                        "followerId" to uid,
                        "followingId" to target.userId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(target.userId),
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                Result.success("following")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "follows/${actor.userId}_${target.userId}")
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUserId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val followId = "${uid}_$targetUserId"
            val followDoc = db.collection("follows").document(followId).get().await()
            if (followDoc.exists()) {
                val batch = db.batch()
                batch.delete(db.collection("follows").document(followId))
                batch.update(
                    db.collection("users").document(targetUserId),
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                db.collection("followRequests").document("${uid}_$targetUserId").delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "follows")
            Result.failure(e)
        }
    }

    suspend fun respondToFollowRequest(request: ZaraFollowRequest, accept: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == request.toUserId)
            val batch = db.batch()
            val reqRef = db.collection("followRequests").document(request.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to if (accept) "accepted" else "rejected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (accept) {
                val followId = "${request.fromUserId}_${request.toUserId}"
                batch.set(
                    db.collection("follows").document(followId),
                    mapOf(
                        "followerId" to request.fromUserId,
                        "followingId" to request.toUserId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("users").document(uid),
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "followRequests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUserId: String, targetUsername: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val blockId = "${uid}_$targetUserId"
            db.collection("blocks").document(blockId).set(
                mapOf(
                    "blockerId" to uid,
                    "blockedId" to targetUserId,
                    "blockedUsername" to targetUsername.take(30),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            unfollowUser(targetUserId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "blocks")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("blocks").document("${uid}_$targetUserId").delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "blocks")
            Result.failure(e)
        }
    }

    suspend fun saveFcmToken(token: String): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val infoRef = db.collection("users").document(uid).collection("private").document("info")
            if (infoRef.get().await().exists()) {
                infoRef.update(
                    mapOf(
                        "fcmToken" to token.take(500),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
            Result.failure(e)
        }
    }

    suspend fun savePhoneContact(phone: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val infoRef = db.collection("users").document(uid).collection("private").document("info")
            if (infoRef.get().await().exists()) {
                infoRef.update(
                    mapOf(
                        "phone" to phone.trim().take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
            Result.failure(e)
        }
    }

    suspend fun exportAccountDataJson(): Result<String> {
        return try {
            val uid = requireUserId()
            val userDoc = db.collection("users").document(uid).get().await()
            val privateDoc = db.collection("users").document(uid).collection("private").document("info").get().await()
            val settingsDoc = db.collection("userSettings").document(uid).get().await()
            val postsSnap = db.collection("posts").whereEqualTo("authorId", uid).get().await()

            val json = JSONObject().apply {
                put("exportedAt", Timestamp.now().toDate().toString())
                put("profile", JSONObject(userDoc.data ?: emptyMap<String, Any>()))
                put("privateInfo", JSONObject(privateDoc.data ?: emptyMap<String, Any>()))
                put("settings", JSONObject(settingsDoc.data ?: emptyMap<String, Any>()))
                put("postsCount", postsSnap.size())
            }
            Result.success(json.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/export")
            Result.failure(e)
        }
    }

    suspend fun deactivateAccount(): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("private").document("info")
                .update(
                    mapOf(
                        "deactivated" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/private/info")
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(username: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            if (username.isNotBlank()) {
                batch.delete(db.collection("usernames").document(username))
            }
            batch.delete(db.collection("userSettings").document(uid))
            batch.delete(db.collection("users").document(uid).collection("private").document("info"))
            batch.delete(db.collection("users").document(uid))
            batch.commit().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid ?: "unknown"}")
            Result.failure(e)
        }
    }
}
