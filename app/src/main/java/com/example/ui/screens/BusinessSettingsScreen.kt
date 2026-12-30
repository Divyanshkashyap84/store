package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.BusinessSettings
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.ui.components.BusinessLogoBadge
import com.example.util.ImageEncodingUtils
import com.example.util.ValidationUtils

@Composable
fun BusinessSettingsScreen(
    workspace: Phase1Workspace,
    isMutating: Boolean,
    onDirtyChanged: (Boolean) -> Unit,
    onSaveSettings: (BusinessSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canEdit = workspace.effectivePermissions.contains(PermissionKey.EDIT_BUSINESS_SETTINGS)
    val initial = workspace.settings

    var businessName by remember(initial) { mutableStateOf(initial.businessName) }
    var gujaratiName by remember(initial) { mutableStateOf(initial.gujaratiBusinessName) }
    var mobile by remember(initial) { mutableStateOf(initial.mobile) }
    var whatsapp by remember(initial) { mutableStateOf(initial.whatsapp) }
    var instagram by remember(initial) { mutableStateOf(initial.instagram) }
    var addressEn by remember(initial) { mutableStateOf(initial.englishAddress) }
    var addressGu by remember(initial) { mutableStateOf(initial.gujaratiAddress) }
    var logoUrl by remember(initial) { mutableStateOf(initial.logoUrl) }
    var timezone by remember(initial) { mutableStateOf(initial.timezone.ifBlank { "Asia/Kolkata" }) }
    var preferredLanguage by remember(initial) { mutableStateOf(initial.preferredLanguage.ifBlank { "en_gu" }) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val isDirty = canEdit && (
        businessName != initial.businessName ||
            gujaratiName != initial.gujaratiBusinessName ||
            mobile != initial.mobile ||
            whatsapp != initial.whatsapp ||
            instagram != initial.instagram ||
            addressEn != initial.englishAddress ||
            addressGu != initial.gujaratiAddress ||
            logoUrl != initial.logoUrl ||
            timezone != initial.timezone ||
            preferredLanguage != initial.preferredLanguage
        )

    LaunchedEffect(isDirty) {
        onDirtyChanged(isDirty)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = ImageEncodingUtils.encodeUriToDataUri(context, uri, maxDimension = 480)
            if (encoded != null) {
                logoUrl = encoded
                validationError = null
            } else {
                validationError = "Could not process selected image."
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Business Profile & Identity",
                style = MaterialTheme.typography.titleLarge
            )

            if (!canEdit) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().testTag("settings_readonly_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "View-only access (${workspace.currentRole.displayName}). Only the Owner or an authorized role may edit store settings.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            // Logo Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    BusinessLogoBadge(
                        logoDataUri = logoUrl,
                        businessName = businessName,
                        size = 72.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Business Logo", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (logoUrl.isNotBlank()) "Custom logo ready (shared asset)" else "Using default Bajrang emblem",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (canEdit) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("upload_logo_button")
                                ) {
                                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload Logo")
                                }
                                if (logoUrl.isNotBlank()) {
                                    TextButton(onClick = { logoUrl = "" }) {
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Identity Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Store Identity & Contact", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it; validationError = null },
                        label = { Text("Business Name (English) *") },
                        enabled = canEdit && !isMutating,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_business_name_input")
                    )
                    OutlinedTextField(
                        value = gujaratiName,
                        onValueChange = { gujaratiName = it; validationError = null },
                        label = { Text("Gujarati Business Name") },
                        enabled = canEdit && !isMutating,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_gujarati_name_input")
                    )
                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { mobile = it; validationError = null },
                        label = { Text("Mobile Number *") },
                        enabled = canEdit && !isMutating,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_mobile_input")
                    )
                    OutlinedTextField(
                        value = whatsapp,
                        onValueChange = { whatsapp = it; validationError = null },
                        label = { Text("WhatsApp Number *") },
                        enabled = canEdit && !isMutating,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_whatsapp_input")
                    )
                    OutlinedTextField(
                        value = instagram,
                        onValueChange = { instagram = it; validationError = null },
                        label = { Text("Instagram Handle *") },
                        enabled = canEdit && !isMutating,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_instagram_input")
                    )
                    OutlinedTextField(
                        value = addressEn,
                        onValueChange = { addressEn = it; validationError = null },
                        label = { Text("English Address *") },
                        enabled = canEdit && !isMutating,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("settings_address_en_input")
                    )
                    OutlinedTextField(
                        value = addressGu,
                        onValueChange = { addressGu = it; validationError = null },
                        label = { Text("Gujarati Address") },
                        enabled = canEdit && !isMutating,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("settings_address_gu_input")
                    )
                    OutlinedTextField(
                        value = timezone,
                        onValueChange = { timezone = it; validationError = null },
                        label = { Text("Business Timezone") },
                        enabled = canEdit && !isMutating,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Preferred Store Language", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en_gu" to "English + ગુજરાતી", "en" to "English", "gu" to "ગુજરાતી").forEach { (code, label) ->
                            FilterChip(
                                selected = preferredLanguage == code,
                                onClick = { if (canEdit && !isMutating) preferredLanguage = code },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            if (!validationError.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().testTag("settings_validation_error")
                ) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (canEdit) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            businessName = initial.businessName
                            gujaratiName = initial.gujaratiBusinessName
                            mobile = initial.mobile
                            whatsapp = initial.whatsapp
                            instagram = initial.instagram
                            addressEn = initial.englishAddress
                            addressGu = initial.gujaratiAddress
                            logoUrl = initial.logoUrl
                            timezone = initial.timezone
                            preferredLanguage = initial.preferredLanguage
                            validationError = null
                        },
                        enabled = isDirty && !isMutating,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("settings_cancel_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val err = validateBusinessSettingsForm(
                                businessName = businessName,
                                mobile = mobile,
                                whatsapp = whatsapp,
                                instagram = instagram,
                                addressEn = addressEn
                            )
                            if (err != null) {
                                validationError = err
                            } else {
                                onSaveSettings(
                                    initial.copy(
                                        businessName = businessName.trim(),
                                        gujaratiBusinessName = gujaratiName.trim(),
                                        mobile = mobile.trim(),
                                        whatsapp = whatsapp.trim(),
                                        instagram = instagram.trim(),
                                        englishAddress = addressEn.trim(),
                                        gujaratiAddress = addressGu.trim(),
                                        logoUrl = logoUrl,
                                        timezone = timezone.trim().ifBlank { "Asia/Kolkata" },
                                        preferredLanguage = preferredLanguage
                                    )
                                )
                            }
                        },
                        enabled = isDirty && !isMutating,
                        modifier = Modifier.weight(1.4f).height(50.dp).testTag("settings_save_button")
                    ) {
                        if (isMutating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving...")
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Changes")
                        }
                    }
                }
            }
        }
    }
}

fun validateBusinessSettingsForm(
    businessName: String,
    mobile: String,
    whatsapp: String,
    instagram: String,
    addressEn: String
): String? {
    if (businessName.trim().isEmpty()) return "Business name is required."
    ValidationUtils.validatePhone(mobile, "Mobile number")?.let { return it }
    ValidationUtils.validatePhone(whatsapp, "WhatsApp number")?.let { return it }
    ValidationUtils.validateInstagram(instagram)?.let { return it }
    if (addressEn.trim().length < 5) return "English address must be at least 5 characters."
    return null
}
