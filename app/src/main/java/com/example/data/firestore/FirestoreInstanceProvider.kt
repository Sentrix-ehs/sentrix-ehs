package com.example.data.firestore

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings

object FirestoreInstanceProvider {
    @Volatile
    private var cachedDb: FirebaseFirestore? = null

    fun get(context: Context): FirebaseFirestore {
        cachedDb?.let { return it }
        return synchronized(this) {
            cachedDb ?: run {
                val dbId = context.applicationContext.getString(R.string.firestore_database_id)
                val instance = FirebaseFirestore.getInstance(dbId)
                runCatching {
                    val settings = FirebaseFirestoreSettings.Builder()
                        .setLocalCacheSettings(
                            PersistentCacheSettings.newBuilder()
                                .setSizeBytes(100L * 1024L * 1024L)
                                .build()
                        )
                        .build()
                    instance.firestoreSettings = settings
                }
                instance.also { cachedDb = it }
            }
        }
    }
}
