package com.saathi.app.data.remote

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Safe wrapper around Firebase SDK singletons.
 * Automatically checks whether `google-services.json` / FirebaseApp is initialized so
 * offline development and unit tests never crash if credentials are not configured yet.
 */
class FirebaseBackendClient(
    private val context: Context
) {
    val isConfigured: Boolean by lazy {
        runCatching {
            FirebaseApp.getApps(context).isNotEmpty() ||
                FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    val auth: FirebaseAuth?
        get() = if (isConfigured) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    val firestore: FirebaseFirestore? by lazy {
        if (!isConfigured) return@lazy null
        runCatching {
            FirebaseFirestore.getInstance().apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            }
        }.getOrNull()
    }

    val functions: FirebaseFunctions?
        get() = if (isConfigured) runCatching { FirebaseFunctions.getInstance() }.getOrNull() else null

    val messaging: FirebaseMessaging?
        get() = if (isConfigured) runCatching { FirebaseMessaging.getInstance() }.getOrNull() else null

    suspend fun callFunction(name: String, data: Map<String, Any?> = emptyMap()): Map<String, Any?> {
        val fn = functions ?: error("Firebase is not configured.")
        val result = fn.getHttpsCallable(name).call(data).awaitResult()
        @Suppress("UNCHECKED_CAST")
        return (result.getData() as? Map<String, Any?>).orEmpty()
    }

    suspend fun fetchFcmTokenOrNull(): String? {
        val msg = messaging ?: return null
        return withTimeoutOrNull(4_000L) {
            runCatching { msg.token.awaitResult() }.getOrNull()
        }
    }
}

suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { value ->
        if (cont.isActive) cont.resume(value)
    }
    addOnFailureListener { err ->
        if (cont.isActive) cont.resumeWithException(err)
    }
    addOnCanceledListener {
        cont.cancel()
    }
}
