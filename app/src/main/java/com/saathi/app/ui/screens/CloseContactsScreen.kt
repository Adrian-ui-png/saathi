package com.saathi.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saathi.app.R
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.state.ContactSaveResult
import com.saathi.app.ui.components.ContactAvatarCircle
import com.saathi.app.ui.components.SaathiSurfaceCard
import com.saathi.app.ui.theme.BorderSoft
import com.saathi.app.ui.theme.CardWhite
import com.saathi.app.ui.theme.CreamBackground
import com.saathi.app.ui.theme.DeepTeal
import com.saathi.app.ui.theme.DeepTealContainer
import com.saathi.app.ui.theme.EmergencyRed
import com.saathi.app.ui.theme.LightBlue
import com.saathi.app.ui.theme.LightBlueAccent
import com.saathi.app.ui.theme.SaathiTheme
import com.saathi.app.ui.theme.SoftMint
import com.saathi.app.ui.theme.SoftMintAccent
import com.saathi.app.ui.theme.TextPrimary
import com.saathi.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloseContactsScreen(
    contacts: List<CloseContact>,
    onSaveContact: (
        editingId: String?,
        name: String,
        phone: String,
        relationship: ContactRelationship,
        photoUri: String?
    ) -> ContactSaveResult,
    onDeleteContact: (String) -> Unit,
    onCallContact: (CloseContact) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showFormSheet by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<CloseContact?>(null) }
    var pendingDeleteContact by remember { mutableStateOf<CloseContact?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Minimalist header matching target UI ("<   My Contacts")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    tint = TextPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = stringResource(R.string.contacts_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            if (contacts.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CloseContactsEmptyState(
                        onAddFirstClick = {
                            editingContact = null
                            showFormSheet = true
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(contacts, key = { it.id }) { contact ->
                        CloseContactCard(
                            contact = contact,
                            onCallClick = { onCallContact(contact) },
                            onEditClick = {
                                editingContact = contact
                                showFormSheet = true
                            },
                            onDeleteClick = {
                                pendingDeleteContact = contact
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Prominent bottom pill CTA matching target UI ("+ Add Contact")
            Button(
                onClick = {
                    editingContact = null
                    showFormSheet = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.contacts_add_button),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showFormSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFormSheet = false },
            containerColor = CreamBackground,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            AddOrEditCloseContactSheet(
                existing = editingContact,
                onSave = { name, phone, relationship, photoUri ->
                    val result = onSaveContact(
                        editingContact?.id,
                        name,
                        phone,
                        relationship,
                        photoUri
                    )
                    if (result is ContactSaveResult.Success) {
                        showFormSheet = false
                    }
                    result
                },
                onCancel = { showFormSheet = false }
            )
        }
    }

    pendingDeleteContact?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteContact = null },
            containerColor = Color.White,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = stringResource(R.string.contacts_delete_title, target.name),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.contacts_delete_confirm_msg, target.name, target.phone),
                    style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteContact(target.id)
                        pendingDeleteContact = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmergencyRed)
                ) {
                    Text(
                        text = stringResource(R.string.contacts_delete_yes),
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { pendingDeleteContact = null },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.contacts_keep),
                        style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary)
                    )
                }
            }
        )
    }
}

@Composable
private fun CloseContactsEmptyState(
    onAddFirstClick: () -> Unit
) {
    SaathiSurfaceCard(
        containerColor = CardWhite,
        borderColor = BorderSoft,
        contentPadding = PaddingValues(28.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(SoftMint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GroupAdd,
                    contentDescription = null,
                    tint = SoftMintAccent,
                    modifier = Modifier.size(42.dp)
                )
            }

            Text(
                text = stringResource(R.string.contacts_empty_message),
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.contacts_empty_hint),
                style = MaterialTheme.typography.bodyLarge.copy(color = TextSecondary),
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onAddFirstClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
            ) {
                Text(
                    text = stringResource(R.string.contacts_add_first),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }
}

@Composable
private fun CloseContactCard(
    contact: CloseContact,
    onCallClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val (bg, tint) = contact.avatarColors
    var menuExpanded by remember { mutableStateOf(false) }

    SaathiSurfaceCard(
        onClick = onEditClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        elevation = 2.dp,
        cornerRadius = 22.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ContactAvatarCircle(
                initials = contact.initials,
                backgroundColor = bg,
                contentColor = tint,
                photoUri = contact.photoUri,
                size = 56.dp
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = contact.name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "${contact.relationship.localizedLabel()} • ${contact.phone}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextSecondary
                    )
                )
            }

            // Circular deep-teal call button matching target UI
            Surface(
                onClick = onCallClick,
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                color = DeepTeal
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "${stringResource(R.string.common_call)} ${contact.name}",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "${stringResource(R.string.common_edit)} ${contact.name}",
                        tint = TextSecondary
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.contacts_edit_item)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Edit, contentDescription = null, tint = DeepTeal)
                        },
                        onClick = {
                            menuExpanded = false
                            onEditClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.contacts_delete_item), color = EmergencyRed) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = EmergencyRed)
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOrEditCloseContactSheet(
    existing: CloseContact?,
    onSave: (
        name: String,
        phone: String,
        relationship: ContactRelationship,
        photoUri: String?
    ) -> ContactSaveResult,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var relationship by remember(existing) {
        mutableStateOf(existing?.relationship ?: ContactRelationship.SON)
    }
    var photoUri by remember(existing) { mutableStateOf(existing?.photoUri) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var pickerHint by remember { mutableStateOf<String?>(null) }

    val contactBookLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val dataUri = result.data?.data
            if (dataUri != null) {
                val picked = readPickedPhoneContact(context, dataUri)
                if (picked != null) {
                    name = picked.name
                    phone = picked.phone
                    if (picked.photoUri != null && photoUri == null) {
                        photoUri = picked.photoUri
                    }
                    nameError = null
                    phoneError = null
                    pickerHint = context.getString(R.string.contacts_picker_imported)
                } else {
                    pickerHint = context.getString(R.string.contacts_picker_no_number)
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = uri.toString()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 10.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(
                if (existing == null) R.string.contacts_form_add_title else R.string.contacts_form_edit_title
            ),
            style = MaterialTheme.typography.headlineSmall.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )

        OutlinedButton(
            onClick = {
                val pickIntent = Intent(
                    Intent.ACTION_PICK,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                )
                runCatching { contactBookLauncher.launch(pickIntent) }
                    .onFailure {
                        pickerHint = context.getString(R.string.contacts_picker_unavailable)
                    }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = LightBlue.copy(alpha = 0.55f)
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.ContactPhone,
                contentDescription = null,
                tint = LightBlueAccent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.contacts_pick_from_book),
                style = MaterialTheme.typography.titleSmall.copy(
                    color = LightBlueAccent,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        if (pickerHint != null) {
            Text(
                text = pickerHint!!,
                style = MaterialTheme.typography.bodySmall.copy(color = DeepTeal)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val preview = CloseContact("tmp", name.ifBlank { "S C" }, phone, relationship, photoUri)
            val (bg, tint) = preview.avatarColors
            ContactAvatarCircle(
                initials = preview.initials,
                backgroundColor = bg,
                contentColor = tint,
                photoUri = photoUri,
                size = 64.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddAPhoto,
                        contentDescription = null,
                        tint = DeepTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (photoUri == null) R.string.contacts_add_photo else R.string.contacts_change_photo
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(color = DeepTeal)
                    )
                }
                if (photoUri != null) {
                    TextButton(onClick = { photoUri = null }) {
                        Text(stringResource(R.string.contacts_remove_photo), color = EmergencyRed)
                    }
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = {
                name = it
                nameError = null
            },
            label = { Text(stringResource(R.string.contacts_full_name)) },
            placeholder = { Text("Family member's name") },
            leadingIcon = {
                Icon(Icons.Rounded.Person, contentDescription = null, tint = DeepTeal)
            },
            isError = nameError != null,
            supportingText = nameError?.let { err -> { Text(err) } },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DeepTeal,
                unfocusedBorderColor = BorderSoft
            ),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = phone,
            onValueChange = {
                phone = it
                phoneError = null
            },
            label = { Text(stringResource(R.string.contacts_phone_number)) },
            placeholder = { Text("+91 98450 11234") },
            leadingIcon = {
                Icon(Icons.Rounded.Phone, contentDescription = null, tint = DeepTeal)
            },
            isError = phoneError != null,
            supportingText = phoneError?.let { err -> { Text(err) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DeepTeal,
                unfocusedBorderColor = BorderSoft
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = stringResource(R.string.contacts_relationship),
            style = MaterialTheme.typography.titleMedium.copy(
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ContactRelationship.entries.forEach { rel ->
                val selected = relationship == rel
                FilterChip(
                    selected = selected,
                    onClick = { relationship = rel },
                    label = {
                        Text(
                            text = rel.localizedLabel(),
                            maxLines = 1,
                            softWrap = false,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = DeepTealContainer,
                        selectedLabelColor = DeepTeal
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
            onClick = {
                val res = onSave(name, phone, relationship, photoUri)
                if (res is ContactSaveResult.ValidationError) {
                    nameError = res.nameError
                    phoneError = res.phoneError
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = DeepTeal)
        ) {
            Text(
                text = stringResource(
                    if (existing == null) R.string.contacts_save_new else R.string.contacts_save_changes
                ),
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        OutlinedButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = CircleShape
        ) {
            Text(
                text = stringResource(R.string.common_cancel),
                style = MaterialTheme.typography.titleSmall.copy(color = TextSecondary)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
internal fun ContactRelationship.localizedLabel(): String = when (this) {
    ContactRelationship.SON -> stringResource(R.string.rel_son)
    ContactRelationship.DAUGHTER -> stringResource(R.string.rel_daughter)
    ContactRelationship.SPOUSE -> stringResource(R.string.rel_spouse)
    ContactRelationship.RELATIVE -> stringResource(R.string.rel_relative)
    ContactRelationship.FRIEND -> stringResource(R.string.rel_friend)
    ContactRelationship.OTHER -> stringResource(R.string.rel_other)
}

private data class PickedPhoneContact(
    val name: String,
    val phone: String,
    val photoUri: String?
)

private fun readPickedPhoneContact(
    context: Context,
    contactUri: android.net.Uri
): PickedPhoneContact? {
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.CommonDataKinds.Phone.PHOTO_URI
    )
    return runCatching {
        context.contentResolver.query(contactUri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val phoneIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)
            val displayName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
            val number = if (phoneIdx >= 0) cursor.getString(phoneIdx).orEmpty() else ""
            val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
            if (number.isBlank()) null else PickedPhoneContact(displayName, number, photo)
        }
    }.getOrNull()
}

@Preview(showBackground = true)
@Composable
private fun CloseContactsPopulatedPreview() {
    SaathiTheme {
        CloseContactsScreen(
            contacts = listOf(
                CloseContact("1", "Aarav Sharma", "+91 98450 11234", ContactRelationship.SON),
                CloseContact("2", "Meera Nair", "+91 98201 44519", ContactRelationship.DAUGHTER)
            ),
            onSaveContact = { _, _, _, _, _ -> ContactSaveResult.Success },
            onDeleteContact = {},
            onCallContact = {},
            onBackClick = {}
        )
    }
}
