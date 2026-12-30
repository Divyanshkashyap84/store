package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.data.model.CatalogProduct
import com.example.data.model.CategoryVisibility
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.ProductCategory
import com.example.data.model.ProductMediaAsset
import com.example.data.model.ProductType
import com.example.data.model.PublicationStatus
import com.example.data.model.SaleOption
import com.example.data.model.StockUnit
import com.example.data.model.WebsiteVisibility
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CatalogPolicyValidator
import com.example.util.CatalogSearchEngine
import com.example.util.CurrencyMath
import com.example.util.ImageEncodingUtils
import java.util.UUID

@Composable
fun ProductEditorWizardScreen(
    initialProduct: CatalogProduct?,
    workspace: Phase1Workspace,
    categories: List<ProductCategory>,
    mediaLibrary: List<ProductMediaAsset>,
    isMutating: Boolean,
    conflictMessage: String?,
    onClearConflict: () -> Unit,
    onUploadMedia: (productId: String, dataUri: String, mediaType: String, sizeBytes: Int, altText: String, isPrimary: Boolean, onDone: (ProductMediaAsset) -> Unit) -> Unit,
    onQuickAddCategory: (nameEn: String, nameGu: String, onDone: (String) -> Unit) -> Unit,
    onSaveProduct: (CatalogProduct, priceChangeReason: String, onSaved: () -> Unit) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val perms = workspace.effectivePermissions
    val canUpdatePrice = perms.contains(PermissionKey.CATALOG_PRICES_UPDATE)
    val canAdjustStock = perms.contains(PermissionKey.CATALOG_INVENTORY_ADJUST)
    val canPublish = perms.contains(PermissionKey.CATALOG_PRODUCTS_PUBLISH)
    val canManageMedia = perms.contains(PermissionKey.CATALOG_MEDIA_MANAGE)

    val seed = initialProduct ?: CatalogProduct()
    var stepIndex by remember(seed.id, seed.sku) { mutableIntStateOf(0) }

    var sku by remember(seed.id) { mutableStateOf(seed.sku) }
    var sourceName by remember(seed.id) { mutableStateOf(seed.catalogueSourceName) }
    var productType by remember(seed.id) { mutableStateOf(seed.productTypeEnum) }
    var nameEn by remember(seed.id) { mutableStateOf(seed.nameEn) }
    var nameGu by remember(seed.id) { mutableStateOf(seed.nameGu) }
    var nameHi by remember(seed.id) { mutableStateOf(seed.nameHi) }
    var brand by remember(seed.id) { mutableStateOf(seed.brand.ifBlank { "Bajrang Fresh" }) }
    var aliasesText by remember(seed.id) { mutableStateOf(seed.searchAliases.joinToString(", ")) }
    var shortDescEn by remember(seed.id) { mutableStateOf(seed.shortDescEn) }
    var fullDescEn by remember(seed.id) { mutableStateOf(seed.fullDescEn) }
    var needsReview by remember(seed.id) { mutableStateOf(seed.needsReview) }
    var reviewNote by remember(seed.id) { mutableStateOf(seed.reviewNote) }

    var primaryImageId by remember(seed.id) { mutableStateOf(seed.primaryImageId) }
    var primaryImageDataUri by remember(seed.id) { mutableStateOf(seed.primaryImageDataUri) }
    val galleryMediaIds = remember(seed.id) { mutableStateListOf<String>().apply { addAll(seed.galleryMediaIds) } }

    var categoryId by remember(seed.id) { mutableStateOf(seed.categoryId) }
    var subcategoryId by remember(seed.id) { mutableStateOf(seed.subcategoryId) }

    var baseStockUnit by remember(seed.id) { mutableStateOf(seed.baseStockUnit.ifBlank { "kg" }) }
    val saleOptions = remember(seed.id) {
        mutableStateListOf<SaleOption>().apply {
            if (seed.saleOptions.isNotEmpty()) {
                addAll(seed.saleOptions)
            } else {
                add(
                    SaleOption(
                        id = "opt_${UUID.randomUUID().toString().replace("-", "").take(8)}",
                        optionName = "1 kg",
                        unitCode = "kg",
                        defaultOption = true,
                        active = true
                    )
                )
            }
        }
    }
    var priceChangeReason by remember(seed.id) { mutableStateOf("Catalogue pricing update") }

    var trackInventory by remember(seed.id) { mutableStateOf(seed.trackInventory) }
    var allowBackorder by remember(seed.id) { mutableStateOf(seed.allowBackorder) }
    var openingStockInput by remember(seed.id) { mutableStateOf(seed.onHandQuantity.toString()) }
    var lowStockThresholdInput by remember(seed.id) { mutableStateOf(seed.lowStockThreshold.toString()) }

    var publicationStatus by remember(seed.id) { mutableStateOf(seed.publicationStatusEnum) }
    var websiteVisibility by remember(seed.id) { mutableStateOf(seed.websiteVisibilityEnum) }
    var featured by remember(seed.id) { mutableStateOf(seed.featured) }
    var active by remember(seed.id) { mutableStateOf(seed.active) }
    var sortOrderInput by remember(seed.id) { mutableStateOf(seed.sortOrder.toString()) }

    var localError by remember { mutableStateOf<String?>(null) }
    var showMediaLibraryPicker by remember { mutableStateOf(false) }
    var showQuickCategoryDialog by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    fun handlePickedUri(uri: Uri) {
        val encoded = ImageEncodingUtils.encodeUriToMediaPayload(context, uri)
        if (encoded == null) {
            localError = "Could not compress image under 350 KB limit."
            return
        }
        onUploadMedia(
            seed.id,
            encoded.dataUri,
            encoded.mediaType,
            encoded.fileSizeBytes,
            nameEn.ifBlank { sku }.ifBlank { "Product photo" },
            true
        ) { asset ->
            primaryImageId = asset.id
            primaryImageDataUri = asset.dataUri
            if (!galleryMediaIds.contains(asset.id)) galleryMediaIds.add(asset.id)
            localError = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handlePickedUri(uri)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) {
            handlePickedUri(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ImageEncodingUtils.createTempCameraUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            localError = "Camera permission is required to capture product photos directly."
        }
    }

    val stepTitles = listOf(
        "1. Identity",
        "2. Images",
        "3. Category",
        "4. Units",
        "5. Pricing",
        "6. Stock",
        "7. Visibility",
        "8. Review"
    )

    val catsById = remember(categories) { categories.associateBy { it.id } }

    fun assembleCandidate(targetStatus: PublicationStatus, targetVisibility: WebsiteVisibility): CatalogProduct {
        val parsedOnHand = if (seed.id.isBlank()) (openingStockInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) else seed.onHandQuantity
        val parsedThresh = (lowStockThresholdInput.toDoubleOrNull() ?: 5.0).coerceAtLeast(0.0)
        val minPrice = saleOptions.filter { it.active && it.sellingPricePaise > 0L }.minOfOrNull { it.sellingPricePaise } ?: 0L
        return seed.copy(
            sku = sku.trim().uppercase(),
            catalogueSourceName = sourceName.trim(),
            canonicalName = nameEn.trim().ifBlank { sourceName.trim() },
            brand = brand.trim(),
            productType = productType.wireValue,
            categoryId = categoryId,
            subcategoryId = subcategoryId,
            nameEn = nameEn.trim(),
            nameGu = nameGu.trim(),
            nameHi = nameHi.trim(),
            shortDescEn = shortDescEn.trim(),
            fullDescEn = fullDescEn.trim(),
            searchAliases = aliasesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
            baseStockUnit = baseStockUnit,
            saleOptions = saleOptions.toList(),
            minSellingPricePaise = minPrice,
            trackInventory = trackInventory,
            allowBackorder = allowBackorder,
            onHandQuantity = parsedOnHand,
            availableQuantity = if (trackInventory) parsedOnHand - seed.reservedQuantity else 0.0,
            lowStockThreshold = parsedThresh,
            featured = featured,
            active = active,
            needsReview = needsReview,
            reviewNote = reviewNote.trim(),
            publicationStatus = targetStatus.wireValue,
            websiteVisibility = targetVisibility.wireValue,
            sortOrder = sortOrderInput.toIntOrNull() ?: seed.sortOrder,
            primaryImageId = primaryImageId,
            primaryImageDataUri = primaryImageDataUri,
            galleryMediaIds = galleryMediaIds.toList()
        )
    }

    val draftCandidate = assembleCandidate(publicationStatus, websiteVisibility)
    val publishReadinessIssues = CatalogPolicyValidator.checkPublishReadiness(draftCandidate, catsById)

    Column(modifier = modifier.fillMaxSize().testTag("product_editor_wizard")) {
        // Top Step Bar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (seed.id.isBlank()) "New Product Wizard" else "Edit ${seed.sku} (v${seed.version})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Close")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stepTitles.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = stepIndex == idx,
                            onClick = { stepIndex = idx },
                            label = { Text(label) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("wizard_step_$idx")
                        )
                    }
                }
            }
        }

        // Step Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (stepIndex) {
                0 -> {
                    Text("Step 1 · Product Identity & Trilingual Names", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wizard_sku_input")
                    )
                    OutlinedTextField(
                        value = nameEn,
                        onValueChange = { nameEn = it; localError = null },
                        label = { Text("English Name (Required to Publish) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wizard_name_en_input")
                    )
                    val suggestions = remember(nameEn, sourceName) {
                        CatalogSearchEngine.suggestTransliterationHelper(nameEn.ifBlank { sourceName })
                    }
                    if (suggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Suggestions:", style = MaterialTheme.typography.labelSmall)
                            suggestions.forEach { term ->
                                AssistChip(
                                    onClick = {
                                        if (!aliasesText.contains(term, ignoreCase = true)) {
                                            aliasesText = if (aliasesText.isBlank()) term else "$aliasesText, $term"
                                        }
                                    },
                                    label = { Text(term) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = nameGu,
                        onValueChange = { nameGu = it; localError = null },
                        label = { Text("Gujarati Name — ગુજરાતી નામ (Required to Publish) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wizard_name_gu_input")
                    )
                    OutlinedTextField(
                        value = nameHi,
                        onValueChange = { nameHi = it },
                        label = { Text("Hindi Name — हिन्दी नाम") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("wizard_name_hi_input")
                    )
                    OutlinedTextField(
                        value = sourceName,
                        onValueChange = { sourceName = it },
                        label = { Text("Local / Wholesale Catalogue Source Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Produce Type", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProductType.entries.forEach { type ->
                            FilterChip(
                                selected = productType == type,
                                onClick = { productType = type },
                                label = { Text(type.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = aliasesText,
                        onValueChange = { aliasesText = it },
                        label = { Text("Search Aliases / Phonetic Tags (comma-separated)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = shortDescEn,
                        onValueChange = { shortDescEn = it },
                        label = { Text("Short Customer Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Flag as Needs Review", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = needsReview, onCheckedChange = { needsReview = it })
                    }
                    if (needsReview) {
                        OutlinedTextField(
                            value = reviewNote,
                            onValueChange = { reviewNote = it },
                            label = { Text("Review Note") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                1 -> {
                    Text("Step 2 · Product Photos & Reusable Image Library", style = MaterialTheme.typography.titleMedium)
                    val primaryBmp = remember(primaryImageDataUri) {
                        ImageEncodingUtils.decodeDataUriToBitmap(primaryImageDataUri)?.asImageBitmap()
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                if (primaryBmp != null) {
                                    Image(
                                        bitmap = primaryBmp,
                                        contentDescription = "Primary product image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (primaryImageDataUri.startsWith("http")) {
                                    AsyncImage(
                                        model = primaryImageDataUri,
                                        contentDescription = "Primary product image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(40.dp))
                                        Text("No primary image selected (required for Publish)", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            if (canManageMedia) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        enabled = !isMutating,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gallery")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                                PackageManager.PERMISSION_GRANTED
                                            if (granted) {
                                                val uri = ImageEncodingUtils.createTempCameraUri(context)
                                                pendingCameraUri = uri
                                                takePictureLauncher.launch(uri)
                                            } else {
                                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        enabled = !isMutating,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Camera")
                                    }
                                }
                            }
                            OutlinedButton(
                                onClick = { showMediaLibraryPicker = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Reuse From Image Library (${mediaLibrary.size})")
                            }
                            if (primaryImageDataUri.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        primaryImageId = ""
                                        primaryImageDataUri = ""
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Clear Primary Image") }
                            }
                        }
                    }
                }

                2 -> {
                    Text("Step 3 · Category & Subcategory Assignment", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Select Primary Category *", style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = { showQuickCategoryDialog = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Quick Add")
                        }
                    }
                    categories.filter { it.parentCategoryId.isBlank() }.forEach { cat ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { categoryId = cat.id },
                            colors = CardDefaults.cardColors(
                                containerColor = if (categoryId == cat.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${cat.nameEn} (${cat.nameGu})", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (!cat.active) "Inactive Category" else if (cat.visibilityEnum == CategoryVisibility.HIDDEN) "Hidden on Website" else "Active & Visible",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (categoryId == cat.id) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                    val subcats = categories.filter { it.parentCategoryId == categoryId && categoryId.isNotBlank() }
                    if (subcats.isNotEmpty()) {
                        Text("Subcategory (Optional)", style = MaterialTheme.typography.labelLarge)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = subcategoryId.isBlank(),
                                onClick = { subcategoryId = "" },
                                label = { Text("None") },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            subcats.forEach { sub ->
                                FilterChip(
                                    selected = subcategoryId == sub.id,
                                    onClick = { subcategoryId = sub.id },
                                    label = { Text(sub.nameEn) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                3 -> {
                    Text("Step 4 · Base Stock Unit & Sale Variants", style = MaterialTheme.typography.titleMedium)
                    Text("Base Inventory Stock Unit", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StockUnit.entries.forEach { u ->
                            FilterChip(
                                selected = baseStockUnit == u.wireCode,
                                onClick = { baseStockUnit = u.wireCode },
                                label = { Text(u.wireCode) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Customer Sale Unit Options (${saleOptions.size})", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = {
                                saleOptions.add(
                                    SaleOption(
                                        id = "opt_${UUID.randomUUID().toString().replace("-", "").take(8)}",
                                        optionName = "500 g",
                                        unitCode = "500 g",
                                        baseUnitConversion = 0.5,
                                        defaultOption = saleOptions.isEmpty(),
                                        active = true
                                    )
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Option")
                        }
                    }
                    saleOptions.forEachIndexed { idx, opt ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Variant #${idx + 1}", style = MaterialTheme.typography.titleSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Default", style = MaterialTheme.typography.labelSmall)
                                        Checkbox(
                                            checked = opt.defaultOption,
                                            onCheckedChange = {
                                                for (i in saleOptions.indices) {
                                                    saleOptions[i] = saleOptions[i].copy(defaultOption = i == idx)
                                                }
                                            }
                                        )
                                        if (saleOptions.size > 1) {
                                            IconButton(onClick = { saleOptions.removeAt(idx) }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove option")
                                            }
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = opt.optionName,
                                    onValueChange = { saleOptions[idx] = opt.copy(optionName = it) },
                                    label = { Text("Display Label (e.g., 500 g, 1 kg, 1 Bunch)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StockUnit.entries.forEach { u ->
                                        FilterChip(
                                            selected = opt.unitCode == u.wireCode,
                                            onClick = {
                                                saleOptions[idx] = opt.copy(
                                                    unitCode = u.wireCode,
                                                    baseUnitConversion = u.defaultConversionToBase
                                                )
                                            },
                                            label = { Text(u.wireCode) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    Text("Step 5 · Exact INR (₹) Pricing", style = MaterialTheme.typography.titleMedium)
                    if (!canUpdatePrice) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null)
                                Text("Your role (${workspace.currentRole.displayName}) has view-only pricing access.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    saleOptions.forEachIndexed { idx, opt ->
                        var sellText by remember(opt.id) {
                            mutableStateOf(if (opt.sellingPricePaise > 0L) CurrencyMath.formatPaisePlain(opt.sellingPricePaise) else "")
                        }
                        var regText by remember(opt.id) {
                            mutableStateOf(if (opt.regularPricePaise > 0L) CurrencyMath.formatPaisePlain(opt.regularPricePaise) else "")
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${opt.optionName} (${opt.unitCode})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = regText,
                                        onValueChange = { raw ->
                                            regText = raw
                                            val paise = CurrencyMath.parseRupeesToPaise(raw) ?: 0L
                                            saleOptions[idx] = saleOptions[idx].copy(regularPricePaise = paise)
                                        },
                                        enabled = canUpdatePrice,
                                        label = { Text("MRP / Regular ₹") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = sellText,
                                        onValueChange = { raw ->
                                            sellText = raw
                                            val paise = CurrencyMath.parseRupeesToPaise(raw) ?: 0L
                                            saleOptions[idx] = saleOptions[idx].copy(sellingPricePaise = paise)
                                        },
                                        enabled = canUpdatePrice,
                                        label = { Text("Selling Price ₹ *") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f).testTag("wizard_selling_price_$idx")
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = priceChangeReason,
                        onValueChange = { priceChangeReason = it },
                        enabled = canUpdatePrice,
                        label = { Text("Price Change Audit Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                5 -> {
                    Text("Step 6 · Inventory & Stock Controls", style = MaterialTheme.typography.titleMedium)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Track Stock Quantity", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Enables In Stock / Low Stock / Out of Stock alerts", style = MaterialTheme.typography.labelSmall)
                                }
                                Switch(checked = trackInventory, onCheckedChange = { trackInventory = it }, enabled = canAdjustStock)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Allow Backorder / Negative Stock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("Keep disabled unless owner allows selling ahead of harvest", style = MaterialTheme.typography.labelSmall)
                                }
                                Switch(checked = allowBackorder, onCheckedChange = { allowBackorder = it }, enabled = canAdjustStock)
                            }
                            if (seed.id.isBlank()) {
                                OutlinedTextField(
                                    value = openingStockInput,
                                    onValueChange = { openingStockInput = it },
                                    enabled = canAdjustStock && trackInventory,
                                    label = { Text("Opening Stock Quantity ($baseStockUnit)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    text = "Current Available Stock: ${seed.availableQuantity} ${seed.baseStockUnit} (Adjust existing stock via Stock Adjustments ledger).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedTextField(
                                value = lowStockThresholdInput,
                                onValueChange = { lowStockThresholdInput = it },
                                enabled = canAdjustStock && trackInventory,
                                label = { Text("Low Stock Alert Threshold ($baseStockUnit)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                6 -> {
                    Text("Step 7 · Publishing, Website Visibility & Card Preview", style = MaterialTheme.typography.titleMedium)
                    Text("Website Visibility", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WebsiteVisibility.entries.forEach { vis ->
                            FilterChip(
                                selected = websiteVisibility == vis,
                                onClick = { websiteVisibility = vis },
                                label = { Text(vis.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Featured on Customer Homepage", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = featured, onCheckedChange = { featured = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Product Record Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    OutlinedTextField(
                        value = sortOrderInput,
                        onValueChange = { sortOrderInput = it },
                        label = { Text("Display Sort Priority") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Live Customer Website Card Preview", style = MaterialTheme.typography.labelLarge)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(nameEn.ifBlank { "English Name" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${nameGu.ifBlank { "ગુજરાતી નામ" }} • ${nameHi.ifBlank { "हिन्दी" }}", style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${CurrencyMath.formatPaiseToInr(draftCandidate.minSellingPricePaise)} / ${draftCandidate.defaultSaleOption?.optionName ?: baseStockUnit}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                7 -> {
                    Text("Step 8 · Publish Validation & Save", style = MaterialTheme.typography.titleMedium)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Customer Store Publish Gate", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            if (publishReadinessIssues.isEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess)
                                    Text("All mandatory publish rules passed! Ready to go live.", color = StatusSuccess, style = MaterialTheme.typography.bodyMedium)
                                }
                            } else {
                                publishReadinessIssues.forEach { msg ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                                        Text(msg, style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!localError.isNullOrBlank()) {
                Text(localError.orEmpty(), color = StatusDanger, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Bottom Sticky Bar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        if (stepIndex > 0) stepIndex-- else onCancel()
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (stepIndex > 0) "Back" else "Cancel")
                }

                OutlinedButton(
                    onClick = {
                        val candidate = assembleCandidate(
                            targetStatus = PublicationStatus.DRAFT,
                            targetVisibility = WebsiteVisibility.HIDDEN
                        )
                        if (candidate.nameEn.isBlank() && candidate.nameGu.isBlank() && candidate.catalogueSourceName.isBlank()) {
                            localError = "Enter at least a product name before saving draft."
                        } else {
                            localError = null
                            onSaveProduct(candidate, priceChangeReason) { onCancel() }
                        }
                    },
                    enabled = !isMutating,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wizard_save_draft_button")
                ) {
                    Text("Save Draft")
                }

                if (stepIndex < 7) {
                    Button(
                        onClick = { stepIndex++ },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wizard_next_button")
                    ) {
                        Text("Next")
                    }
                } else {
                    Button(
                        onClick = {
                            if (!canPublish) {
                                localError = "Your role cannot publish products. Save as Draft instead."
                            } else {
                                val nextVis = if (websiteVisibility == WebsiteVisibility.HIDDEN) WebsiteVisibility.VISIBLE else websiteVisibility
                                val candidate = assembleCandidate(PublicationStatus.PUBLISHED, nextVis)
                                val issues = CatalogPolicyValidator.checkPublishReadiness(candidate, catsById)
                                if (issues.isNotEmpty()) {
                                    localError = issues.first()
                                } else {
                                    localError = null
                                    onSaveProduct(candidate, priceChangeReason) { onCancel() }
                                }
                            }
                        },
                        enabled = !isMutating && canPublish,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("wizard_publish_button")
                    ) {
                        Text("Publish Live")
                    }
                }
            }
        }
    }

    if (showMediaLibraryPicker) {
        AlertDialog(
            onDismissRequest = { showMediaLibraryPicker = false },
            title = { Text("Select Image From Library") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (mediaLibrary.isEmpty()) {
                        Text("No uploaded images in library yet. Upload via Gallery or Camera first.")
                    } else {
                        mediaLibrary.forEach { asset ->
                            val bmp = remember(asset.dataUri) { ImageEncodingUtils.decodeDataUriToBitmap(asset.dataUri)?.asImageBitmap() }
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    primaryImageId = asset.id
                                    primaryImageDataUri = asset.dataUri
                                    if (!galleryMediaIds.contains(asset.id)) galleryMediaIds.add(asset.id)
                                    showMediaLibraryPicker = false
                                }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                                        if (bmp != null) Image(bitmap = bmp, contentDescription = asset.altText, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    }
                                    Column {
                                        Text(asset.altText.ifBlank { "Image ${asset.id}" }, style = MaterialTheme.typography.bodyMedium)
                                        Text("${asset.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showMediaLibraryPicker = false }) { Text("Close") } }
        )
    }

    if (showQuickCategoryDialog) {
        var newCatEn by remember { mutableStateOf("") }
        var newCatGu by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickCategoryDialog = false },
            title = { Text("Quick Add Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newCatEn, onValueChange = { newCatEn = it }, label = { Text("Category Name (English) *") }, singleLine = true)
                    OutlinedTextField(value = newCatGu, onValueChange = { newCatGu = it }, label = { Text("Gujarati Name") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newCatEn.isNotBlank()) {
                            onQuickAddCategory(newCatEn.trim(), newCatGu.trim()) { newId ->
                                categoryId = newId
                                showQuickCategoryDialog = false
                            }
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showQuickCategoryDialog = false }) { Text("Cancel") } }
        )
    }

    if (!conflictMessage.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = onClearConflict,
            title = { Text("Concurrent Edit Conflict") },
            text = { Text(conflictMessage.orEmpty()) },
            confirmButton = {
                Button(onClick = { onClearConflict(); onCancel() }) { Text("Reload Latest") }
            }
        )
    }
}
