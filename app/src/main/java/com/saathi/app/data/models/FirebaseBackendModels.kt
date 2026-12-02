package com.saathi.app.data.models

import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.SmsDeliveryStatus
import com.saathi.app.model.SosRecipientStatus
import com.saathi.app.model.UserRole

enum class BackendUserRole(val firestoreValue: String) {
    ELDERLY("elderly"),
    FAMILY("family");

    fun toUiRole(): UserRole = when (this) {
        ELDERLY -> UserRole.SENIOR
        FAMILY -> UserRole.FAMILY
    }

    companion object {
        fun fromFirestore(raw: String?): BackendUserRole? = when (raw?.trim()?.lowercase()) {
            "elderly", "senior" -> ELDERLY
            "family" -> FAMILY
            else -> null
        }

        fun fromUiRole(role: UserRole): BackendUserRole = when (role) {
            UserRole.SENIOR -> ELDERLY
            UserRole.FAMILY -> FAMILY
        }
    }
}

data class UserAccount(
    val uid: String,
    val name: String,
    val email: String,
    val role: BackendUserRole,
    val profilePhoto: String = "",
    val linkedElderlyIds: List<String> = emptyList(),
    val createdAtMillis: Long = 0L
)

data class FamilyMemberPermissions(
    val canManageLanguage: Boolean = true,
    val canManageAccessibility: Boolean = true,
    val canManageShortcuts: Boolean = true,
    val canManageContacts: Boolean = true,
    val canManageEmergencySettings: Boolean = true,
    val canViewLocation: Boolean = true,
    val canManageInterests: Boolean = true
) {
    fun toMap(): Map<String, Boolean> = mapOf(
        "canManageLanguage" to canManageLanguage,
        "canManageAccessibility" to canManageAccessibility,
        "canManageShortcuts" to canManageShortcuts,
        "canManageContacts" to canManageContacts,
        "canManageEmergencySettings" to canManageEmergencySettings,
        "canViewLocation" to canViewLocation,
        "canManageInterests" to canManageInterests
    )

    companion object {
        fun fromMap(raw: Map<*, *>?): FamilyMemberPermissions {
            if (raw == null) return FamilyMemberPermissions()
            return FamilyMemberPermissions(
                canManageLanguage = raw["canManageLanguage"] as? Boolean ?: true,
                canManageAccessibility = raw["canManageAccessibility"] as? Boolean ?: true,
                canManageShortcuts = raw["canManageShortcuts"] as? Boolean ?: true,
                canManageContacts = raw["canManageContacts"] as? Boolean ?: true,
                canManageEmergencySettings = raw["canManageEmergencySettings"] as? Boolean ?: true,
                canViewLocation = raw["canViewLocation"] as? Boolean ?: true,
                canManageInterests = raw["canManageInterests"] as? Boolean ?: true
            )
        }
    }
}

data class FamilyMemberLink(
    val familyUid: String,
    val familyName: String,
    val relationship: ContactRelationship,
    val linkedAtMillis: Long,
    val permissions: FamilyMemberPermissions
)

data class GeneratedPairingCode(
    val code: String,
    val expiresAtMillis: Long,
    val ttlSeconds: Int = 600
)

enum class PairingRequestStatus(val raw: String) {
    PENDING("pending"),
    APPROVED("approved"),
    REJECTED("rejected"),
    EXPIRED("expired");

    companion object {
        fun fromRaw(raw: String?): PairingRequestStatus =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

data class PairingRequest(
    val requestId: String,
    val elderlyUid: String,
    val familyUid: String,
    val familyName: String,
    val familyEmail: String = "",
    val relationship: ContactRelationship = ContactRelationship.OTHER,
    val status: PairingRequestStatus = PairingRequestStatus.PENDING,
    val createdAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val approvedAtMillis: Long? = null
)

data class EmergencyRecipientSmsRecord(
    val contactId: String,
    val contactName: String,
    val phone: String,
    val relationship: String,
    val status: String,
    val statusDetail: String,
    val attemptId: String
) {
    fun toMap(): Map<String, Any> = mapOf(
        "contactId" to contactId,
        "contactName" to contactName,
        "phone" to phone,
        "relationship" to relationship,
        "status" to status,
        "statusDetail" to statusDetail,
        "attemptId" to attemptId
    )

    companion object {
        fun fromSosStatus(s: SosRecipientStatus): EmergencyRecipientSmsRecord =
            EmergencyRecipientSmsRecord(
                contactId = s.contactId,
                contactName = s.contactName,
                phone = s.phone,
                relationship = s.relationship,
                status = s.status.name,
                statusDetail = s.statusDetail,
                attemptId = s.attemptId
            )

        fun fromMap(raw: Map<*, *>?): EmergencyRecipientSmsRecord? {
            if (raw == null) return null
            val contactId = raw["contactId"] as? String ?: return null
            return EmergencyRecipientSmsRecord(
                contactId = contactId,
                contactName = raw["contactName"] as? String ?: "Contact",
                phone = raw["phone"] as? String ?: "",
                relationship = raw["relationship"] as? String ?: "OTHER",
                status = raw["status"] as? String ?: SmsDeliveryStatus.PENDING.name,
                statusDetail = raw["statusDetail"] as? String ?: "",
                attemptId = raw["attemptId"] as? String ?: ""
            )
        }
    }
}

data class EmergencyAlertDocument(
    val alertId: String,
    val elderlyUid: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationUrl: String = "",
    val timestampMillis: Long = 0L,
    val status: String = "active",
    val recipientStatuses: List<EmergencyRecipientSmsRecord> = emptyList()
)
