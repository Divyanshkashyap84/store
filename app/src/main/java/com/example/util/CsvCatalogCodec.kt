package com.example.util

import com.example.data.model.CatalogProduct
import com.example.data.model.CsvImportPreviewRow
import com.example.data.model.ProductCategory
import com.example.data.model.StockUnit

object CsvCatalogCodec {
    fun parseCsvMatrix(rawCsv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < rawCsv.length) {
            val c = rawCsv[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < rawCsv.length && rawCsv[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(field.toString().trim())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < rawCsv.length && rawCsv[i + 1] == '\n') i++
                        currentRow.add(field.toString().trim())
                        if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                        currentRow.clear()
                        field.clear()
                    }
                    '\n' -> {
                        currentRow.add(field.toString().trim())
                        if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                        currentRow.clear()
                        field.clear()
                    }
                    else -> field.append(c)
                }
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString().trim())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        }
        return rows
    }

    fun detectColumnMapping(headers: List<String>): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        headers.forEachIndexed { idx, header ->
            val h = header.trim().lowercase().replace(" ", "_")
            when {
                h in listOf("sku", "product_sku", "code") -> map["sku"] = idx
                h in listOf("name_en", "english_name", "product_name", "name") -> map["nameEn"] = idx
                h in listOf("name_gu", "gujarati_name", "gujarati") -> map["nameGu"] = idx
                h in listOf("name_hi", "hindi_name", "hindi") -> map["nameHi"] = idx
                h in listOf("category", "category_name") -> map["category"] = idx
                h in listOf("unit", "sale_unit", "measurement", "unit_code") -> map["unit"] = idx
                h in listOf("price", "selling_price", "price_inr") -> map["price"] = idx
                h in listOf("stock", "opening_stock", "quantity", "available_qty") -> map["stock"] = idx
            }
        }
        return map
    }

    fun buildImportPreview(
        rows: List<List<String>>,
        columnMapping: Map<String, Int>,
        existingProducts: List<CatalogProduct>
    ): List<CsvImportPreviewRow> {
        if (rows.size <= 1) return emptyList()
        val existingBySku = existingProducts.associateBy { it.sku.trim().uppercase() }
        val seenSkusInFile = mutableSetOf<String>()

        fun cell(row: List<String>, key: String): String {
            val idx = columnMapping[key] ?: return ""
            return row.getOrNull(idx)?.trim().orEmpty()
        }

        return rows.drop(1).mapIndexed { index, row ->
            val rowNum = index + 2
            val sku = cell(row, "sku")
            val nameEn = cell(row, "nameEn")
            val nameGu = cell(row, "nameGu")
            val nameHi = cell(row, "nameHi")
            val category = cell(row, "category").ifBlank { "Daily Vegetables" }
            val unitRaw = cell(row, "unit").ifBlank { "kg" }
            val priceRaw = cell(row, "price")
            val stockRaw = cell(row, "stock")

            val skuUpper = sku.uppercase()
            val matchedExisting = existingBySku[skuUpper]?.id

            var parsedPrice = 0L
            var parsedStock = 0.0
            val errors = mutableListOf<String>()

            if (sku.isBlank()) errors += "Missing SKU"
            else if (!seenSkusInFile.add(skuUpper)) errors += "Duplicate SKU inside CSV"
            if (nameEn.isBlank() && nameGu.isBlank()) errors += "Missing English or Gujarati name"

            val unitMatched = StockUnit.entries.any {
                it.wireCode.equals(unitRaw, ignoreCase = true) || it.name.equals(unitRaw, ignoreCase = true)
            }
            if (!unitMatched) errors += "Invalid unit '$unitRaw'"

            if (priceRaw.isNotBlank()) {
                val paise = CurrencyMath.parseRupeesToPaise(priceRaw)
                if (paise == null || paise < 0L) errors += "Invalid price '$priceRaw'"
                else parsedPrice = paise
            }

            if (stockRaw.isNotBlank()) {
                val qty = stockRaw.toDoubleOrNull()
                if (qty == null || qty < 0.0) errors += "Invalid stock '$stockRaw'"
                else parsedStock = qty
            }

            CsvImportPreviewRow(
                rowNumber = rowNum,
                sku = sku,
                nameEn = nameEn,
                nameGu = nameGu,
                nameHi = nameHi,
                categoryName = category,
                unitCode = StockUnit.fromWire(unitRaw).wireCode,
                sellingPricePaise = parsedPrice,
                openingStock = parsedStock,
                matchedExistingProductId = matchedExisting,
                error = errors.takeIf { it.isNotEmpty() }?.joinToString("; ")
            )
        }
    }

    fun exportProductsToCsv(
        products: List<CatalogProduct>,
        categoriesById: Map<String, ProductCategory>
    ): String {
        val header = listOf(
            "catalogue_no", "sku", "name_en", "name_gu", "name_hi",
            "category", "unit", "selling_price_inr", "available_stock",
            "publication_status", "website_visibility", "featured", "needs_review"
        ).joinToString(",")

        val lines = products.map { product ->
            val catName = categoriesById[product.categoryId]?.nameEn.orEmpty()
            val defaultOpt = product.defaultSaleOption
            val unit = defaultOpt?.unitCode ?: product.baseStockUnit
            val price = if ((defaultOpt?.sellingPricePaise ?: product.minSellingPricePaise) > 0L) {
                CurrencyMath.formatPaisePlain(defaultOpt?.sellingPricePaise ?: product.minSellingPricePaise)
            } else ""
            val stock = if (product.trackInventory) product.availableQuantity.toString() else "untracked"
            listOf(
                product.originalCatalogueNumber.takeIf { it > 0 }?.toString().orEmpty(),
                product.sku,
                product.nameEn,
                product.nameGu,
                product.nameHi,
                catName,
                unit,
                price,
                stock,
                product.publicationStatus,
                product.websiteVisibility,
                product.featured.toString(),
                product.needsReview.toString()
            ).joinToString(",") { escapeCsv(it) }
        }
        return (listOf(header) + lines).joinToString("\n")
    }

    private fun escapeCsv(raw: String): String {
        return if (raw.contains(",") || raw.contains("\"") || raw.contains("\n")) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }
}
