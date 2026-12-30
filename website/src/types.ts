export type StorefrontLanguage = "gu" | "hi" | "en";

export interface PublicStoreDirectory {
  businessId: string;
  storeSlug: string;
  businessName: string;
  gujaratiBusinessName: string;
  invocationEn?: string;
  invocationGu?: string;
  sacredSymbol?: string;
  mobile: string;
  whatsapp: string;
  instagram: string;
  englishAddress: string;
  gujaratiAddress: string;
}

export interface ProductCategory {
  id: string;
  businessId: string;
  parentCategoryId: string;
  nameEn: string;
  nameGu: string;
  nameHi: string;
  slug: string;
  description: string;
  displayOrder: number;
  isActive: boolean;
  isFeatured: boolean;
  websiteVisibility: string;
}

export interface SaleOption {
  id: string;
  optionName: string;
  unitCode: string;
  baseUnitConversion: number;
  quantityStep: number;
  minimumSaleQty: number;
  maximumSaleQty: number;
  regularPricePaise: number;
  sellingPricePaise: number;
  promoPricePaise: number;
  promoStartMs: number;
  promoEndMs: number;
  isDefault: boolean;
  isActive: boolean;
}

export interface CatalogProduct {
  id: string;
  businessId: string;
  sku: string;
  slug: string;
  canonicalName: string;
  productType: string;
  categoryId: string;
  nameEn: string;
  nameGu: string;
  nameHi: string;
  shortDescEn: string;
  shortDescGu: string;
  shortDescHi: string;
  searchAliases: string[];
  normalizedSearchTokens: string[];
  baseStockUnit: string;
  saleOptions: SaleOption[];
  minSellingPricePaise: number;
  trackInventory: boolean;
  allowBackorder: boolean;
  onHandQuantity: number;
  reservedQuantity: number;
  availableQuantity: number;
  lowStockThreshold: number;
  isFeatured: boolean;
  isActive: boolean;
  publicationStatus: string;
  websiteVisibility: string;
  sortOrder: number;
  version: number;
  primaryImageDataUri: string;
}

export interface WebsiteOffer {
  id: string;
  titleEn: string;
  titleGu: string;
  titleHi: string;
  subtitleEn: string;
  badgeText: string;
  promoCode: string;
  discountType: "PERCENT" | "FLAT_PAISE" | "BANNER_ONLY" | string;
  discountValue: number;
  minCartPaise: number;
  maxDiscountPaise: number;
  active: boolean;
}

export interface AiAndStorefrontSettings {
  businessId: string;
  websiteEnabled: boolean;
  websiteUrl: string;
  maintenanceMessageGu: string;
  maintenanceMessageEn: string;
  minimumCartValuePaise: number;
  showInventoryOnWebsite: boolean;
  showExactStockCountOnWebsite: boolean;
  showLowStockBadgeOnWebsite: boolean;
  showOutOfStockProductsOnStorefront: boolean;
  outOfStockLabelGu: string;
  outOfStockLabelHi: string;
  outOfStockLabelEn: string;
  enableCategoryFilter: boolean;
  enableSearchBar: boolean;
  enableProductTypeFilter: boolean;
  enablePriceSort: boolean;
  offers: WebsiteOffer[];
  heroBannerHeadlineGu: string;
  heroBannerHeadlineEn: string;
  heroBannerSubtextGu: string;
  heroBannerSubtextEn: string;
}

export interface OrderSettings {
  businessId: string;
  pickupEnabled: boolean;
  deliveryEnabled: boolean;
  autoConfirmAfterVerifiedPayment: boolean;
  reservationTimeoutMinutes: number;
  gstTaxEnabled: boolean;
  gstPercentBps: number;
  gstin: string;
  storeHoursSummary: string;
  allowCancellationBeforePrep: boolean;
  allowSubstitutions: boolean;
  allowWeightAdjustments: boolean;
}

export interface DeliveryZone {
  id: string;
  businessId: string;
  zoneName: string;
  areaSummary: string;
  minOrderPaise: number;
  deliveryFeePaise: number;
  freeDeliveryThresholdPaise: number;
  estimatedWindowMinutes: number;
  active: boolean;
}

export interface FulfilmentSlot {
  id: string;
  businessId: string;
  fulfilmentType: "PICKUP" | "DELIVERY" | string;
  dateIso: string;
  windowLabel: string;
  maxOrders: number;
  reservedOrders: number;
  active: boolean;
}

export interface PublicPaymentConfigSnapshot {
  businessId: string;
  activeQrVersionId: string;
  qrImageDataUri: string;
  merchantDisplayName: string;
  merchantVpa: string;
  paymentInstructions: string;
  paymentSubmissionEnabled: boolean;
}

export interface CartItem {
  productId: string;
  saleOptionId: string;
  optionName: string;
  unitCode: string;
  quantity: number;
  addedVia?: string;
  sourceRecipeName?: string;
  addedAtMs?: number;
}

export interface OrderRecord {
  id: string;
  businessId: string;
  orderNumber: string;
  customerId: string;
  customerUserId: string;
  customerName: string;
  customerMobile: string;
  customerEmail?: string;
  deliveryAddress: string;
  deliveryLandmark?: string;
  deliveryZoneId?: string;
  deliveryZoneName?: string;
  fulfilmentType: "PICKUP" | "DELIVERY" | string;
  slotDateIso?: string;
  slotWindowLabel?: string;
  orderStatus: string;
  paymentStatus: string;
  paymentIntentId: string;
  trackingLast4Pin?: string;
  subtotalPaise: number;
  deliveryFeePaise: number;
  discountPaise: number;
  appliedPromoCode?: string;
  taxPaise: number;
  grandTotalPaise: number;
  verifiedPaidPaise: number;
  balanceDuePaise: number;
  currency: string;
  customerNotes?: string;
  hasPendingCustomerApproval?: boolean;
  version: number;
  createdAt?: unknown;
  updatedAt?: unknown;
}

export interface PaymentIntent {
  id: string;
  businessId: string;
  orderId: string;
  orderReference: string;
  orderStatus: string;
  customerUserId: string;
  expectedAmountPaise: number;
  merchantQrVersionId: string;
  expectedMerchantName: string;
  expectedMerchantVpa: string;
  status: string;
  retryCount: number;
  latestSubmissionId?: string;
}

export interface OrderSubstitutionRecord {
  id: string;
  businessId: string;
  orderId: string;
  originalProductName: string;
  proposedProductName: string;
  proposedOptionName: string;
  proposedQuantity: number;
  priceDifferencePaise: number;
  reason: string;
  customerApprovalStatus: string;
}

export interface OrderAdjustmentRecord {
  id: string;
  businessId: string;
  orderId: string;
  productName: string;
  originalQuantity: number;
  adjustedQuantity: number;
  deltaAmountPaise: number;
  reason: string;
  customerApprovalStatus: string;
}

export interface OrderEventRecord {
  id: string;
  action: string;
  newOrderStatus: string;
  newPaymentStatus: string;
  detail: string;
  actorName: string;
  createdAt?: { seconds: number };
}
