package com.example.data.firebase

import android.net.Uri
import com.example.model.ZaraConversation
import com.example.model.ZaraMessage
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

class ChatRepository(
    private val db: FirebaseFirestore,
    private val mediaHelper: MediaCompressionHelper
) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun conversationIdFor(uidA: String, uidB: String): String =
        if (uidA < uidB) "${uidA}_$uidB" else "${uidB}_$uidA"

    fun observeConversations(userId: String): Flow<List<ZaraConversation>> = flow {
        requireUserId()
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeConversation(conversationId: String): Flow<ZaraConversation?> = flow {
        requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snap -> snap.toObject(ZaraConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeMessages(conversationId: String, currentUserId: String): Flow<List<ZaraMessage>> = flow {
        requireUserId()
        emitAll(
            db.collection("messages")
                .whereEqualTo("conversationId", conversationId)
                .whereArrayContains("participantIds", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun getOrCreateConversation(me: ZaraUser, other: ZaraUser): Result<String> {
        return try {
            val uid = requireUserId()
            check(uid == me.userId && uid != other.userId)
            val convId = conversationIdFor(me.userId, other.userId)
            val convRef = db.collection("conversations").document(convId)
            val existing = convRef.get().await()
            if (!existing.exists()) {
                val participants = listOf(me.userId, other.userId).sorted()
                convRef.set(
                    mapOf(
                        "participantIds" to participants,
                        "participantNames" to mapOf(
                            me.userId to me.displayName,
                            other.userId to other.displayName
                        ),
                        "participantAvatars" to mapOf(
                            me.userId to me.avatarUrl,
                            other.userId to other.avatarUrl
                        ),
                        "lastMessage" to "",
                        "lastSenderId" to uid,
                        "typingUserIds" to emptyList<String>(),
                        "unreadCounts" to mapOf(me.userId to 0L, other.userId to 0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        participantIds: List<String>,
        text: String,
        imageUri: Uri? = null,
        videoUri: Uri? = null,
        replyToMessage: ZaraMessage? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            var mediaType = "text"
            var mediaUrl = ""
            if (videoUri != null) {
                mediaUrl = mediaHelper.uploadVideo(videoUri, "chats/$conversationId/$uid")
                mediaType = "video"
            } else if (imageUri != null) {
                mediaUrl = mediaHelper.uploadImageOrCompress(imageUri, "chats/$conversationId/$uid", 960, 70)
                mediaType = "image"
            }
            require(cleanText.isNotEmpty() || mediaUrl.isNotEmpty()) { "Empty message" }

            val msgRef = db.collection("messages").document()
            val payload = mapOf(
                "conversationId" to conversationId,
                "senderId" to uid,
                "participantIds" to participantIds,
                "text" to cleanText,
                "mediaUrl" to mediaUrl,
                "mediaType" to mediaType,
                "replyToMessageId" to replyToMessage?.id,
                "replyPreview" to replyToMessage?.text?.take(120),
                "reactions" to emptyMap<String, String>(),
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val otherUid = participantIds.firstOrNull { it != uid }
            val previewText = when {
                cleanText.isNotEmpty() -> cleanText.take(200)
                mediaType == "image" -> "📷 Photo"
                else -> "🎬 Video"
            }

            val batch = db.batch()
            batch.set(msgRef, payload)
            val convUpdate = mutableMapOf<String, Any>(
                "lastMessage" to previewText,
                "lastSenderId" to uid,
                "typingUserIds" to FieldValue.arrayRemove(uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (otherUid != null) {
                convUpdate["unreadCounts.$otherUid"] = FieldValue.increment(1L)
            }
            batch.update(db.collection("conversations").document(conversationId), convUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "messages")
            Result.failure(e)
        }
    }

    suspend fun setTyping(conversationId: String, isTyping: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "typingUserIds" to if (isTyping) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String, messages: List<ZaraMessage>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("conversations").document(conversationId),
                mapOf(
                    "unreadCounts.$uid" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            messages.filter { uid !in it.readBy }.take(20).forEach { msg ->
                batch.update(
                    db.collection("messages").document(msg.id),
                    mapOf(
                        "readBy" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(messageId: String, emoji: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("messages").document(messageId)
                .update(
                    mapOf(
                        "reactions.$uid" to emoji,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("messages").document(messageId)
                .update(
                    mapOf(
                        "deleted" to true,
                        "text" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "messages/$messageId")
            Result.failure(e)
        }
    }
}
