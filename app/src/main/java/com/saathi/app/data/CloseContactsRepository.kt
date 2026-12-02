package com.saathi.app.data

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.closeContactsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "saathi_close_contacts_store"
)

interface CloseContactsStore {
    val closeContacts: Flow<List<CloseContact>>
    suspend fun saveContacts(contacts: List<CloseContact>)
}

class DataStoreCloseContactsRepository(
    private val context: Context
) : CloseContactsStore {

    private val contactsJsonKey = stringPreferencesKey("close_contacts_json")

    override val closeContacts: Flow<List<CloseContact>> =
        context.closeContactsDataStore.data.map { prefs ->
            decodeContacts(prefs[contactsJsonKey])
        }

    override suspend fun saveContacts(contacts: List<CloseContact>) {
        val encoded = encodeContacts(contacts)
        context.closeContactsDataStore.edit { prefs ->
            prefs[contactsJsonKey] = encoded
        }
    }

    fun copyPhotoToAppStorage(sourceUriString: String?, contactId: String): String? {
        if (sourceUriString.isNullOrBlank()) return null
        val sourceUri = runCatching { Uri.parse(sourceUriString) }.getOrNull() ?: return null
        if (sourceUri.scheme == "file") return sourceUriString

        return runCatching {
            val photosDir = File(context.filesDir, "close_contact_photos").apply {
                if (!exists()) mkdirs()
            }
            val destFile = File(photosDir, "$contactId.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Uri.fromFile(destFile).toString()
        }.getOrNull()
    }

    fun deleteStoredPhotoIfOwned(photoUriString: String?) {
        if (photoUriString.isNullOrBlank()) return
        runCatching {
            val uri = Uri.parse(photoUriString)
            if (uri.scheme == "file") {
                val file = uri.path?.let { File(it) }
                if (file != null && file.absolutePath.contains("close_contact_photos")) {
                    file.delete()
                }
            }
        }
    }

    companion object {
        fun encodeContacts(contacts: List<CloseContact>): String {
            val array = JSONArray()
            contacts.forEach { contact ->
                val obj = JSONObject().apply {
                    put("id", contact.id)
                    put("name", contact.name)
                    put("phone", contact.phone)
                    put("relationship", contact.relationship.name)
                    if (!contact.photoUri.isNullOrBlank()) {
                        put("photoUri", contact.photoUri)
                    }
                }
                array.put(obj)
            }
            return array.toString()
        }

        fun decodeContacts(json: String?): List<CloseContact> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(json)
                buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val phone = obj.optString("phone").takeIf { it.isNotBlank() } ?: continue
                        val rel = ContactRelationship.fromString(obj.optString("relationship"))
                        val photoUri = obj.optString("photoUri").takeIf { it.isNotBlank() }
                        add(
                            CloseContact(
                                id = id,
                                name = name,
                                phone = phone,
                                relationship = rel,
                                photoUri = photoUri
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
