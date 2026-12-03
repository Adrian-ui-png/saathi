package com.saathi.app.authentication

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.saathi.app.data.models.BackendUserRole
import com.saathi.app.data.models.UserAccount
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.model.HomeShortcutOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

sealed interface AuthOutcome {
    data class Success(val account: UserAccount) : AuthOutcome
    data class Error(val message: String) : AuthOutcome
}

interface AuthGateway {
    val isCloudConfigured: Boolean
    fun currentUid(): String?
    suspend fun registerAccount(
        name: String,
        email: String,
        password: String,
        role: BackendUserRole
    ): AuthOutcome
    suspend fun loginAccount(
        email: String,
        password: String,
        expectedRole: BackendUserRole
    ): AuthOutcome
    suspend fun restoreSignedInAccount(): UserAccount?
    suspend fun syncFcmToken(token: String? = null)
    fun logout()
}

class FirebaseAuthRepository(
    private val backend: FirebaseBackendClient
) : AuthGateway {

    override val isCloudConfigured: Boolean
        get() = backend.isConfigured

    override fun currentUid(): String? = backend.auth?.currentUser?.uid

    override suspend fun registerAccount(
        name: String,
        email: String,
        password: String,
        role: BackendUserRole
    ): AuthOutcome {
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        if (cleanName.length < 2) {
            return AuthOutcome.Error("Please enter your full name.")
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return AuthOutcome.Error("Please enter a valid email address.")
        }
        if (password.length < 6) {
            return AuthOutcome.Error("Password must be at least 6 characters.")
        }

        val auth = backend.auth
        val db = backend.firestore
        if (auth == null || db == null) {
            return AuthOutcome.Success(
                UserAccount(
                    uid = if (role == BackendUserRole.ELDERLY) "local-senior" else "local-family",
                    name = cleanName,
                    email = cleanEmail,
                    role = role,
                    linkedElderlyIds = emptyList()
                )
            )
        }

        return try {
            val authRes = withTimeout(AUTH_TIMEOUT_MS) {
                auth.createUserWithEmailAndPassword(cleanEmail, password).awaitResult()
            }
            val uid = authRes.user?.uid ?: return AuthOutcome.Error("Account creation failed.")

            val userPayload = hashMapOf<String, Any>(
                "uid" to uid,
                "name" to cleanName,
                "email" to cleanEmail,
                "role" to role.firestoreValue,
                "profilePhoto" to "",
                "linkedElderlyIds" to emptyList<String>(),
                "createdAt" to Timestamp.now(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            // Spark-plan compatible: queue Firestore user & profile creation locally right away,
            // and never block or fail signup after Firebase Auth succeeds if WriteStream is slow/congested.
            val userDocTask = db.collection("users").document(uid).set(userPayload)
            withTimeoutOrNull(FIRESTORE_SIGNUP_SYNC_TIMEOUT_MS) {
                runCatching { userDocTask.awaitResult() }
            }

            if (role == BackendUserRole.ELDERLY) {
                val honorific = cleanName.split(Regex("\\s+")).firstOrNull()?.ifBlank { null } ?: "Appa"
                val profilePayload = mapOf(
                    "name" to cleanName,
                    "honorificName" to honorific,
                    "preferredLanguage" to "en",
                    "textSize" to "LARGE",
                    "simplifiedMode" to false,
                    "voiceAssistantEnabled" to true,
                    "homeShortcuts" to HomeShortcutOption.defaultAll.map { it.name },
                    "scamLinkWarnings" to true,
                    "dailyCheckInReminder" to true,
                    "locationSharingEnabled" to true,
                    "sosCountdownSeconds" to 5,
                    "linkedFamilyMembers" to emptyList<String>(),
                    "createdAt" to Timestamp.now(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "updatedAtMillis" to System.currentTimeMillis(),
                    "updatedByRole" to "SENIOR"
                )
                val profileTask = db.collection("elderlyProfiles").document(uid).set(profilePayload)
                withTimeoutOrNull(FIRESTORE_SIGNUP_SYNC_TIMEOUT_MS) {
                    runCatching { profileTask.awaitResult() }
                }
            }

            val snap = withTimeoutOrNull(1_500L) {
                runCatching { db.collection("users").document(uid).get().awaitResult() }.getOrNull()
            } ?: runCatching {
                db.collection("users").document(uid).get(Source.CACHE).awaitResult()
            }.getOrNull()

            val account = snap?.toUserAccount() ?: UserAccount(
                uid = uid,
                name = cleanName,
                email = cleanEmail,
                role = role
            )
            AuthOutcome.Success(account)
        } catch (_: TimeoutCancellationException) {
            AuthOutcome.Error("Account creation timed out. Please check your internet connection and try again.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            AuthOutcome.Error(err.localizedMessage ?: "Registration failed. Please try again.")
        }
    }

    override suspend fun loginAccount(
        email: String,
        password: String,
        expectedRole: BackendUserRole
    ): AuthOutcome {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || password.length < 6) {
            return AuthOutcome.Error("Enter a valid email and password (min 6 characters).")
        }

        val auth = backend.auth
        val db = backend.firestore
        if (auth == null || db == null) {
            return AuthOutcome.Success(
                UserAccount(
                    uid = if (expectedRole == BackendUserRole.ELDERLY) "local-senior" else "local-family",
                    name = cleanEmail.substringBefore("@").ifBlank {
                        if (expectedRole == BackendUserRole.ELDERLY) "Grandpa" else "Family Member"
                    },
                    email = cleanEmail,
                    role = expectedRole,
                    linkedElderlyIds = emptyList()
                )
            )
        }

        return try {
            val authRes = withTimeout(AUTH_TIMEOUT_MS) {
                auth.signInWithEmailAndPassword(cleanEmail, password).awaitResult()
            }
            val user = authRes.user ?: return AuthOutcome.Error("Sign in failed.")

            val userSnap = withTimeoutOrNull(FIRESTORE_READ_TIMEOUT_MS) {
                runCatching { db.collection("users").document(user.uid).get().awaitResult() }.getOrNull()
            } ?: runCatching {
                db.collection("users").document(user.uid).get(Source.CACHE).awaitResult()
            }.getOrNull()
                ?: return AuthOutcome.Error(
                    "Could not load your account profile right now. Check connection or Firebase quota and try again."
                )

            val account = userSnap.toUserAccount()
                ?: return AuthOutcome.Error("Account profile missing. Please contact support or re-register.")

            if (account.role != expectedRole) {
                auth.signOut()
                return AuthOutcome.Error(
                    "This email belongs to a ${account.role.firestoreValue} account. Please choose the matching role."
                )
            }

            // Never block login on FCM/WriteStream (syncFcmToken runs asynchronously after entering).
            AuthOutcome.Success(account)
        } catch (_: TimeoutCancellationException) {
            AuthOutcome.Error("Sign in timed out. Please check your internet connection and try again.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            AuthOutcome.Error(err.localizedMessage ?: "Invalid email or password.")
        }
    }

    override suspend fun restoreSignedInAccount(): UserAccount? {
        val auth: FirebaseAuth = backend.auth ?: return null
        val db = backend.firestore ?: return null
        val user = auth.currentUser ?: return null
        return withTimeoutOrNull(FIRESTORE_READ_TIMEOUT_MS) {
            runCatching {
                val snap = db.collection("users").document(user.uid).get().awaitResult()
                snap.toUserAccount()
            }.getOrNull()
        } ?: runCatching {
            db.collection("users").document(user.uid).get(Source.CACHE).awaitResult().toUserAccount()
        }.getOrNull()
    }

    override suspend fun syncFcmToken(token: String?) {
        val uid = backend.auth?.currentUser?.uid ?: return
        val db = backend.firestore ?: return
        val activeToken = token ?: backend.fetchFcmTokenOrNull() ?: return
        withTimeoutOrNull(4_000L) {
            runCatching {
                db.collection("users").document(uid)
                    .update(mapOf("fcmToken" to activeToken))
                    .awaitResult()
            }
        }
    }

    private companion object {
        const val AUTH_TIMEOUT_MS = 15_000L
        const val FIRESTORE_READ_TIMEOUT_MS = 8_000L
        const val FIRESTORE_SIGNUP_SYNC_TIMEOUT_MS = 3_500L
    }

    override fun logout() {
        backend.auth?.signOut()
    }
}

private fun DocumentSnapshot.toUserAccount(): UserAccount? {
    if (!exists()) return null
    val role = BackendUserRole.fromFirestore(getString("role")) ?: return null
    val linkedIds = (get("linkedElderlyIds") as? List<*>)
        ?.mapNotNull { it?.toString() }
        .orEmpty()
    return UserAccount(
        uid = id,
        name = getString("name") ?: "",
        email = getString("email") ?: "",
        role = role,
        profilePhoto = getString("profilePhoto") ?: "",
        linkedElderlyIds = linkedIds,
        createdAtMillis = getTimestamp("createdAt")?.toDate()?.time ?: 0L
    )
}
