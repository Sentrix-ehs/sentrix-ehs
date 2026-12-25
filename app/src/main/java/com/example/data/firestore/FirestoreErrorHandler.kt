package com.example.data.firestore

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?
): Exception {
    if (BuildConfig.DEBUG) {
        val user = Firebase.auth.currentUser
        val payload = JSONObject().apply {
            put("error", error.message ?: error.toString())
            put("operationType", operationType.name)
            put("path", path ?: "")
            put("authInfo", JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
                put("isAnonymous", user?.isAnonymous ?: false)
                put("providerId", user?.providerId ?: JSONObject.NULL)
            })
        }
        Log.e("FirestoreError", payload.toString(), error)
    } else {
        val errorCode = (error as? FirebaseFirestoreException)?.code?.name ?: error::class.java.simpleName
        val safeCollection = path?.substringBefore("/")?.take(48).orEmpty()
        Log.e("FirestoreError", "op=${operationType.name} collection=$safeCollection code=$errorCode")
    }
    return if (error is Exception) error else RuntimeException(error.message ?: "Firestore operation failed", error)
}
