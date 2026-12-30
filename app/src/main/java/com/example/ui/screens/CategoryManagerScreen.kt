package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogProduct
import com.example.data.model.CategoryVisibility
import com.example.data.model.PermissionKey
import com.example.data.model.Phase1Workspace
import com.example.data.model.ProductCategory
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun CategoryManagerScreen(
    workspace: Phase1Workspace,
    categories: List<ProductCategory>,
    products: List<CatalogProduct>,
    isMutating: Boolean,
    onSaveCategory: (ProductCategory, () -> Unit) -> Unit,
    onReorderCategories: (List<ProductCategory>) -> Unit,
    onDeleteCategorySafely: (ProductCategory, ProductCategory?, () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val canManage = workspace.effectivePermissions.contains(PermissionKey.CATALOG_CATEGORIES_MANAGE)
    val ordered = remember(categories) {
        categories.sortedWith(compareBy<ProductCategory> { it.displayOrder }.thenBy { it.nameEn.lowercase() })
    }
    val productCountsByCat = remember(products) {
        products.groupBy { it.categoryId }.mapValues { it.value.size }
    }

    var editingTarget by remember { mutableStateOf<ProductCategory?>(null) }
    var creatingNew by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProductCategory?>(null) }

    Box(modifier = modifier.fillMaxSize().testTag("category_manager_screen")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "cat_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Product Categories & Hierarchy", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Hiding a category automatically hides its products from public customer browsing without deleting records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!canManage) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("View-only mode for ${workspace.currentRole.displayName}.", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (ordered.isEmpty()) {
                item(key = "cat_empty") {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Text(
                            text = "No categories yet. Seed the 12 starter categories from Product Dashboard or tap + to add one.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(ordered, key = { _, cat -> cat.id }) { idx, cat ->
                    val count = productCountsByCat[cat.id] ?: 0
                    val parentName = ordered.firstOrNull { it.id == cat.parentCategoryId }?.nameEn
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth().testTag("category_card_${cat.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "${cat.displayOrder}. ${cat.nameEn}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (cat.featured) {
                                            Icon(Icons.Default.Star, contentDescription = "Featured category", tint = StatusWarning, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = listOf(cat.nameGu, cat.nameHi).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!parentName.isNullOrBlank()) {
                                        Text("Subcategory of $parentName", style = MaterialTheme.typography.labelSmall, color = StatusInfo)
                                    }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "$count items",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        color = if (cat.active) StatusSuccess.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (cat.active) "Active" else "Inactive",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cat.active) StatusSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        color = if (cat.visibilityEnum == CategoryVisibility.VISIBLE) StatusInfo.copy(alpha = 0.14f) else StatusWarning.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = cat.visibilityEnum.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (cat.visibilityEnum == CategoryVisibility.VISIBLE) StatusInfo else StatusWarning,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (canManage) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            enabled = !isMutating && idx > 0,
                                            onClick = {
                                                val list = ordered.toMutableList()
                                                val moved = list.removeAt(idx)
                                                list.add(idx - 1, moved)
                                                onReorderCategories(list)
                                            }
                                        ) { Icon(Icons.Default.ArrowUpward, contentDescription = "Move up") }
                                        IconButton(
                                            enabled = !isMutating && idx < ordered.lastIndex,
                                            onClick = {
                                                val list = ordered.toMutableList()
                                                val moved = list.removeAt(idx)
                                                list.add(idx + 1, moved)
                                                onReorderCategories(list)
                                            }
                                        ) { Icon(Icons.Default.ArrowDownward, contentDescription = "Move down") }
                                        IconButton(
                                            enabled = !isMutating,
                                            onClick = {
                                                val nextVis = if (cat.visibilityEnum == CategoryVisibility.VISIBLE) {
                                                    CategoryVisibility.HIDDEN
                                                } else {
                                                    CategoryVisibility.VISIBLE
                                                }
                                                onSaveCategory(cat.copy(websiteVisibility = nextVis.wireValue)) {}
                                            }
                                        ) {
                                            Icon(
                                                if (cat.visibilityEnum == CategoryVisibility.VISIBLE) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                contentDescription = "Toggle category visibility"
                                            )
                                        }
                                        IconButton(enabled = !isMutating, onClick = { editingTarget = cat }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit category")
                                        }
                                        IconButton(enabled = !isMutating, onClick = { deleteTarget = cat }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete category", tint = StatusDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (canManage) {
            FloatingActionButton(
                onClick = { creatingNew = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("add_category_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add category")
            }
        }
    }

    if (creatingNew || editingTarget != null) {
        CategoryEditDialog(
            initial = editingTarget ?: ProductCategory(displayOrder = ordered.size + 1),
            allCategories = ordered,
            isMutating = isMutating,
            onDismiss = { creatingNew = false; editingTarget = null },
            onSave = { updated ->
                onSaveCategory(updated) {
                    creatingNew = false
                    editingTarget = null
                }
            }
        )
    }

    deleteTarget?.let { target ->
        val assignedCount = productCountsByCat[target.id] ?: 0
        val reassignOptions = ordered.filter { it.id != target.id && it.active }
        var selectedTarget by remember { mutableStateOf(reassignOptions.firstOrNull()) }

        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Category: ${target.nameEn}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (assignedCount > 0) {
                        Text(
                            text = "This category currently contains $assignedCount product(s). Direct deletion is blocked unless you reassign those products to another active category below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarning
                        )
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            reassignOptions.forEach { opt ->
                                FilterChip(
                                    selected = selectedTarget?.id == opt.id,
                                    onClick = { selectedTarget = opt },
                                    label = { Text(opt.nameEn) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    } else {
                        Text("No products are assigned to this category. Safe to delete permanently.")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutating && (assignedCount == 0 || selectedTarget != null),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteCategorySafely(target, if (assignedCount > 0) selectedTarget else null) {
                            deleteTarget = null
                        }
                    }
                ) {
                    Text(if (assignedCount > 0) "Reassign & Delete" else "Delete Category")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CategoryEditDialog(
    initial: ProductCategory,
    allCategories: List<ProductCategory>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (ProductCategory) -> Unit
) {
    var nameEn by remember { mutableStateOf(initial.nameEn) }
    var nameGu by remember { mutableStateOf(initial.nameGu) }
    var nameHi by remember { mutableStateOf(initial.nameHi) }
    var desc by remember { mutableStateOf(initial.description) }
    var parentId by remember { mutableStateOf(initial.parentCategoryId) }
    var active by remember { mutableStateOf(initial.active) }
    var featured by remember { mutableStateOf(initial.featured) }
    var vis by remember { mutableStateOf(initial.visibilityEnum) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Create Category" else "Edit ${initial.nameEn}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it; errorMsg = null }, label = { Text("English Name *") }, singleLine = true)
                OutlinedTextField(value = nameGu, onValueChange = { nameGu = it }, label = { Text("Gujarati Name") }, singleLine = true)
                OutlinedTextField(value = nameHi, onValueChange = { nameHi = it }, label = { Text("Hindi Name") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })

                Text("Parent Category (for Subcategories)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = parentId.isBlank(),
                        onClick = { parentId = "" },
                        label = { Text("Top-Level") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    allCategories.filter { it.id != initial.id && it.parentCategoryId.isBlank() }.forEach { parent ->
                        FilterChip(
                            selected = parentId == parent.id,
                            onClick = { parentId = parent.id },
                            label = { Text(parent.nameEn) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Visible on Customer Website")
                    Switch(
                        checked = vis == CategoryVisibility.VISIBLE,
                        onCheckedChange = { vis = if (it) CategoryVisibility.VISIBLE else CategoryVisibility.HIDDEN }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured Category")
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Category Active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg.orEmpty(), color = StatusDanger, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isMutating,
                onClick = {
                    if (nameEn.trim().isEmpty()) {
                        errorMsg = "English category name is required."
                    } else {
                        onSave(
                            initial.copy(
                                nameEn = nameEn.trim(),
                                nameGu = nameGu.trim(),
                                nameHi = nameHi.trim(),
                                description = desc.trim(),
                                parentCategoryId = parentId,
                                active = active,
                                featured = featured,
                                websiteVisibility = vis.wireValue
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
