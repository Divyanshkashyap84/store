package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.firebase.BulkOperationReport
import com.example.data.model.CatalogProduct
import com.example.data.model.CsvImportMode
import com.example.data.model.CsvImportPreviewRow
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.Phase2CatalogState
import com.example.data.model.ProductMediaAsset
import com.example.data.model.PublicationStatus
import com.example.data.model.ValidationIssue
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.util.CsvCatalogCodec
import com.example.util.ImageEncodingUtils

@Composable
fun ProductImportScreen(
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    isMutating: Boolean,
    lastReport: BulkOperationReport?,
    onSeed109Catalog: () -> Unit,
    onExecuteCsvImport: (List<CsvImportPreviewRow>, CsvImportMode, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canImport = workspace.effectivePermissions.contains(PermissionKey.CATALOG_IMPORT)
    var rawCsvText by remember { mutableStateOf("") }
    var importMode by remember { mutableStateOf(CsvImportMode.IMPORT_AS_DRAFTS) }

    val openCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                rawCsvText = reader.readText()
            }
        }
    }

    val matrix = remember(rawCsvText) {
        if (rawCsvText.isBlank()) emptyList() else CsvCatalogCodec.parseCsvMatrix(rawCsvText)
    }
    val mapping = remember(matrix) {
        if (matrix.isEmpty()) emptyMap() else CsvCatalogCodec.detectColumnMapping(matrix.first())
    }
    val previewRows = remember(matrix, mapping, catalogState.products) {
        if (matrix.size <= 1) emptyList()
        else CsvCatalogCodec.buildImportPreview(matrix, mapping, catalogState.products)
    }
    val validCount = remember(previewRows) { previewRows.count { it.error == null } }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("product_import_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "imp_seed_109") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("109-Item Official Catalog Seeder (12 Categories)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Idempotently seeds items #1–#109 (BV-0001..BV-0109) with prices, multi-pack variants, opening stock, and high-res photos without overwriting edited items.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onSeed109Catalog,
                        enabled = canImport && !isMutating,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Run 109-Item Catalog Seed")
                    }
                }
            }
        }

        item(key = "imp_csv_controls") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("CSV Bulk Product Import", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { openCsvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv")) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose CSV File")
                        }
                        OutlinedButton(
                            onClick = {
                                rawCsvText = "sku,name_en,name_gu,name_hi,category,unit,price,stock\n" +
                                    "BV-0110,Red Radish,લાલ મૂળા,लाल मूली,Root Vegetables,500 g,30,12"
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Load Template") }
                    }
                    OutlinedTextField(
                        value = rawCsvText,
                        onValueChange = { rawCsvText = it },
                        label = { Text("CSV Content Preview / Paste") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("csv_paste_input")
                    )
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CsvImportMode.entries.forEach { m ->
                            FilterChip(
                                selected = importMode == m,
                                onClick = { importMode = m },
                                label = { Text(m.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { onExecuteCsvImport(previewRows, importMode) {} },
                        enabled = canImport && !isMutating && validCount > 0,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("csv_execute_import_button")
                    ) {
                        Text("Import $validCount Valid Row(s)")
                    }
                    if (lastReport != null) {
                        Text(
                            text = "Last Import: ${lastReport.succeededCount} saved, ${lastReport.skippedOrFailedCount} skipped",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusInfo
                        )
                    }
                }
            }
        }

        items(previewRows.take(50), key = { "csv_${it.rowNumber}_${it.sku}" }) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Row #${row.rowNumber} · ${row.sku.ifBlank { "?" }}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (row.error != null) "Invalid" else if (row.matchedExistingProductId != null) "Update Match" else "New",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (row.error != null) StatusDanger else StatusSuccess
                        )
                    }
                    Text("${row.nameEn} • ${row.nameGu} • ${row.categoryName}", style = MaterialTheme.typography.bodySmall)
                    if (row.error != null) {
                        Text(row.error, style = MaterialTheme.typography.labelSmall, color = StatusDanger)
                    }
                }
            }
        }
    }
}

@Composable
fun ProductExportScreen(
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    filteredProducts: List<CatalogProduct>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canExport = workspace.effectivePermissions.contains(PermissionKey.CATALOG_EXPORT)
    val catsById = remember(catalogState.categories) { catalogState.categories.associateBy { it.id } }
    var pendingCsv by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf<String?>(null) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null && pendingCsv.isNotBlank()) {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                writer.write(pendingCsv)
            }
            statusText = "Exported ${pendingCsv.lines().size - 1} product rows to CSV."
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("product_export_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "exp_card") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Export Product Catalogue (CSV)", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Download clean UTF-8 trilingual CSV spreadsheets for backup, supplier pricing, or bulk review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            pendingCsv = CsvCatalogCodec.exportProductsToCsv(catalogState.products, catsById)
                            saveCsvLauncher.launch("bajrang_full_catalogue.csv")
                        },
                        enabled = canExport && catalogState.products.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export Entire Catalogue (${catalogState.products.size})")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingCsv = CsvCatalogCodec.exportProductsToCsv(filteredProducts, catsById)
                            saveCsvLauncher.launch("bajrang_filtered_catalogue.csv")
                        },
                        enabled = canExport && filteredProducts.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Export Filtered Products (${filteredProducts.size})")
                    }
                    OutlinedButton(
                        onClick = {
                            val drafts = catalogState.products.filter { it.minSellingPricePaise <= 0L || it.publicationStatusEnum == PublicationStatus.DRAFT }
                            pendingCsv = CsvCatalogCodec.exportProductsToCsv(drafts, catsById)
                            saveCsvLauncher.launch("bajrang_drafts_to_price.csv")
                        },
                        enabled = canExport,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text("Export Unpriced Drafts")
                    }
                    if (!statusText.isNullOrBlank()) {
                        Text(statusText.orEmpty(), color = StatusSuccess, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun ImageLibraryScreen(
    workspace: Phase1Workspace,
    catalogState: Phase2CatalogState,
    isMutating: Boolean,
    onUploadMedia: (productId: String, dataUri: String, mediaType: String, fileSize: Int, altText: String, isPrimary: Boolean, onDone: (ProductMediaAsset) -> Unit) -> Unit,
    onDeleteMediaSafely: (ProductMediaAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canManage = workspace.effectivePermissions.contains(PermissionKey.CATALOG_MEDIA_MANAGE)
    var showUnusedOnly by remember { mutableStateOf(false) }
    var altText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val usageMap = remember(catalogState.products) {
        val map = mutableMapOf<String, List<CatalogProduct>>()
        catalogState.products.forEach { prod ->
            val refs = (prod.galleryMediaIds + prod.primaryImageId).filter { it.isNotBlank() }.toSet()
            refs.forEach { mediaId ->
                map[mediaId] = (map[mediaId].orEmpty()) + prod
            }
        }
        map
    }

    val displayed = remember(catalogState.mediaAssets, usageMap, showUnusedOnly) {
        if (!showUnusedOnly) catalogState.mediaAssets
        else catalogState.mediaAssets.filter { usageMap[it.id].isNullOrEmpty() }
    }

    fun uploadUri(uri: Uri) {
        val encoded = ImageEncodingUtils.encodeUriToMediaPayload(context, uri)
        if (encoded == null) {
            errorMsg = "Image compression failed or exceeded 350 KB limit."
            return
        }
        onUploadMedia("", encoded.dataUri, encoded.mediaType, encoded.fileSizeBytes, altText.ifBlank { "Produce photo" }, false) {
            altText = ""
            errorMsg = null
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadUri(uri)
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) uploadUri(uri)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = ImageEncodingUtils.createTempCameraUri(context)
            pendingCameraUri = uri
            takePicture.launch(uri)
        } else {
            errorMsg = "Camera permission denied."
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("image_library_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "img_lib_header") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Shared Product Image Library", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "${catalogState.mediaAssets.size} stored image(s) • Deletion blocked if referenced by Published products.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canManage) {
                        OutlinedTextField(
                            value = altText,
                            onValueChange = { altText = it },
                            label = { Text("Image Label / Alt Text (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                enabled = !isMutating,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload Gallery")
                            }
                            OutlinedButton(
                                onClick = {
                                    val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        val uri = ImageEncodingUtils.createTempCameraUri(context)
                                        pendingCameraUri = uri
                                        takePicture.launch(uri)
                                    } else {
                                        cameraPermission.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                enabled = !isMutating,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Take Photo")
                            }
                        }
                    }
                    FilterChip(
                        selected = showUnusedOnly,
                        onClick = { showUnusedOnly = !showUnusedOnly },
                        label = { Text("Unused Assets Only") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg.orEmpty(), color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        items(displayed, key = { it.id }) { asset ->
            val refs = usageMap[asset.id].orEmpty()
            val usedByPublished = refs.any { it.publicationStatusEnum == PublicationStatus.PUBLISHED }
            val bmp = remember(asset.dataUri) { ImageEncodingUtils.decodeDataUriToBitmap(asset.dataUri)?.asImageBitmap() }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bmp != null) {
                            Image(bitmap = bmp, contentDescription = asset.altText, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Default.Image, contentDescription = null)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(asset.altText.ifBlank { asset.id }, style = MaterialTheme.typography.titleSmall)
                        Text("${asset.fileSizeBytes / 1024} KB • Used by ${refs.size} product(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (usedByPublished) {
                            Text("Protected (Published Product)", style = MaterialTheme.typography.labelSmall, color = StatusWarning)
                        }
                    }
                    if (canManage) {
                        OutlinedButton(
                            onClick = { onDeleteMediaSafely(asset) },
                            enabled = !isMutating && !usedByPublished,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete asset", tint = if (usedByPublished) MaterialTheme.colorScheme.onSurfaceVariant else StatusDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CatalogueValidationScreen(
    issues: List<ValidationIssue>,
    onFixProduct: (CatalogProduct) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("catalogue_validation_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "val_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Catalogue Publish Readiness Audit", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${issues.size} product(s) currently have incomplete publish requirements or review flags (#8, #69/#70).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (issues.isEmpty()) {
            item(key = "val_clean") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess)
                        Text("Every non-archived product passes publish readiness & hierarchy checks!")
                    }
                }
            }
        } else {
            items(issues, key = { it.product.id }) { issue ->
                val prod = issue.product
                val labels = buildList {
                    if (issue.missingEnName) add("Missing EN Name")
                    if (issue.missingGuName) add("Missing GU Name")
                    if (issue.missingCategoryOrInactive) add("Missing/Inactive Category")
                    if (issue.missingPrice) add("Missing Price")
                    if (issue.missingImage) add("Missing Image")
                    if (issue.flaggedForReview) add("Review Flagged")
                    if (issue.hiddenCategoryConflict) add("Category Hidden Conflict")
                }
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = if (issue.flaggedForReview) StatusDanger else StatusWarning, modifier = Modifier.size(16.dp))
                                Text("${prod.sku} · ${prod.nameEn.ifBlank { prod.catalogueSourceName }}", style = MaterialTheme.typography.titleSmall)
                            }
                            Text(labels.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = StatusWarning)
                            if (prod.reviewNote.isNotBlank()) {
                                Text(prod.reviewNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Button(
                            onClick = { onFixProduct(prod) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Fix")
                        }
                    }
                }
            }
        }
    }
}
