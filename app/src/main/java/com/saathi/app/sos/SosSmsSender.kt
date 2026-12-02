package com.saathi.app.sos

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.saathi.app.R
import com.saathi.app.data.ContactValidator
import com.saathi.app.i18n.withLanguage
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.SmsDeliveryStatus
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosLocationStatus
import com.saathi.app.model.SosRecipientStatus
import java.util.concurrent.atomic.AtomicInteger

interface SmsStatusListener {
    fun onRecipientStatusUpdated(
        contactId: String,
        attemptId: String,
        status: SmsDeliveryStatus,
        detail: String,
        partSentDelta: Int = 0,
        partDeliveredDelta: Int = 0
    )
}

class SosSmsSender(
    private val context: Context,
    private val listener: SmsStatusListener
) {

    private var isRegistered = false
    private val requestCodeCounter = AtomicInteger(1000)

    private val smsBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            val contactId = intent.getStringExtra(EXTRA_CONTACT_ID) ?: return
            val attemptId = intent.getStringExtra(EXTRA_ATTEMPT_ID) ?: return
            val result = resultCode

            when (intent.action) {
                ACTION_SMS_SENT -> {
                    if (result == Activity.RESULT_OK) {
                        listener.onRecipientStatusUpdated(
                            contactId = contactId,
                            attemptId = attemptId,
                            status = SmsDeliveryStatus.SENT,
                            detail = "Sent from device — awaiting delivery confirmation",
                            partSentDelta = 1
                        )
                    } else {
                        listener.onRecipientStatusUpdated(
                            contactId = contactId,
                            attemptId = attemptId,
                            status = SmsDeliveryStatus.FAILED,
                            detail = mapSmsErrorReason(result, intent)
                        )
                    }
                }

                ACTION_SMS_DELIVERED -> {
                    if (result == Activity.RESULT_OK) {
                        listener.onRecipientStatusUpdated(
                            contactId = contactId,
                            attemptId = attemptId,
                            status = SmsDeliveryStatus.DELIVERED,
                            detail = "Delivered to recipient's phone",
                            partDeliveredDelta = 1
                        )
                    } else {
                        listener.onRecipientStatusUpdated(
                            contactId = contactId,
                            attemptId = attemptId,
                            status = SmsDeliveryStatus.SENT,
                            detail = "Sent (delivery report not confirmed by carrier)"
                        )
                    }
                }
            }
        }
    }

    fun ensureReceiverRegistered() {
        if (isRegistered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_SMS_SENT)
            addAction(ACTION_SMS_DELIVERED)
        }
        ContextCompat.registerReceiver(
            context,
            smsBroadcastReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isRegistered = true
    }

    fun unregister() {
        if (!isRegistered) return
        runCatching { context.unregisterReceiver(smsBroadcastReceiver) }
        isRegistered = false
    }

    fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun checkTelephonyAndSimReadiness(): String? {
        val hasTelephony = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        if (!hasTelephony) {
            return "This device does not support cellular SMS."
        }
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            ?: return "Unable to access SIM card service."

        return when (tm.simState) {
            TelephonyManager.SIM_STATE_ABSENT -> "No SIM card detected. Insert a SIM card to send SOS SMS."
            TelephonyManager.SIM_STATE_PIN_REQUIRED,
            TelephonyManager.SIM_STATE_PUK_REQUIRED,
            TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "SIM card is locked and cannot send SMS."
            TelephonyManager.SIM_STATE_NOT_READY -> "SIM card is not ready yet."
            else -> null
        }
    }

    fun sendAlertToContact(
        contact: CloseContact,
        message: String,
        attemptId: String
    ): SosRecipientStatus {
        ensureReceiverRegistered()

        if (!hasSmsPermission()) {
            return SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.FAILED,
                statusDetail = "SMS permission required. Please allow SMS permission and tap Retry.",
                attemptId = attemptId,
                isPermissionError = true
            )
        }

        val simError = checkTelephonyAndSimReadiness()
        if (simError != null) {
            return SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.FAILED,
                statusDetail = simError,
                attemptId = attemptId
            )
        }

        val cleanPhone = ContactValidator.sanitizeForSms(contact.phone)
        if (cleanPhone.isEmpty()) {
            return SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.FAILED,
                statusDetail = "Invalid phone number format.",
                attemptId = attemptId
            )
        }

        val smsManager = obtainSmsManager()
            ?: return SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.FAILED,
                statusDetail = "SMS service unavailable on this device.",
                attemptId = attemptId
            )

        return try {
            val parts = safeDivideMessage(smsManager, message)
            val totalParts = parts.size.coerceAtLeast(1)
            val sentIntents = ArrayList<PendingIntent>(totalParts)
            val deliveryIntents = ArrayList<PendingIntent>(totalParts)

            for (i in 0 until totalParts) {
                sentIntents.add(
                    createTrackingPendingIntent(
                        action = ACTION_SMS_SENT,
                        contactId = contact.id,
                        attemptId = attemptId
                    )
                )
                deliveryIntents.add(
                    createTrackingPendingIntent(
                        action = ACTION_SMS_DELIVERED,
                        contactId = contact.id,
                        attemptId = attemptId
                    )
                )
            }

            smsManager.sendMultipartTextMessage(
                cleanPhone,
                null,
                parts,
                sentIntents,
                deliveryIntents
            )

            SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.SUBMITTED,
                statusDetail = "Submitted to SIM/carrier — awaiting send confirmation",
                attemptId = attemptId,
                totalParts = totalParts
            )
        } catch (se: SecurityException) {
            SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.FAILED,
                statusDetail = "SMS permission required (${se.localizedMessage ?: "denied"}). Tap Allow SMS Permission.",
                attemptId = attemptId,
                isPermissionError = true
            )
        } catch (ex: Exception) {
            SosRecipientStatus(
                contactId = contact.id,
                contactName = contact.name,
                phone = contact.phone,
                relationship = contact.relationship.label,
                status = SmsDeliveryStatus.FAILED,
                statusDetail = "Could not send SMS: ${ex.localizedMessage ?: "unknown error"}",
                attemptId = attemptId
            )
        }
    }

    private fun safeDivideMessage(smsManager: SmsManager, message: String): ArrayList<String> {
        if (hasPhoneStatePermission()) {
            val systemParts = runCatching { smsManager.divideMessage(message) }.getOrNull()
            if (!systemParts.isNullOrEmpty()) {
                return systemParts
            }
        }
        return splitSmsSafely(message)
    }

    private fun obtainSmsManager(): SmsManager? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
    }

    private fun createTrackingPendingIntent(
        action: String,
        contactId: String,
        attemptId: String
    ): PendingIntent {
        val intent = Intent(action).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_CONTACT_ID, contactId)
            putExtra(EXTRA_ATTEMPT_ID, attemptId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeCounter.incrementAndGet(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun mapSmsErrorReason(resultCode: Int, intent: Intent): String {
        val errorCode = intent.getIntExtra("errorCode", -1)
        return when (resultCode) {
            SmsManager.RESULT_ERROR_NO_SERVICE -> "No cellular signal / network service."
            SmsManager.RESULT_ERROR_RADIO_OFF -> "Mobile radio is off (check Airplane Mode)."
            SmsManager.RESULT_ERROR_NULL_PDU -> "Message format rejected by modem."
            SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "SMS sending limit exceeded."
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> {
                if (errorCode != -1) {
                    "Carrier failed to send (error $errorCode — check SIM/balance)."
                } else {
                    "Carrier failed to send SMS (check SIM or balance)."
                }
            }
            else -> "SMS sending failed (code $resultCode)."
        }
    }

    companion object {
        private const val ACTION_SMS_SENT = "com.saathi.app.SOS_SMS_SENT"
        private const val ACTION_SMS_DELIVERED = "com.saathi.app.SOS_SMS_DELIVERED"
        private const val EXTRA_CONTACT_ID = "extra_contact_id"
        private const val EXTRA_ATTEMPT_ID = "extra_attempt_id"

        fun splitSmsSafely(message: String): ArrayList<String> {
            val hasNonAscii = message.any { it.code > 0x7F }
            val maxCharsPerPart = if (hasNonAscii) 67 else 153
            if (message.length <= maxCharsPerPart) {
                return arrayListOf(message)
            }
            val parts = ArrayList<String>()
            var index = 0
            while (index < message.length) {
                var end = (index + maxCharsPerPart).coerceAtMost(message.length)
                // Never split a UTF-16 surrogate pair (e.g. emoji) across SMS segments
                if (end < message.length && Character.isHighSurrogate(message[end - 1])) {
                    end -= 1
                }
                if (end <= index) {
                    end = (index + 1).coerceAtMost(message.length)
                }
                parts.add(message.substring(index, end))
                index = end
            }
            return parts
        }

        fun buildLocalizedEmergencySmsMessage(
            context: Context,
            language: AppLanguage,
            userName: String,
            locationState: SosLocationState,
            formattedDateTime: String
        ): String {
            val localized = context.withLanguage(language)
            val locationText = locationState.mapsUrl ?: run {
                val reason = when (locationState.status) {
                    SosLocationStatus.PERMISSION_DENIED -> localized.getString(R.string.sos_loc_perm_denied)
                    SosLocationStatus.GPS_DISABLED -> localized.getString(R.string.sos_loc_gps_off)
                    else -> localized.getString(R.string.sos_loc_no_signal)
                }
                localized.getString(R.string.sos_location_unavailable, reason)
            }
            return localized.getString(
                R.string.sos_sms_template,
                userName,
                locationText,
                formattedDateTime
            )
        }

        fun buildEmergencySmsMessage(
            userName: String,
            locationState: SosLocationState,
            formattedDateTime: String
        ): String {
            val locationLine = locationState.mapsUrl
                ?: "Unavailable (${locationState.statusMessage})"
            return buildString {
                appendLine("🚨 SAATHI EMERGENCY ALERT 🚨")
                appendLine()
                appendLine("An elderly family member needs immediate assistance!")
                appendLine()
                appendLine("Name: $userName")
                appendLine()
                appendLine("Location: $locationLine")
                appendLine()
                appendLine("Time: $formattedDateTime")
                appendLine()
                append("Please contact them immediately and provide assistance.")
            }
        }
    }
}
