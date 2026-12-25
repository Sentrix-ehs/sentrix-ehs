package com.example.data.updates

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.data.firestore.FirestoreInstanceProvider
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Live Parallel App Release record stored at `/appReleases/current` in the named Firestore database.
 * Any signed-in user observes this document in real time; only the Platform Super-Admin can publish updates.
 */
@Keep
@IgnoreExtraProperties
data class AppReleaseConfig(
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val minSupportedVersionCode: Int = 1,
    val releaseTitle: String = "",
    val releaseNotes: String = "",
    val updateUrl: String = "",
    val forceUpdate: Boolean = false,
    val publishedByEmail: String = "",
    val updatedAt: Timestamp? = null
) {
    val updatedAtMillis: Long
        get() = updatedAt?.toDate()?.time ?: 0L
}

class AppReleaseRepository(appContext: Context) {

    private val db: FirebaseFirestore = FirestoreInstanceProvider.get(appContext)

    private val currentReleaseRef
        get() = db.collection(COLLECTION_APP_RELEASES).document(DOC_CURRENT)

    fun observeCurrentRelease(): Flow<AppReleaseConfig?> = callbackFlow {
        val registration = currentReleaseRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Unable to observe /appReleases/current: ${error.message}")
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot == null || !snapshot.exists()) {
                trySend(null)
                return@addSnapshotListener
            }
            val parsed = runCatching {
                AppReleaseConfig(
                    latestVersionCode = (snapshot.getLong("latestVersionCode") ?: 1L).toInt(),
                    latestVersionName = snapshot.getString("latestVersionName").orEmpty(),
                    minSupportedVersionCode = (snapshot.getLong("minSupportedVersionCode") ?: 1L).toInt(),
                    releaseTitle = snapshot.getString("releaseTitle").orEmpty(),
                    releaseNotes = snapshot.getString("releaseNotes").orEmpty(),
                    updateUrl = snapshot.getString("updateUrl").orEmpty(),
                    forceUpdate = snapshot.getBoolean("forceUpdate") ?: false,
                    publishedByEmail = snapshot.getString("publishedByEmail").orEmpty(),
                    updatedAt = snapshot.getTimestamp("updatedAt")
                )
            }.getOrNull()
            trySend(parsed)
        }
        awaitClose { registration.remove() }
    }

    suspend fun fetchCurrentReleaseOnce(): Result<AppReleaseConfig?> = runCatching {
        val snapshot = currentReleaseRef.get().await()
        if (!snapshot.exists()) return@runCatching null
        AppReleaseConfig(
            latestVersionCode = (snapshot.getLong("latestVersionCode") ?: 1L).toInt(),
            latestVersionName = snapshot.getString("latestVersionName").orEmpty(),
            minSupportedVersionCode = (snapshot.getLong("minSupportedVersionCode") ?: 1L).toInt(),
            releaseTitle = snapshot.getString("releaseTitle").orEmpty(),
            releaseNotes = snapshot.getString("releaseNotes").orEmpty(),
            updateUrl = snapshot.getString("updateUrl").orEmpty(),
            forceUpdate = snapshot.getBoolean("forceUpdate") ?: false,
            publishedByEmail = snapshot.getString("publishedByEmail").orEmpty(),
            updatedAt = snapshot.getTimestamp("updatedAt")
        )
    }

    suspend fun publishRelease(
        latestVersionCode: Int,
        latestVersionName: String,
        minSupportedVersionCode: Int,
        releaseTitle: String,
        releaseNotes: String,
        updateUrl: String,
        forceUpdate: Boolean,
        publishedByEmail: String
    ): Result<Unit> = runCatching {
        val cleanName = latestVersionName.trim()
        val cleanTitle = releaseTitle.trim()
        val cleanNotes = releaseNotes.trim()
        val cleanUrl = updateUrl.trim()
        val cleanEmail = publishedByEmail.trim()

        require(latestVersionCode in 1..100000) {
            "Version code must be between 1 and 100000."
        }
        require(cleanName.length in 1..40) {
            "Version name must be 1 to 40 characters (for example, 1.1.0)."
        }
        require(minSupportedVersionCode in 1..latestVersionCode) {
            "Minimum supported version code must be between 1 and $latestVersionCode."
        }
        require(cleanTitle.length in 1..120) {
            "Release title must be 1 to 120 characters."
        }
        require(cleanNotes.length <= 2000) {
            "Release notes must be 2000 characters or fewer."
        }
        require(cleanUrl.isEmpty() || (cleanUrl.startsWith("https://") && cleanUrl.length <= 500)) {
            "Update link must be empty (uses Google Play Store) or a valid https:// URL."
        }
        require(cleanEmail.length in 3..200) {
            "Publisher email is required."
        }

        val payload = hashMapOf<String, Any>(
            "latestVersionCode" to latestVersionCode,
            "latestVersionName" to cleanName,
            "minSupportedVersionCode" to minSupportedVersionCode,
            "releaseTitle" to cleanTitle,
            "releaseNotes" to cleanNotes,
            "updateUrl" to cleanUrl,
            "forceUpdate" to forceUpdate,
            "publishedByEmail" to cleanEmail,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        currentReleaseRef.set(payload).await()
    }

    companion object {
        private const val TAG = "AppReleaseRepository"
        const val COLLECTION_APP_RELEASES = "appReleases"
        const val DOC_CURRENT = "current"
    }
}
