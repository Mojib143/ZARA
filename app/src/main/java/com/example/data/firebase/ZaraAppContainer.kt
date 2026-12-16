package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.preferences.PreferencesRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

class ZaraAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val databaseId: String = appContext.getString(R.string.firestore_database_id)

    val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId).apply {
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
            .build()
    }

    val preferencesRepository = PreferencesRepository(appContext)
    val mediaCompressionHelper = MediaCompressionHelper(appContext)
    val userRepository = UserRepository(db, mediaCompressionHelper)
    val feedRepository = FeedRepository(db, mediaCompressionHelper)
    val chatRepository = ChatRepository(db, mediaCompressionHelper)
    val notificationRepository = NotificationRepository(db)
}
