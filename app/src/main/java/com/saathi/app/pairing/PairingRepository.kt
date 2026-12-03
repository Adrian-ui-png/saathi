package com.saathi.app.pairing

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.saathi.app.data.models.FamilyMemberLink
import com.saathi.app.data.models.FamilyMemberPermissions
import com.saathi.app.data.models.GeneratedPairingCode
import com.saathi.app.data.models.PairingRequest
import com.saathi.app.data.models.PairingRequestStatus
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.model.ContactRelationship
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeout
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Date

sealed interface PairingActionResult<out T> {
    data class Success<T>(val value: T) : PairingActionResult<T>
    data class Error(val message: String) : PairingActionResult<Nothing>
}

interface PairingGateway {
    suspend fun generatePairingCode(): PairingActionResult<GeneratedPairingCode>
    suspend fun submitPairingRequest(
        code: String,
        relationship: ContactRelationship
    ): PairingActionResult<String>
    suspend fun respondToPairingRequest(
        requestId: String,
        approve: Boolean,
        permissions: FamilyMemberPermissions = FamilyMemberPermissions()
    ): PairingActionResult<PairingRequestStatus>
    suspend fun revokeFamilyMember(elderlyUid: String, familyUid: String): PairingActionResult<Unit>
    fun observeIncomingPairingRequests(elderlyUid: String): Flow<List<PairingRequest>>
    fun observeSubmittedPairingRequests(familyUid: String): Flow<List<PairingRequest>>
    fun observeLinkedFamilyMembers(elderlyUid: String): Flow<List<FamilyMemberLink>>
}

class FirebasePairingRepository(
    private val backend: FirebaseBackendClient
) : PairingGateway {

    private val secureRandom = SecureRandom()

    private fun hashCode(code: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("saathi-v1:$code".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    override suspend fun generatePairingCode(): PairingActionResult<GeneratedPairingCode> {
        val codeNumber = 10_000_000 + secureRandom.nextInt(90_000_000)
        val plainCode = codeNumber.toString()
        val nowMs = System.currentTimeMillis()
        val expiresAtMs = nowMs + 600_000L // 10 minutes

        val auth = backend.auth
        val db = backend.firestore
        val elderlyUid = auth?.currentUser?.uid
        if (db == null || elderlyUid.isNullOrBlank()) {
            return PairingActionResult.Success(
                GeneratedPairingCode(
                    code = plainCode,
                    expiresAtMillis = expiresAtMs,
                    ttlSeconds = 600
                )
            )
        }

        val codeHash = hashCode(plainCode)
        return try {
            // Self-heal missing users/{uid} doc if an earlier interrupted signup left only Auth created.
            val userRef = db.collection("users").document(elderlyUid)
            val userSnap = kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                runCatching { userRef.get().awaitResult() }.getOrNull()
            }
            if (userSnap != null && !userSnap.exists()) {
                val repairPayload = mapOf(
                    "uid" to elderlyUid,
                    "name" to (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Senior"),
                    "email" to (auth.currentUser?.email ?: ""),
                    "role" to "elderly",
                    "linkedElderlyIds" to emptyList<String>(),
                    "createdAt" to Timestamp.now()
                )
                kotlinx.coroutines.withTimeoutOrNull(3_000L) {
                    runCatching { userRef.set(repairPayload).awaitResult() }
                }
            }

            val payload = mapOf(
                "codeHash" to codeHash,
                "elderlyUid" to elderlyUid,
                "used" to false,
                "createdAt" to Timestamp(Date(nowMs)),
                "expiresAt" to Timestamp(Date(expiresAtMs))
            )
            withTimeout(PAIRING_WRITE_TIMEOUT_MS) {
                db.collection("pairingCodes").document(codeHash).set(payload).awaitResult()
            }
            PairingActionResult.Success(
                GeneratedPairingCode(
                    code = plainCode,
                    expiresAtMillis = expiresAtMs,
                    ttlSeconds = 600
                )
            )
        } catch (_: TimeoutCancellationException) {
            PairingActionResult.Error(
                "Could not reach server to create pairing code (slow connection or Firebase quota). Please try again."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            PairingActionResult.Error(err.localizedMessage ?: "Could not save pairing code.")
        }
    }

    override suspend fun submitPairingRequest(
        code: String,
        relationship: ContactRelationship
    ): PairingActionResult<String> {
        val cleanCode = code.filter { it.isDigit() }
        if (cleanCode.length != 8) {
            return PairingActionResult.Error("Please enter the 8-digit code shown on your parent's phone.")
        }

        val auth = backend.auth
        val db = backend.firestore
        val familyUser = auth?.currentUser
        if (db == null || familyUser == null) {
            return PairingActionResult.Error("Please sign in with Firebase first.")
        }

        val familyUid = familyUser.uid
        val codeHash = hashCode(cleanCode)
        val nowMs = System.currentTimeMillis()

        return try {
            withTimeout(PAIRING_REQUEST_TIMEOUT_MS) {
                // Check rate limit (max 5 attempts per 15 minutes)
                val limitRef = db.collection("pairingAttemptLimits").document(familyUid)
                val limitSnap = limitRef.get().awaitResult()
                var windowStart = nowMs
                var attempts = 0
                if (limitSnap.exists()) {
                    val prevStart = limitSnap.getLong("windowStartMillis") ?: 0L
                    val prevAttempts = (limitSnap.getLong("attempts") ?: 0L).toInt()
                    if (nowMs - prevStart < 15 * 60 * 1000L) {
                        windowStart = prevStart
                        attempts = prevAttempts
                    }
                }
                if (attempts >= 5) {
                    return@withTimeout PairingActionResult.Error(
                        "Too many pairing attempts. Please wait 15 minutes before trying again."
                    )
                }
                limitRef.set(
                    mapOf(
                        "windowStartMillis" to windowStart,
                        "attempts" to (attempts + 1),
                        "lastAttemptMillis" to nowMs
                    )
                ).awaitResult()

                val userSnap = db.collection("users").document(familyUid).get().awaitResult()
                val familyName = userSnap.getString("name")?.ifBlank { null } ?: "Family Member"
                val familyEmail = userSnap.getString("email") ?: (familyUser.email ?: "")

                val codeRef = db.collection("pairingCodes").document(codeHash)
                val requestRef = db.collection("pairingRequests").document()

                db.runTransaction { tx ->
                    val codeSnap = tx.get(codeRef)
                    if (!codeSnap.exists()) {
                        throw IllegalStateException("Invalid 8-digit pairing code.")
                    }
                    val elderlyUid = codeSnap.getString("elderlyUid")
                        ?: throw IllegalStateException("Invalid pairing code.")
                    val used = codeSnap.getBoolean("used") ?: false
                    val expiresAt = codeSnap.getTimestamp("expiresAt")?.toDate()?.time ?: 0L

                    if (used) {
                        throw IllegalStateException("This pairing code has already been used.")
                    }
                    if (expiresAt <= System.currentTimeMillis()) {
                        throw IllegalStateException("This pairing code has expired. Ask for a new code.")
                    }
                    if (elderlyUid == familyUid) {
                        throw IllegalStateException("You cannot connect an account to itself.")
                    }

                    tx.update(
                        codeRef,
                        mapOf(
                            "used" to true,
                            "usedBy" to familyUid,
                            "usedAt" to Timestamp(Date(nowMs))
                        )
                    )

                    tx.set(
                        requestRef,
                        mapOf(
                            "codeHash" to codeHash,
                            "elderlyUid" to elderlyUid,
                            "familyUid" to familyUid,
                            "familyName" to familyName,
                            "familyEmail" to familyEmail,
                            "relationship" to relationship.name,
                            "status" to PairingRequestStatus.PENDING.raw,
                            "createdAt" to Timestamp(Date(nowMs)),
                            "expiresAt" to Timestamp(Date(nowMs + 24 * 60 * 60 * 1000L)),
                            "approvedAt" to null
                        )
                    )
                    requestRef.id
                }.awaitResult()

                PairingActionResult.Success(requestRef.id)
            }
        } catch (_: TimeoutCancellationException) {
            PairingActionResult.Error("Connection timed out while checking pairing code. Please try again.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            PairingActionResult.Error(err.localizedMessage ?: "Pairing request failed.")
        }
    }

    override suspend fun respondToPairingRequest(
        requestId: String,
        approve: Boolean,
        permissions: FamilyMemberPermissions
    ): PairingActionResult<PairingRequestStatus> {
        val auth = backend.auth
        val db = backend.firestore
        val elderlyUid = auth?.currentUser?.uid
        if (db == null || elderlyUid.isNullOrBlank()) {
            return PairingActionResult.Success(
                if (approve) PairingRequestStatus.APPROVED else PairingRequestStatus.REJECTED
            )
        }

        val nowMs = System.currentTimeMillis()
        val requestRef = db.collection("pairingRequests").document(requestId)
        val profileRef = db.collection("elderlyProfiles").document(elderlyUid)

        return runCatching {
            val status = db.runTransaction { tx ->
                val reqSnap = tx.get(requestRef)
                if (!reqSnap.exists()) {
                    throw IllegalStateException("Pairing request not found.")
                }
                val ownerUid = reqSnap.getString("elderlyUid")
                if (ownerUid != elderlyUid) {
                    throw IllegalStateException("Only the senior user can approve this request.")
                }
                val familyUid = reqSnap.getString("familyUid")
                    ?: throw IllegalStateException("Missing family user.")
                val familyName = reqSnap.getString("familyName") ?: "Family Member"
                val relationship = reqSnap.getString("relationship") ?: "OTHER"

                if (approve) {
                    tx.update(
                        requestRef,
                        mapOf(
                            "status" to PairingRequestStatus.APPROVED.raw,
                            "approvedAt" to Timestamp(Date(nowMs))
                        )
                    )
                    tx.set(
                        profileRef.collection("familyMembers").document(familyUid),
                        mapOf(
                            "familyUid" to familyUid,
                            "familyName" to familyName,
                            "relationship" to relationship,
                            "linkedAt" to Timestamp(Date(nowMs)),
                            "permissions" to permissions.toMap()
                        )
                    )
                    tx.update(
                        profileRef,
                        mapOf(
                            "linkedFamilyMembers" to FieldValue.arrayUnion(familyUid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    PairingRequestStatus.APPROVED
                } else {
                    tx.update(
                        requestRef,
                        mapOf(
                            "status" to PairingRequestStatus.REJECTED.raw,
                            "rejectedAt" to Timestamp(Date(nowMs))
                        )
                    )
                    PairingRequestStatus.REJECTED
                }
            }.awaitResult()

            PairingActionResult.Success(status)
        }.getOrElse { err ->
            PairingActionResult.Error(err.localizedMessage ?: "Could not respond to pairing request.")
        }
    }

    override suspend fun revokeFamilyMember(
        elderlyUid: String,
        familyUid: String
    ): PairingActionResult<Unit> {
        val db = backend.firestore ?: return PairingActionResult.Success(Unit)
        return runCatching {
            val profileRef = db.collection("elderlyProfiles").document(elderlyUid)
            db.runTransaction { tx ->
                tx.delete(profileRef.collection("familyMembers").document(familyUid))
                tx.update(
                    profileRef,
                    mapOf("linkedFamilyMembers" to FieldValue.arrayRemove(familyUid))
                )
            }.awaitResult()
            PairingActionResult.Success(Unit)
        }.getOrElse { err ->
            PairingActionResult.Error(err.localizedMessage ?: "Could not remove family member.")
        }
    }

    override fun observeIncomingPairingRequests(elderlyUid: String): Flow<List<PairingRequest>> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("pairingRequests")
                .whereEqualTo("elderlyUid", elderlyUid)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null) return@addSnapshotListener
                    val items = snap.documents.map { doc ->
                        PairingRequest(
                            requestId = doc.id,
                            elderlyUid = doc.getString("elderlyUid") ?: "",
                            familyUid = doc.getString("familyUid") ?: "",
                            familyName = doc.getString("familyName") ?: "Family Member",
                            familyEmail = doc.getString("familyEmail") ?: "",
                            relationship = ContactRelationship.fromString(doc.getString("relationship")),
                            status = PairingRequestStatus.fromRaw(doc.getString("status")),
                            createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                            expiresAtMillis = doc.getTimestamp("expiresAt")?.toDate()?.time ?: 0L,
                            approvedAtMillis = doc.getTimestamp("approvedAt")?.toDate()?.time
                        )
                    }
                        .filter { it.status == PairingRequestStatus.PENDING }
                        .sortedByDescending { it.createdAtMillis }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeSubmittedPairingRequests(familyUid: String): Flow<List<PairingRequest>> {
        val db = backend.firestore ?: return emptyFlow()
        if (familyUid.isBlank() || familyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("pairingRequests")
                .whereEqualTo("familyUid", familyUid)
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null) return@addSnapshotListener
                    val items = snap.documents.map { doc ->
                        PairingRequest(
                            requestId = doc.id,
                            elderlyUid = doc.getString("elderlyUid") ?: "",
                            familyUid = doc.getString("familyUid") ?: "",
                            familyName = doc.getString("familyName") ?: "",
                            familyEmail = doc.getString("familyEmail") ?: "",
                            relationship = ContactRelationship.fromString(doc.getString("relationship")),
                            status = PairingRequestStatus.fromRaw(doc.getString("status")),
                            createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L,
                            expiresAtMillis = doc.getTimestamp("expiresAt")?.toDate()?.time ?: 0L,
                            approvedAtMillis = doc.getTimestamp("approvedAt")?.toDate()?.time
                        )
                    }.sortedByDescending { it.createdAtMillis }
                    trySend(items)
                }
            awaitClose { reg.remove() }
        }
    }

    override fun observeLinkedFamilyMembers(elderlyUid: String): Flow<List<FamilyMemberLink>> {
        val db = backend.firestore ?: return emptyFlow()
        if (elderlyUid.isBlank() || elderlyUid.startsWith("local-")) return emptyFlow()

        return callbackFlow {
            val reg = db.collection("elderlyProfiles")
                .document(elderlyUid)
                .collection("familyMembers")
                .addSnapshotListener { snap, err ->
                    if (err != null || snap == null) return@addSnapshotListener
                    val list = snap.documents.map { doc ->
                        FamilyMemberLink(
                            familyUid = doc.getString("familyUid") ?: doc.id,
                            familyName = doc.getString("familyName") ?: "Family Member",
                            relationship = ContactRelationship.fromString(doc.getString("relationship")),
                            linkedAtMillis = doc.getTimestamp("linkedAt")?.toDate()?.time ?: 0L,
                            permissions = FamilyMemberPermissions.fromMap(doc.get("permissions") as? Map<*, *>)
                        )
                    }
                    trySend(list)
                }
            awaitClose { reg.remove() }
        }
    }

    private companion object {
        const val PAIRING_WRITE_TIMEOUT_MS = 8_000L
        const val PAIRING_REQUEST_TIMEOUT_MS = 12_000L
    }
}
