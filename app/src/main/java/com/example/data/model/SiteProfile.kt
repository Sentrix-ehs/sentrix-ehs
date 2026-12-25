package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SiteProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyName: String = "",
    val siteName: String = "",
    val siteLocation: String = "",
    val logoBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val isComplete: Boolean
        get() = companyName.isNotBlank() && siteName.isNotBlank() && siteLocation.isNotBlank()

    @get:Exclude
    val headerTitle: String
        get() = companyName.ifBlank { "SENTRIX" }

    @get:Exclude
    val headerSubtitle: String
        get() = listOf(siteName, siteLocation).filter { it.isNotBlank() }.joinToString(" • ")
}
