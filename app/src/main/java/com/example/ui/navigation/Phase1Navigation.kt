package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.ui.graphics.vector.ImageVector

enum class NavSection(val title: String) {
    DASHBOARD("DASHBOARD"),
    PAYMENTS("PAYMENTS"),
    PRODUCT_MANAGEMENT("PRODUCT MANAGEMENT"),
    PRICING_MANAGEMENT("PRICING MANAGEMENT"),
    INVENTORY_MANAGEMENT("INVENTORY MANAGEMENT"),
    CATALOGUE_TOOLS("CATALOGUE TOOLS"),
    OPERATIONS("ORDER OPERATIONS"),
    INTELLIGENCE("AI & RECIPES (PHASE 5)"),
    WEBSITE("STOREFRONT & WEB"),
    ADMINISTRATION("ADMINISTRATION")
}

enum class AdminDestination(
    val route: String,
    val label: String,
    val section: NavSection,
    val icon: ImageVector,
    val isOperational: Boolean,
    val plannedPhaseLabel: String = "",
    val plannedSummary: String = ""
) {
    OVERVIEW(
        route = "overview",
        label = "Overview",
        section = NavSection.DASHBOARD,
        icon = Icons.Default.Dashboard,
        isOperational = true
    ),

    // PRODUCT MANAGEMENT
    PRODUCT_DASHBOARD(
        route = "product_dashboard",
        label = "Product Dashboard",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.Inventory2,
        isOperational = true
    ),
    PRODUCTS(
        route = "products",
        label = "All Products",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.ShoppingBag,
        isOperational = true
    ),
    ADD_PRODUCT(
        route = "add_product",
        label = "Add / Edit Product",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.AddBox,
        isOperational = true
    ),
    CATEGORIES(
        route = "categories",
        label = "Product Categories",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.Category,
        isOperational = true
    ),
    PRODUCT_COLLECTIONS(
        route = "product_collections",
        label = "Product Collections",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.CollectionsBookmark,
        isOperational = true
    ),
    FEATURED_PRODUCTS(
        route = "featured_products",
        label = "Featured Products",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.Star,
        isOperational = true
    ),
    DRAFT_PRODUCTS(
        route = "draft_products",
        label = "Draft Products",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.EditNote,
        isOperational = true
    ),
    PUBLISHED_PRODUCTS(
        route = "published_products",
        label = "Published Products",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.Publish,
        isOperational = true
    ),
    HIDDEN_PRODUCTS(
        route = "hidden_products",
        label = "Hidden Products",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.VisibilityOff,
        isOperational = true
    ),
    ARCHIVED_PRODUCTS(
        route = "archived_products",
        label = "Archived Products",
        section = NavSection.PRODUCT_MANAGEMENT,
        icon = Icons.Default.Archive,
        isOperational = true
    ),

    // PRICING MANAGEMENT
    PRICE_OVERVIEW(
        route = "price_overview",
        label = "Price Overview",
        section = NavSection.PRICING_MANAGEMENT,
        icon = Icons.Default.CurrencyRupee,
        isOperational = true
    ),
    BULK_PRICE_UPDATE(
        route = "bulk_price_update",
        label = "Bulk Price Update",
        section = NavSection.PRICING_MANAGEMENT,
        icon = Icons.Default.PriceChange,
        isOperational = true
    ),
    PRICE_HISTORY(
        route = "price_history",
        label = "Price History",
        section = NavSection.PRICING_MANAGEMENT,
        icon = Icons.Default.Timeline,
        isOperational = true
    ),
    PRICE_CHANGE_RECORDS(
        route = "price_change_records",
        label = "Price Change Records",
        section = NavSection.PRICING_MANAGEMENT,
        icon = Icons.Default.History,
        isOperational = true
    ),

    // INVENTORY MANAGEMENT
    INVENTORY(
        route = "inventory",
        label = "Stock Overview",
        section = NavSection.INVENTORY_MANAGEMENT,
        icon = Icons.Default.Warehouse,
        isOperational = true
    ),
    STOCK_ADJUSTMENTS(
        route = "stock_adjustments",
        label = "Stock Adjustments",
        section = NavSection.INVENTORY_MANAGEMENT,
        icon = Icons.Default.Tune,
        isOperational = true
    ),
    LOW_STOCK(
        route = "low_stock",
        label = "Low Stock Alerts",
        section = NavSection.INVENTORY_MANAGEMENT,
        icon = Icons.Default.WarningAmber,
        isOperational = true
    ),
    OUT_OF_STOCK(
        route = "out_of_stock",
        label = "Out-of-Stock Items",
        section = NavSection.INVENTORY_MANAGEMENT,
        icon = Icons.Default.RemoveShoppingCart,
        isOperational = true
    ),
    STOCK_MOVEMENT_HISTORY(
        route = "stock_movement_history",
        label = "Stock Movement History",
        section = NavSection.INVENTORY_MANAGEMENT,
        icon = Icons.Default.Inventory,
        isOperational = true
    ),

    // CATALOGUE TOOLS
    PRODUCT_IMPORT(
        route = "product_import",
        label = "Product Import (CSV / 109)",
        section = NavSection.CATALOGUE_TOOLS,
        icon = Icons.Default.UploadFile,
        isOperational = true
    ),
    PRODUCT_EXPORT(
        route = "product_export",
        label = "Product Export",
        section = NavSection.CATALOGUE_TOOLS,
        icon = Icons.Default.Download,
        isOperational = true
    ),
    IMAGE_LIBRARY(
        route = "image_library",
        label = "Image Library",
        section = NavSection.CATALOGUE_TOOLS,
        icon = Icons.Default.PhotoLibrary,
        isOperational = true
    ),
    CATALOGUE_VALIDATION(
        route = "catalogue_validation",
        label = "Catalogue Validation",
        section = NavSection.CATALOGUE_TOOLS,
        icon = Icons.AutoMirrored.Filled.FactCheck,
        isOperational = true
    ),

    // PAYMENTS & FRAUD INTELLIGENCE
    PAYMENT_OVERVIEW(
        route = "payment_overview",
        label = "Payment Overview",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.Payments,
        isOperational = true
    ),
    MERCHANT_QR(
        route = "merchant_qr",
        label = "Merchant UPI QR",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.QrCode2,
        isOperational = true
    ),
    INCOMING_SUBMISSIONS(
        route = "incoming_submissions",
        label = "Incoming Submissions",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.QrCodeScanner,
        isOperational = true
    ),
    AI_VERIFICATION(
        route = "ai_verification",
        label = "AI Verification",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.AutoAwesome,
        isOperational = true
    ),
    TRANSACTION_RECONCILIATION(
        route = "transaction_reconciliation",
        label = "Transaction Reconciliation",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.AccountBalance,
        isOperational = true
    ),
    DUPLICATE_DETECTION(
        route = "duplicate_detection",
        label = "Duplicate Detection",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.ContentCopy,
        isOperational = true
    ),
    SUSPICIOUS_PAYMENTS(
        route = "suspicious_payments",
        label = "Suspicious Payments",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.GppMaybe,
        isOperational = true
    ),
    VERIFIED_PAYMENTS(
        route = "verified_payments",
        label = "Verified Payments",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.CheckCircle,
        isOperational = true
    ),
    REJECTED_PAYMENTS(
        route = "rejected_payments",
        label = "Rejected Payments",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.WarningAmber,
        isOperational = true
    ),
    PAYMENT_HISTORY(
        route = "payment_history",
        label = "Payment History",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.History,
        isOperational = true
    ),
    VERIFICATION_SETTINGS(
        route = "verification_settings",
        label = "Verification Settings",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.Settings,
        isOperational = true
    ),
    PAYMENT_AUDIT_HISTORY(
        route = "payment_audit_history",
        label = "Payment Audit History",
        section = NavSection.PAYMENTS,
        icon = Icons.Default.Policy,
        isOperational = true
    ),

    // PHASE 3 — ORDER OPERATIONS
    ORDER_DASHBOARD(
        route = "order_dashboard",
        label = "Order Dashboard",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.Dashboard,
        isOperational = true
    ),
    ORDERS(
        route = "orders",
        label = "Live Order Queues",
        section = NavSection.OPERATIONS,
        icon = Icons.AutoMirrored.Filled.ReceiptLong,
        isOperational = true
    ),
    PICKING_DESK(
        route = "picking_desk",
        label = "Picking & Packing",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.Inventory,
        isOperational = true
    ),
    FULFILMENT_SETTINGS(
        route = "fulfilment_settings",
        label = "Pickup, Delivery & Slots",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.LocalShipping,
        isOperational = true
    ),
    REFUND_MANAGEMENT(
        route = "refund_management",
        label = "Refund Management",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.Payments,
        isOperational = true
    ),
    CUSTOMERS(
        route = "customers",
        label = "Customers CRM",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.People,
        isOperational = true
    ),
    ORDER_REPORTS(
        route = "order_reports",
        label = "Order Reports & CSV",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.Assessment,
        isOperational = true
    ),
    CHECKOUT_TEST_CONSOLE(
        route = "checkout_test_console",
        label = "Checkout Test Console",
        section = NavSection.OPERATIONS,
        icon = Icons.Default.AddShoppingCart,
        isOperational = true
    ),
    AI_ASSISTANT(
        route = "ai_assistant",
        label = "AI Shopping Assistant",
        section = NavSection.INTELLIGENCE,
        icon = Icons.Default.AutoAwesome,
        isOperational = true
    ),
    RECIPE_MANAGEMENT(
        route = "recipe_management",
        label = "Recipe Intelligence",
        section = NavSection.INTELLIGENCE,
        icon = Icons.Default.MenuBook,
        isOperational = true
    ),
    REPORTS(
        route = "reports",
        label = "Live Commerce Reports",
        section = NavSection.INTELLIGENCE,
        icon = Icons.Default.Assessment,
        isOperational = true
    ),
    WEBSITE_MANAGEMENT(
        route = "website_management",
        label = "Website Management",
        section = NavSection.WEBSITE,
        icon = Icons.Default.Language,
        isOperational = true
    ),
    WEBSITE_PREVIEW(
        route = "website_preview",
        label = "Website Preview",
        section = NavSection.WEBSITE,
        icon = Icons.Default.Preview,
        isOperational = true
    ),

    // ADMINISTRATION
    STAFF_MANAGEMENT(
        route = "staff_management",
        label = "Staff Management",
        section = NavSection.ADMINISTRATION,
        icon = Icons.Default.Group,
        isOperational = true
    ),
    ACTIVITY_LOGS(
        route = "activity_logs",
        label = "Activity Logs",
        section = NavSection.ADMINISTRATION,
        icon = Icons.Default.History,
        isOperational = true
    ),
    BUSINESS_SETTINGS(
        route = "business_settings",
        label = "Business Settings",
        section = NavSection.ADMINISTRATION,
        icon = Icons.Default.Business,
        isOperational = true
    ),
    SECURITY(
        route = "security",
        label = "Security",
        section = NavSection.ADMINISTRATION,
        icon = Icons.Default.Security,
        isOperational = true
    );

    companion object {
        val mobileBottomTabs: List<AdminDestination> = listOf(
            OVERVIEW,
            PRODUCTS,
            BUSINESS_SETTINGS,
            STAFF_MANAGEMENT,
            ACTIVITY_LOGS
        )
    }
}
