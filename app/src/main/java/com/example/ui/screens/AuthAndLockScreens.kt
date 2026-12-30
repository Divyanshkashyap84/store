package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BusinessSettings
import com.example.data.model.StaffInvite
import com.example.util.SecurityUtils
import com.example.util.ValidationUtils

@Composable
fun BajrangBrandingHeroCard(modifier: Modifier = Modifier) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_basket_1798551850520)
    } else null

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AsyncImage(
                model = R.drawable.img_hero_basket_1798551850520,
                contentDescription = "Bajrang Vegetable woven baskets filled with fresh vegetables and fruits",
                placeholder = previewPainter,
                error = previewPainter,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xAA0A2A11),
                                Color(0x440A2A11),
                                Color(0xDD09220E)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    text = "|| Shree Ganeshay Namah ||  •  ।। શ્રી ગણેશાય નમઃ ।।  •  || 卐 ||",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFE082)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "BAJRANG VEGETABLE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "બજરંગ વેજીટેબલ  •  Fresh Vegetables & Fruits",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE8F5E9)
                )
            }
        }
    }
}

@Composable
fun AuthScreen(
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onAdminLogin: (username: String, password: String) -> Unit = { _, _ -> },
    onEnterCustomerStorefront: () -> Unit = {},
    onClearError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BajrangBrandingHeroCard()

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Admin & Staff Login",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Sign in with your administrator or counter staff credentials.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it
                                onClearError()
                            },
                            label = { Text("Username") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_username_input")
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                onClearError()
                            },
                            label = { Text("Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!isLoading && username.isNotBlank() && password.isNotEmpty()) {
                                        onAdminLogin(username, password)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_password_input")
                        )

                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { onAdminLogin(username, password) },
                            enabled = !isLoading && username.isNotBlank() && password.isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("admin_login_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Signing In...")
                            } else {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Admin Login")
                            }
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ShoppingBag,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Customer Storefront • બજરંગ વેજીટેબલ",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Browse fresh produce, use the AI recipe & shopping planner, and pay by UPI QR with zero sign-in required.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onEnterCustomerStorefront,
                            enabled = !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("customer_storefront_entry_button")
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Customer Storefront")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerSelfSetupScreen(
    connectedEmail: String?,
    isSubmitting: Boolean,
    onInitializeStore: (
        ownerName: String,
        ownerMobile: String,
        username: String,
        password: String,
        settings: BusinessSettings
    ) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var ownerName by remember { mutableStateOf("") }
    var ownerMobile by remember { mutableStateOf("9408802999") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var businessName by remember { mutableStateOf("BAJRANG VEGETABLE") }
    var gujaratiName by remember { mutableStateOf("બજરંગ વેજીટેબલ") }
    var whatsapp by remember { mutableStateOf("9408805666") }
    var instagram by remember { mutableStateOf("@bajrangvegetable") }
    var addressEn by remember {
        mutableStateOf("22–23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad.")
    }
    var addressGu by remember {
        mutableStateOf("૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ.")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BajrangBrandingHeroCard()

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("First-Time Store & Owner Setup", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Connected as ${connectedEmail ?: "Owner"}. Set up your personal administrator credentials and initialize the BAJRANG VEGETABLE database on this device & cloud.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it; validationError = null },
                            label = { Text("Owner Full Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("setup_owner_name_input")
                        )
                        OutlinedTextField(
                            value = ownerMobile,
                            onValueChange = { ownerMobile = it; validationError = null },
                            label = { Text("Owner / Store Mobile *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("setup_owner_mobile_input")
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it; validationError = null },
                            label = { Text("Custom Operator Username *") },
                            supportingText = { Text("Used for on-device operator lock/switching") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("setup_username_input")
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; validationError = null },
                            label = { Text("Custom Strong Password *") },
                            supportingText = { Text("Minimum 8 characters with letters and numbers") },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password visibility"
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("setup_password_input")
                        )
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it; validationError = null },
                            label = { Text("Confirm Password *") },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("setup_confirm_password_input")
                        )

                        Text("Store Identity (Asia/Kolkata)", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = businessName,
                            onValueChange = { businessName = it },
                            label = { Text("Business Name *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = gujaratiName,
                            onValueChange = { gujaratiName = it },
                            label = { Text("Gujarati Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = whatsapp,
                            onValueChange = { whatsapp = it },
                            label = { Text("WhatsApp Number *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = instagram,
                            onValueChange = { instagram = it },
                            label = { Text("Instagram Handle *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = addressEn,
                            onValueChange = { addressEn = it },
                            label = { Text("English Address *") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = addressGu,
                            onValueChange = { addressGu = it },
                            label = { Text("Gujarati Address") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (!validationError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = validationError.orEmpty(),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val err = when {
                                    ownerName.isBlank() -> "Owner full name is required."
                                    ValidationUtils.validatePhone(ownerMobile, "Owner mobile") != null ->
                                        ValidationUtils.validatePhone(ownerMobile, "Owner mobile")
                                    ValidationUtils.validateOperatorUsername(username) != null ->
                                        ValidationUtils.validateOperatorUsername(username)
                                    SecurityUtils.validatePasswordStrength(password) != null ->
                                        SecurityUtils.validatePasswordStrength(password)
                                    password != confirmPassword -> "Passwords do not match."
                                    businessName.isBlank() -> "Business name is required."
                                    ValidationUtils.validatePhone(whatsapp, "WhatsApp") != null ->
                                        ValidationUtils.validatePhone(whatsapp, "WhatsApp")
                                    ValidationUtils.validateInstagram(instagram) != null ->
                                        ValidationUtils.validateInstagram(instagram)
                                    addressEn.trim().length < 5 -> "English address is required."
                                    else -> null
                                }
                                if (err != null) {
                                    validationError = err
                                } else {
                                    onInitializeStore(
                                        ownerName,
                                        ownerMobile,
                                        username,
                                        password,
                                        BusinessSettings(
                                            businessName = businessName,
                                            gujaratiBusinessName = gujaratiName,
                                            mobile = ownerMobile,
                                            whatsapp = whatsapp,
                                            instagram = instagram,
                                            englishAddress = addressEn,
                                            gujaratiAddress = addressGu,
                                            timezone = "Asia/Kolkata",
                                            preferredLanguage = "en_gu"
                                        )
                                    )
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("setup_initialize_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Initializing Database...")
                            } else {
                                Text("Initialize Store & Create Owner")
                            }
                        }

                        TextButton(onClick = onSignOut, modifier = Modifier.align(Alignment.End)) {
                            Text("Sign Out / Switch Account")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PendingInviteClaimScreen(
    connectedEmail: String?,
    invites: List<StaffInvite>,
    isSubmitting: Boolean,
    onClaimInvite: (StaffInvite) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                BajrangBrandingHeroCard()
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Staff Invitation Found", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Account ${connectedEmail.orEmpty()} has been authorized to join:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        invites.forEach { invite ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(invite.businessName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Assigned Role: ${invite.roleEnum.displayName} • ${invite.fullName}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Button(
                                        onClick = { onClaimInvite(invite) },
                                        enabled = !isSubmitting,
                                        modifier = Modifier.fillMaxWidth().testTag("claim_invite_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Accept Role & Join Store")
                                    }
                                }
                            }
                        }
                        TextButton(onClick = onSignOut, modifier = Modifier.align(Alignment.End)) {
                            Text("Sign Out")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccessBlockedScreen(
    reason: String,
    detail: String,
    connectedEmail: String?,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
            Card(
                modifier = Modifier.widthIn(max = 480.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Block,
                        contentDescription = "Access blocked",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(reason, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (!connectedEmail.isNullOrBlank()) {
                        Text(
                            text = "Account: $connectedEmail",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onRetry, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Recheck")
                        }
                        Button(onClick = onSignOut, modifier = Modifier.weight(1f).testTag("blocked_sign_out_button")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OperatorLockScreen(
    connectedEmail: String?,
    lockError: String?,
    onUnlock: (String, String) -> Unit,
    onClearError: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showResetHelp by remember { mutableStateOf(false) }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier.fillMaxSize().padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BajrangBrandingHeroCard()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Text("Operator Unlock", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Store Session: ${connectedEmail ?: "Counter Terminal"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it; onClearError() },
                            label = { Text("Operator Username or Email") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().testTag("operator_identifier_input")
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; onClearError() },
                            label = { Text("Operator Password") },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onUnlock(identifier, password) }),
                            modifier = Modifier.fillMaxWidth().testTag("operator_password_input")
                        )

                        if (!lockError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = lockError,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { onUnlock(identifier, password) },
                            enabled = identifier.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("operator_unlock_button")
                        ) {
                            Text("Unlock Terminal")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(onClick = { showResetHelp = true }) {
                                Text("Forgot Password?")
                            }
                            TextButton(onClick = onSignOut) {
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResetHelp) {
        AlertDialog(
            onDismissRequest = { showResetHelp = false },
            title = { Text("Password Reset") },
            text = {
                Text(
                    "For security, operator passwords can only be reset by the Business Owner inside Administration → Staff Management."
                )
            },
            confirmButton = {
                TextButton(onClick = { showResetHelp = false }) { Text("OK") }
            }
        )
    }
}
