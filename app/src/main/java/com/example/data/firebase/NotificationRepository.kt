package com.example.data.firebase

import com.example.model.ZaraNotification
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

class NotificationRepository(private val db: FirebaseFirestore) {
    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeNotifications(userId: String): Flow<List<ZaraNotification>> = flow {
        requireUserId()
        emitAll(
            db.collection("notifications")
                .whereEqualTo("recipientId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ZaraNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun sendNotification(
        recipientId: String,
        actor: ZaraUser,
        type: String,
        targetId: String,
        message: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (recipientId == uid) return Result.success(Unit)
            db.collection("notifications").document().set(
                mapOf(
                    "recipientId" to recipientId,
                    "actorId" to uid,
                    "actorUsername" to actor.username.ifBlank { actor.displayName }.take(40),
                    "actorAvatarUrl" to actor.avatarUrl,
                    "type" to type,
                    "targetId" to targetId,
                    "message" to message.take(300),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun markAllRead(notifications: List<ZaraNotification>): Result<Unit> {
        return try {
            requireUserId()
            val unread = notifications.filter { !it.read }
            if (unread.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            unread.take(50).forEach { n ->
                batch.update(db.collection("notifications").document(n.id), "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetId: String,
        targetType: String,
        targetOwnerId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("reports").document().set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId,
                    "targetType" to targetType,
                    "targetOwnerId" to targetOwnerId,
                    "reason" to reason.trim().take(100),
                    "details" to details.trim().take(1000),
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }
}
