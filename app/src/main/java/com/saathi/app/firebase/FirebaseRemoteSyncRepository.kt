package com.saathi.app.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.ElderlyTextSize
import com.saathi.app.model.HomeShortcutOption
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class AuthSessionResult(
    val success: Boolean,
    val uid: String? = null,
    val elderlyId: String? = null,
    val errorMessage: String? = null
)

interface RemoteSyncGateway {
    val isCloudConfigured: Boolean
    fun currentUid(): String?
    suspend fun signInSeniorSession(name: String, pairingCode: String): AuthSessionResult
    suspend fun signInFamilySession(
        email: String,
        password: String,
        createAccount: Boolean,
        familyName: String,
        pairingCode: String
    ): AuthSessionResult
    suspend fun linkElderlyByPairingCode(pairingCode: String): AuthSessionResult
    fun observeElderlyConfig(elderlyId: String): Flow<RemoteElderlyConfig>
    fun observeRemoteContacts(elderlyId: String): Flow<List<CloseContact>>
    suspend fun pushElderlyConfig(config: RemoteElderlyConfig, updatedBy: UserRole)
    suspend fun pushContacts(elderlyId: String, contacts: List<CloseContact>)
    suspend fun pushAssistanceRequest(elderlyId: String, senderName: String, message: String)
    fun signOut()
}

class FirebaseRemoteSyncRepository(
    private val context: Context
) : RemoteSyncGateway {

    override val isCloudConfigured: Boolean by lazy {
        runCatching {
            FirebaseApp.getApps(context).isNotEmpty() ||
                FirebaseApp.initializeApp(context) != null
        }.getOrDefault(false)
    }

    private val auth: FirebaseAuth?
        get() = if (isCloudConfigured) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null

    private val firestore: FirebaseFirestore? by lazy {
        if (!isCloudConfigured) return@lazy null
        runCatching {
            FirebaseFirestore.getInstance().apply {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    .build()
            }
        }.getOrNull()
    }

    override fun currentUid(): String? = auth?.currentUser?.uid

    override suspend fun signInSeniorSession(name: String, pairingCode: String): AuthSessionResult {
        val firebaseAuth = auth ?: return AuthSessionResult(
            success = true,
            uid = "local-senior",
            elderlyId = "default-appa-profile"
        )
        val db = firestore ?: return AuthSessionResult(
            success = true,
            uid = "local-senior",
            elderlyId = "default-appa-profile"
        )

        val user = firebaseAuth.currentUser ?: signInAnonymouslyAwait(firebaseAuth)
            ?: return AuthSessionResult(success = false, errorMessage = "Unable to start Firebase session.")

        val uid = user.uid
        val normalizedCode = pairingCode.trim().uppercase().ifEmpty { "SAATHI-7429" }

        runCatching {
            setDocumentAwait(
                db.collection("users").document(uid),
                mapOf(
                    "role" to UserRole.SENIOR.name,
                    "name" to name
                )
            )
            val profileRef = db.collection("elderlyProfiles").document(uid)
            val existing = getDocumentExistsAwait(profileRef)
            if (!existing) {
                setDocumentAwait(
                    profileRef,
                    mapOf(
                        "name" to name,
                        "honorificName" to "Appa",
                        "pairingCode" to normalizedCode,
                        "preferredLanguage" to AppLanguage.ENGLISH.code,
                        "textSize" to ElderlyTextSize.LARGE.name,
                        "simplifiedMode" to false,
                        "voiceAssistantEnabled" to true,
                        "homeShortcuts" to HomeShortcutOption.defaultAll.map { it.name },
                        "scamLinkWarnings" to true,
                        "dailyCheckInReminder" to true,
                        "locationSharingEnabled" to true,
                        "sosCountdownSeconds" to 5,
                        "linkedFamilyMembers" to emptyList<String>(),
                        "updatedAtMillis" to System.currentTimeMillis()
                    )
                )
            }
            setDocumentAwait(
                db.collection("pairingCodes").document(normalizedCode),
                mapOf(
                    "elderlyId" to uid,
                    "ownerUid" to uid
                )
            )
        }

        return AuthSessionResult(success = true, uid = uid, elderlyId = uid)
    }

    override suspend fun signInFamilySession(
        email: String,
        password: String,
        createAccount: Boolean,
        familyName: String,
        pairingCode: String
    ): AuthSessionResult {
        val firebaseAuth = auth ?: return AuthSessionResult(
            success = true,
            uid = "local-family",
            elderlyId = "default-appa-profile"
        )
        val db = firestore ?: return AuthSessionResult(
            success = true,
            uid = "local-family",
            elderlyId = "default-appa-profile"
        )

        val user = if (email.isNotBlank() && password.length >= 6) {
            signInOrCreateEmailAwait(firebaseAuth, email.trim(), password, createAccount)
                ?: return AuthSessionResult(
                    success = false,
                    errorMessage = "Authentication failed. Check email and password (min 6 chars)."
                )
        } else {
            firebaseAuth.currentUser ?: signInAnonymouslyAwait(firebaseAuth)
                ?: return AuthSessionResult(success = false, errorMessage = "Unable to authenticate.")
        }

        val uid = user.uid
        runCatching {
            setDocumentAwait(
                db.collection("users").document(uid),
                mapOf(
                    "role" to UserRole.FAMILY.name,
                    "name" to familyName.ifBlank { "Family Member" }
                )
            )
        }

        return if (pairingCode.isNotBlank()) {
            linkElderlyByPairingCode(pairingCode)
        } else {
            AuthSessionResult(success = true, uid = uid, elderlyId = "default-appa-profile")
        }
    }

    override suspend fun linkElderlyByPairingCode(pairingCode: String): AuthSessionResult {
        val firebaseAuth = auth
        val db = firestore
        val code = pairingCode.trim().uppercase()
        if (code.isEmpty()) {
            return AuthSessionResult(success = false, errorMessage = "Enter a valid pairing code.")
        }
        if (firebaseAuth == null || db == null) {
            return AuthSessionResult(
                success = true,
                uid = "local-family",
                elderlyId = "default-appa-profile"
            )
        }

        val uid = (firebaseAuth.currentUser ?: signInAnonymouslyAwait(firebaseAuth))?.uid
            ?: return AuthSessionResult(success = false, errorMessage = "Sign in required to pair.")

        return runCatching {
            val codeSnapshot = getDocumentSnapshotAwait(db.collection("pairingCodes").document(code))
            val elderlyId = codeSnapshot?.getString("elderlyId")
            if (elderlyId.isNullOrBlank()) {
                AuthSessionResult(
                    success = false,
                    errorMessage = "No parent profile found for code $code."
                )
            } else {
                updateDocumentAwait(
                    db.collection("elderlyProfiles").document(elderlyId),
                    mapOf("linkedFamilyMembers" to FieldValue.arrayUnion(uid))
                )
                updateDocumentAwait(
                    db.collection("users").document(uid),
                    mapOf("linkedElderlyIds" to FieldValue.arrayUnion(elderlyId))
                )
                AuthSessionResult(success = true, uid = uid, elderlyId = elderlyId)
            }
        }.getOrElse { err ->
            AuthSessionResult(
                success = false,
                errorMessage = err.localizedMessage ?: "Could not link pairing code."
            )
        }
    }

    override fun observeElderlyConfig(elderlyId: String): Flow<RemoteElderlyConfig> {
        val db = firestore ?: return emptyFlow()
        if (elderlyId.isBlank() || elderlyId == "local-senior") return emptyFlow()

        return callbackFlow {
            val registration = db.collection("elderlyProfiles")
                .document(elderlyId)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                    val shortcutsRaw = (snapshot.get("homeShortcuts") as? List<*>)
                        ?.mapNotNull { item ->
                            runCatching { HomeShortcutOption.valueOf(item.toString()) }.getOrNull()
                        }?.toSet()
                        ?: HomeShortcutOption.defaultAll
                    val linkedMembers = (snapshot.get("linkedFamilyMembers") as? List<*>)
                        ?.mapNotNull { it?.toString() }
                        .orEmpty()

                    fun stringList(field: String): List<String> =
                        (snapshot.get(field) as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }.orEmpty()

                    val config = RemoteElderlyConfig(
                        elderlyId = elderlyId,
                        elderlyName = snapshot.getString("name") ?: "Ramesh Sharma",
                        honorificName = snapshot.getString("honorificName") ?: "Appa",
                        pairingCode = snapshot.getString("pairingCode") ?: "SAATHI-7429",
                        preferredLanguage = AppLanguage.fromCode(snapshot.getString("preferredLanguage")),
                        textSize = ElderlyTextSize.fromString(snapshot.getString("textSize")),
                        simplifiedMode = snapshot.getBoolean("simplifiedMode") ?: false,
                        voiceAssistantEnabled = snapshot.getBoolean("voiceAssistantEnabled") ?: true,
                        enabledHomeShortcuts = shortcutsRaw,
                        scamLinkWarnings = snapshot.getBoolean("scamLinkWarnings") ?: true,
                        dailyCheckInReminder = snapshot.getBoolean("dailyCheckInReminder") ?: true,
                        locationSharingEnabled = snapshot.getBoolean("locationSharingEnabled") ?: true,
                        sosCountdownSeconds = (snapshot.getLong("sosCountdownSeconds") ?: 5L).toInt(),
                        lastLatitude = snapshot.getDouble("lastLatitude"),
                        lastLongitude = snapshot.getDouble("lastLongitude"),
                        lastLocationUrl = snapshot.getString("lastLocationUrl"),
                        lastLocationAddress = snapshot.getString("lastLocationAddress"),
                        lastLocationUpdatedAtMillis = snapshot.getLong("lastLocationUpdatedAtMillis") ?: 0L,
                        locationPingRequestedAtMillis = snapshot.getLong("locationPingRequestedAtMillis") ?: 0L,
                        lastCheckInDate = snapshot.getString("lastCheckInDate"),
                        lastCheckInTime = snapshot.getString("lastCheckInTime"),
                        lastCheckInAtMillis = snapshot.getLong("lastCheckInAtMillis") ?: 0L,
                        linkedFamilyMembers = linkedMembers,
                        updatedByRole = snapshot.getString("updatedByRole")?.let { raw ->
                            runCatching { UserRole.valueOf(raw) }.getOrNull()
                        },
                        updatedAtMillis = snapshot.getLong("updatedAtMillis") ?: 0L,
                        interests = stringList("interests"),
                        socialPreferences = stringList("socialPreferences"),
                        preferredActivityTime = snapshot.getString("preferredActivityTime") ?: "",
                        activityPreference = snapshot.getString("activityPreference") ?: "",
                        activityIntensity = snapshot.getString("activityIntensity") ?: "",
                        favoriteActivities = stringList("favoriteActivities"),
                        dislikedActivities = stringList("dislikedActivities"),
                        activitiesToAvoid = stringList("activitiesToAvoid"),
                        familyNotes = snapshot.getString("familyNotes") ?: "",
                        interestsSetupCompleted = snapshot.getBoolean("interestsSetupCompleted") ?: false,
                        interestsUpdatedAtMillis = snapshot.getLong("interestsUpdatedAtMillis") ?: 0L,
                        interestsUpdatedByRole = snapshot.getString("interestsUpdatedByRole")?.let { raw ->
                            runCatching { UserRole.valueOf(raw) }.getOrNull()
                        }
                    )
                    trySend(config)
                }
            awaitClose { registration.remove() }
        }
    }

    override fun observeRemoteContacts(elderlyId: String): Flow<List<CloseContact>> {
        val db = firestore ?: return emptyFlow()
        if (elderlyId.isBlank() || elderlyId == "local-senior") return emptyFlow()

        return callbackFlow {
            val registration = db.collection("elderlyProfiles")
                .document(elderlyId)
                .collection("contacts")
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) return@addSnapshotListener
                    val contacts = snapshot.documents.mapNotNull { doc ->
                        val name = doc.getString("name") ?: return@mapNotNull null
                        val phone = doc.getString("phoneNumber") ?: return@mapNotNull null
                        val rel = ContactRelationship.fromString(doc.getString("relationship"))
                        val photo = doc.getString("photoUri")
                        CloseContact(
                            id = doc.id,
                            name = name,
                            phone = phone,
                            relationship = rel,
                            photoUri = photo
                        )
                    }
                    trySend(contacts)
                }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun pushElderlyConfig(config: RemoteElderlyConfig, updatedBy: UserRole) {
        val db = firestore ?: return
        if (config.elderlyId.isBlank() || config.elderlyId == "local-senior") return

        val payload = mapOf(
            "name" to config.elderlyName,
            "honorificName" to config.honorificName,
            "pairingCode" to config.pairingCode,
            "preferredLanguage" to config.preferredLanguage.code,
            "textSize" to config.textSize.name,
            "simplifiedMode" to config.simplifiedMode,
            "voiceAssistantEnabled" to config.voiceAssistantEnabled,
            "homeShortcuts" to config.enabledHomeShortcuts.map { it.name },
            "scamLinkWarnings" to config.scamLinkWarnings,
            "dailyCheckInReminder" to config.dailyCheckInReminder,
            "locationSharingEnabled" to config.locationSharingEnabled,
            "sosCountdownSeconds" to config.sosCountdownSeconds,
            "interests" to config.interests,
            "socialPreferences" to config.socialPreferences,
            "preferredActivityTime" to config.preferredActivityTime,
            "activityPreference" to config.activityPreference,
            "activityIntensity" to config.activityIntensity,
            "favoriteActivities" to config.favoriteActivities,
            "dislikedActivities" to config.dislikedActivities,
            "activitiesToAvoid" to config.activitiesToAvoid,
            "familyNotes" to config.familyNotes,
            "interestsSetupCompleted" to config.interestsSetupCompleted,
            "interestsUpdatedAtMillis" to config.interestsUpdatedAtMillis,
            "updatedByRole" to updatedBy.name,
            "updatedAtMillis" to System.currentTimeMillis()
        )
        runCatching {
            setDocumentAwait(
                db.collection("elderlyProfiles").document(config.elderlyId),
                payload
            )
        }
    }

    override suspend fun pushContacts(elderlyId: String, contacts: List<CloseContact>) {
        val db = firestore ?: return
        if (elderlyId.isBlank() || elderlyId == "local-senior") return

        runCatching {
            val contactsRef = db.collection("elderlyProfiles").document(elderlyId).collection("contacts")
            val existingDocs = getCollectionDocumentsAwait(contactsRef)
            val newIds = contacts.map { it.id }.toSet()

            // Remove deleted contacts
            existingDocs.filter { it !in newIds }.forEach { oldId ->
                deleteDocumentAwait(contactsRef.document(oldId))
            }

            // Upsert current contacts
            contacts.forEach { contact ->
                val data = mutableMapOf<String, Any>(
                    "name" to contact.name,
                    "phoneNumber" to contact.phone,
                    "relationship" to contact.relationship.name
                )
                if (!contact.photoUri.isNullOrBlank()) {
                    data["photoUri"] = contact.photoUri
                }
                setDocumentAwait(contactsRef.document(contact.id), data)
            }
        }
    }

    override suspend fun pushAssistanceRequest(elderlyId: String, senderName: String, message: String) {
        val db = firestore ?: return
        if (elderlyId.isBlank() || elderlyId == "local-senior") return

        runCatching {
            setDocumentAwait(
                db.collection("elderlyProfiles")
                    .document(elderlyId)
                    .collection("alerts")
                    .document("assist-${System.currentTimeMillis()}"),
                mapOf(
                    "title" to "$senderName requested assistance",
                    "detail" to message,
                    "timestampMillis" to System.currentTimeMillis(),
                    "isResolved" to false
                )
            )
        }
    }

    override fun signOut() {
        auth?.signOut()
    }

    private suspend fun signInAnonymouslyAwait(auth: FirebaseAuth) =
        suspendCancellableCoroutine { cont ->
            auth.signInAnonymously()
                .addOnSuccessListener { if (cont.isActive) cont.resume(it.user) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }

    private suspend fun signInOrCreateEmailAwait(
        auth: FirebaseAuth,
        email: String,
        password: String,
        createAccount: Boolean
    ) = suspendCancellableCoroutine { cont ->
        val task = if (createAccount) {
            auth.createUserWithEmailAndPassword(email, password)
        } else {
            auth.signInWithEmailAndPassword(email, password)
        }
        task.addOnSuccessListener { if (cont.isActive) cont.resume(it.user) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
    }

    private suspend fun getDocumentExistsAwait(ref: com.google.firebase.firestore.DocumentReference): Boolean =
        suspendCancellableCoroutine { cont ->
            ref.get()
                .addOnSuccessListener { if (cont.isActive) cont.resume(it.exists()) }
                .addOnFailureListener { if (cont.isActive) cont.resume(false) }
        }

    private suspend fun getDocumentSnapshotAwait(
        ref: com.google.firebase.firestore.DocumentReference
    ): com.google.firebase.firestore.DocumentSnapshot? =
        suspendCancellableCoroutine { cont ->
            ref.get()
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }

    private suspend fun getCollectionDocumentsAwait(
        ref: com.google.firebase.firestore.CollectionReference
    ): List<String> = suspendCancellableCoroutine { cont ->
        ref.get()
            .addOnSuccessListener { snap ->
                if (cont.isActive) cont.resume(snap.documents.map { it.id })
            }
            .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
    }

    private suspend fun setDocumentAwait(
        ref: com.google.firebase.firestore.DocumentReference,
        data: Map<String, Any>
    ): Unit = suspendCancellableCoroutine { cont ->
        ref.set(data, SetOptions.merge())
            .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
            .addOnFailureListener { if (cont.isActive) cont.resume(Unit) }
    }

    private suspend fun updateDocumentAwait(
        ref: com.google.firebase.firestore.DocumentReference,
        data: Map<String, Any>
    ): Unit = suspendCancellableCoroutine { cont ->
        ref.update(data)
            .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
            .addOnFailureListener { if (cont.isActive) cont.resume(Unit) }
    }

    private suspend fun deleteDocumentAwait(
        ref: com.google.firebase.firestore.DocumentReference
    ): Unit = suspendCancellableCoroutine { cont ->
        ref.delete()
            .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
            .addOnFailureListener { if (cont.isActive) cont.resume(Unit) }
    }
}
