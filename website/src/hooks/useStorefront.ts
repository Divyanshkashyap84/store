import { useCallback, useEffect, useMemo, useState } from "react";
import {
  collection,
  doc,
  getDoc,
  getDocs,
  onSnapshot,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  Timestamp,
  where,
  writeBatch,
} from "firebase/firestore";
import {
  db,
  DEFAULT_BUSINESS_ID,
  getOrCreateWebCustomerId,
  STORE_SLUG,
} from "../firebase";
import {
  AiAndStorefrontSettings,
  CartItem,
  CatalogProduct,
  DeliveryZone,
  FulfilmentSlot,
  OrderAdjustmentRecord,
  OrderEventRecord,
  OrderRecord,
  OrderSettings,
  OrderSubstitutionRecord,
  PaymentIntent,
  ProductCategory,
  PublicPaymentConfigSnapshot,
  PublicStoreDirectory,
  SaleOption,
  StorefrontLanguage,
} from "../types";
import {
  compressAndHashEvidenceFile,
  computeOfferDiscountPaise,
  DEFAULT_AI_SETTINGS,
  effectiveOptionPricePaise,
  formatOrderNumber,
  generateUuidShort,
  sha256HexString,
} from "../utils/commerce";
import { SEED_CATEGORIES, SEED_PRODUCTS } from "../data/seedCatalog";

const DEFAULT_ORDER_SETTINGS: OrderSettings = {
  businessId: "",
  pickupEnabled: true,
  deliveryEnabled: false,
  autoConfirmAfterVerifiedPayment: false,
  reservationTimeoutMinutes: 30,
  gstTaxEnabled: false,
  gstPercentBps: 0,
  gstin: "",
  storeHoursSummary: "07:00 AM – 09:00 PM IST",
  allowCancellationBeforePrep: true,
  allowSubstitutions: true,
  allowWeightAdjustments: true,
};

function tsSeconds(v: unknown): number {
  if (!v || typeof v !== "object") return 0;
  const rec = v as { seconds?: number; toMillis?: () => number };
  if (typeof rec.toMillis === "function") return rec.toMillis() / 1000;
  return typeof rec.seconds === "number" ? rec.seconds : 0;
}

export function useStorefront() {
  const webUid = useMemo(() => getOrCreateWebCustomerId(), []);
  const [businessId, setBusinessId] = useState<string>(DEFAULT_BUSINESS_ID);
  const [loading, setLoading] = useState<boolean>(true);
  const [error, setError] = useState<string | null>(null);
  const [mutating, setMutating] = useState<boolean>(false);

  const [storeDirectory, setStoreDirectory] = useState<PublicStoreDirectory>({
    businessId: DEFAULT_BUSINESS_ID,
    storeSlug: STORE_SLUG,
    businessName: "BAJRANG VEGETABLE",
    gujaratiBusinessName: "બજરંગ વેજીટેબલ",
    invocationEn: "|| Shree Ganeshay Namah ||",
    invocationGu: "।। શ્રી ગણેશાય નમઃ ।।",
    sacredSymbol: "|| 卐 ||",
    mobile: "9408802999",
    whatsapp: "9408805666",
    instagram: "@bajrangvegetable",
    englishAddress: "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad.",
    gujaratiAddress: "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ.",
  });

  const [categories, setCategories] = useState<ProductCategory[]>(SEED_CATEGORIES);
  const [products, setProducts] = useState<CatalogProduct[]>(SEED_PRODUCTS);
  const [aiSettings, setAiSettings] = useState<AiAndStorefrontSettings>(DEFAULT_AI_SETTINGS);
  const [orderSettings, setOrderSettings] = useState<OrderSettings>(DEFAULT_ORDER_SETTINGS);
  const [deliveryZones, setDeliveryZones] = useState<DeliveryZone[]>([]);
  const [fulfilmentSlots, setFulfilmentSlots] = useState<FulfilmentSlot[]>([]);
  const [paymentConfig, setPaymentConfig] = useState<PublicPaymentConfigSnapshot | null>(null);

  const [cartItems, setCartItems] = useState<CartItem[]>([]);
  const [lang, setLangState] = useState<StorefrontLanguage>(() => {
    try {
      const saved = window.localStorage.getItem("bv_web_lang") as StorefrontLanguage | null;
      return saved === "hi" || saved === "en" || saved === "gu" ? saved : "gu";
    } catch {
      return "gu";
    }
  });

  const [myOrders, setMyOrders] = useState<OrderRecord[]>([]);
  const [myPaymentIntents, setMyPaymentIntents] = useState<PaymentIntent[]>([]);
  const [lookedUpOrder, setLookedUpOrder] = useState<OrderRecord | null>(null);
  const [lookedUpIntent, setLookedUpIntent] = useState<PaymentIntent | null>(null);

  // Resolve publicStore/{slug} -> authoritative businessId
  useEffect(() => {
    let cancelled = false;
    const storeRef = doc(db, "publicStore", STORE_SLUG);
    const unsub = onSnapshot(
      storeRef,
      (snap) => {
        if (cancelled || !snap.exists()) {
          setLoading(false);
          return;
        }
        const data = snap.data() as Partial<PublicStoreDirectory>;
        if (data.businessId) {
          setBusinessId(data.businessId);
          setStoreDirectory((prev) => ({
            ...prev,
            ...data,
            businessId: data.businessId!,
          }));
        }
        setLoading(false);
      },
      (err) => {
        console.error("publicStore listener error:", err);
        setLoading(false);
      }
    );
    return () => {
      cancelled = true;
      unsub();
    };
  }, []);

  // Attach real-time Firestore listeners once businessId is known
  useEffect(() => {
    if (!businessId) return;
    const bizRef = doc(db, "businesses", businessId);

    const unsubCats = onSnapshot(
      collection(bizRef, "publicCategories"),
      (snap) => {
        const list: ProductCategory[] = snap.docs.map((d) => {
          const data = d.data();
          return {
            id: d.id,
            businessId: String(data.businessId || businessId),
            parentCategoryId: String(data.parentCategoryId || ""),
            nameEn: String(data.nameEn || ""),
            nameGu: String(data.nameGu || ""),
            nameHi: String(data.nameHi || ""),
            slug: String(data.slug || d.id),
            description: String(data.description || ""),
            displayOrder: Number(data.displayOrder || 0),
            isActive: data.isActive !== false,
            isFeatured: Boolean(data.isFeatured),
            websiteVisibility: String(data.websiteVisibility || "VISIBLE"),
          };
        });
        list.sort((a, b) => a.displayOrder - b.displayOrder);
        if (list.length > 0) setCategories(list);
      },
      (err) => console.error("publicCategories listener:", err)
    );

    const unsubProds = onSnapshot(
      collection(bizRef, "publicCatalog"),
      (snap) => {
        const list: CatalogProduct[] = snap.docs.map((d) => {
          const data = d.data();
          return {
            id: d.id,
            businessId: String(data.businessId || businessId),
            sku: String(data.sku || ""),
            slug: String(data.slug || d.id),
            canonicalName: String(data.canonicalName || ""),
            productType: String(data.productType || "VEGETABLE"),
            categoryId: String(data.categoryId || ""),
            nameEn: String(data.nameEn || ""),
            nameGu: String(data.nameGu || ""),
            nameHi: String(data.nameHi || ""),
            shortDescEn: String(data.shortDescEn || ""),
            shortDescGu: String(data.shortDescGu || ""),
            shortDescHi: String(data.shortDescHi || ""),
            searchAliases: Array.isArray(data.searchAliases) ? data.searchAliases : [],
            normalizedSearchTokens: Array.isArray(data.normalizedSearchTokens)
              ? data.normalizedSearchTokens
              : [],
            baseStockUnit: String(data.baseStockUnit || "kg"),
            saleOptions: Array.isArray(data.saleOptions)
              ? data.saleOptions.map((o: Record<string, unknown>) => ({
                  id: String(o.id || ""),
                  optionName: String(o.optionName || ""),
                  unitCode: String(o.unitCode || "kg"),
                  baseUnitConversion: Number(o.baseUnitConversion || 1),
                  quantityStep: Number(o.quantityStep || 1),
                  minimumSaleQty: Number(o.minimumSaleQty || 1),
                  maximumSaleQty: Number(o.maximumSaleQty || 25),
                  regularPricePaise: Number(o.regularPricePaise || 0),
                  sellingPricePaise: Number(o.sellingPricePaise || 0),
                  promoPricePaise: Number(o.promoPricePaise || 0),
                  promoStartMs: Number(o.promoStartMs || 0),
                  promoEndMs: Number(o.promoEndMs || 0),
                  isDefault: Boolean(o.isDefault ?? o.defaultOption),
                  isActive: o.isActive !== false && o.active !== false,
                }))
              : [],
            minSellingPricePaise: Number(data.minSellingPricePaise || 0),
            trackInventory: data.trackInventory !== false,
            allowBackorder: Boolean(data.allowBackorder),
            onHandQuantity: Number(data.onHandQuantity || 0),
            reservedQuantity: Number(data.reservedQuantity || 0),
            availableQuantity: Number(data.availableQuantity || 0),
            lowStockThreshold: Number(data.lowStockThreshold || 5),
            isFeatured: Boolean(data.isFeatured ?? data.featured),
            isActive: data.isActive !== false && data.active !== false,
            publicationStatus: String(data.publicationStatus || "PUBLISHED"),
            websiteVisibility: String(data.websiteVisibility || "VISIBLE"),
            sortOrder: Number(data.sortOrder || 0),
            version: Number(data.version || 1),
            primaryImageDataUri: String(data.primaryImageDataUri || ""),
          };
        });
        list.sort((a, b) => a.sortOrder - b.sortOrder);
        if (list.length > 0) setProducts(list);
      },
      (err) => {
        console.error("publicCatalog listener:", err);
        setError("Could not load storefront catalogue. Please refresh.");
      }
    );

    const unsubAi = onSnapshot(
      doc(bizRef, "aiSettings", "primary"),
      (snap) => {
        if (!snap.exists()) {
          setAiSettings({ ...DEFAULT_AI_SETTINGS, businessId });
          return;
        }
        const d = snap.data();
        setAiSettings({
          ...DEFAULT_AI_SETTINGS,
          businessId,
          websiteEnabled: d.websiteEnabled !== false,
          websiteUrl: String(d.websiteUrl || DEFAULT_AI_SETTINGS.websiteUrl),
          maintenanceMessageGu: String(
            d.maintenanceMessageGu || DEFAULT_AI_SETTINGS.maintenanceMessageGu
          ),
          maintenanceMessageEn: String(
            d.maintenanceMessageEn || DEFAULT_AI_SETTINGS.maintenanceMessageEn
          ),
          minimumCartValuePaise: Number(d.minimumCartValuePaise || 0),
          showInventoryOnWebsite: d.showInventoryOnWebsite !== false,
          showExactStockCountOnWebsite: d.showExactStockCountOnWebsite !== false,
          showLowStockBadgeOnWebsite: d.showLowStockBadgeOnWebsite !== false,
          showOutOfStockProductsOnStorefront:
            d.showOutOfStockProductsOnStorefront !== false,
          outOfStockLabelGu: String(
            d.outOfStockLabelGu || DEFAULT_AI_SETTINGS.outOfStockLabelGu
          ),
          outOfStockLabelHi: String(
            d.outOfStockLabelHi || DEFAULT_AI_SETTINGS.outOfStockLabelHi
          ),
          outOfStockLabelEn: String(
            d.outOfStockLabelEn || DEFAULT_AI_SETTINGS.outOfStockLabelEn
          ),
          enableCategoryFilter: d.enableCategoryFilter !== false,
          enableSearchBar: d.enableSearchBar !== false,
          enableProductTypeFilter: d.enableProductTypeFilter !== false,
          enablePriceSort: d.enablePriceSort !== false,
          offers: Array.isArray(d.offers)
            ? d.offers.map((o: Record<string, unknown>) => ({
                id: String(o.id || ""),
                titleEn: String(o.titleEn || ""),
                titleGu: String(o.titleGu || ""),
                titleHi: String(o.titleHi || ""),
                subtitleEn: String(o.subtitleEn || ""),
                badgeText: String(o.badgeText || "DEAL"),
                promoCode: String(o.promoCode || ""),
                discountType: String(o.discountType || "BANNER_ONLY"),
                discountValue: Number(o.discountValue || 0),
                minCartPaise: Number(o.minCartPaise || 0),
                maxDiscountPaise: Number(o.maxDiscountPaise || 0),
                active: o.active !== false,
              }))
            : [],
          heroBannerHeadlineGu: String(
            d.heroBannerHeadlineGu || DEFAULT_AI_SETTINGS.heroBannerHeadlineGu
          ),
          heroBannerHeadlineEn: String(
            d.heroBannerHeadlineEn || DEFAULT_AI_SETTINGS.heroBannerHeadlineEn
          ),
          heroBannerSubtextGu: String(
            d.heroBannerSubtextGu || DEFAULT_AI_SETTINGS.heroBannerSubtextGu
          ),
          heroBannerSubtextEn: String(
            d.heroBannerSubtextEn || DEFAULT_AI_SETTINGS.heroBannerSubtextEn
          ),
        });
      },
      (err) => console.error("aiSettings listener:", err)
    );

    const unsubOrderSettings = onSnapshot(
      doc(bizRef, "orderSettings", "primary"),
      (snap) => {
        if (!snap.exists()) return;
        const d = snap.data();
        setOrderSettings({
          ...DEFAULT_ORDER_SETTINGS,
          businessId,
          pickupEnabled: d.pickupEnabled !== false,
          deliveryEnabled: Boolean(d.deliveryEnabled),
          autoConfirmAfterVerifiedPayment: Boolean(d.autoConfirmAfterVerifiedPayment),
          reservationTimeoutMinutes: Number(d.reservationTimeoutMinutes || 30),
          gstTaxEnabled: Boolean(d.gstTaxEnabled),
          gstPercentBps: Number(d.gstPercentBps || 0),
          gstin: String(d.gstin || ""),
          storeHoursSummary: String(d.storeHoursSummary || DEFAULT_ORDER_SETTINGS.storeHoursSummary),
          allowCancellationBeforePrep: d.allowCancellationBeforePrep !== false,
          allowSubstitutions: d.allowSubstitutions !== false,
          allowWeightAdjustments: d.allowWeightAdjustments !== false,
        });
      },
      (err) => console.error("orderSettings listener:", err)
    );

    const unsubZones = onSnapshot(
      collection(bizRef, "deliveryZones"),
      (snap) => {
        const list = snap.docs
          .map((d) => ({ id: d.id, ...d.data() } as DeliveryZone))
          .filter((z) => z.active);
        setDeliveryZones(list);
      },
      (err) => console.error("deliveryZones listener:", err)
    );

    const unsubSlots = onSnapshot(
      collection(bizRef, "fulfilmentSlots"),
      (snap) => {
        const list = snap.docs
          .map((d) => ({ id: d.id, ...d.data() } as FulfilmentSlot))
          .filter((s) => s.active && s.maxOrders > s.reservedOrders);
        setFulfilmentSlots(list);
      },
      (err) => console.error("fulfilmentSlots listener:", err)
    );

    const unsubPayConfig = onSnapshot(
      doc(bizRef, "publicPaymentConfig", "primary"),
      (snap) => {
        if (!snap.exists()) {
          setPaymentConfig(null);
          return;
        }
        const d = snap.data();
        setPaymentConfig({
          businessId,
          activeQrVersionId: String(d.activeQrVersionId || ""),
          qrImageDataUri: String(d.qrImageDataUri || ""),
          merchantDisplayName: String(d.merchantDisplayName || "Divyansh Kashyap"),
          merchantVpa: String(d.merchantVpa || ""),
          paymentInstructions: String(d.paymentInstructions || ""),
          paymentSubmissionEnabled: d.paymentSubmissionEnabled !== false,
        });
      },
      (err) => console.error("publicPaymentConfig listener:", err)
    );

    const unsubCart = onSnapshot(
      doc(bizRef, "carts", webUid),
      (snap) => {
        if (!snap.exists()) {
          setCartItems([]);
          return;
        }
        const d = snap.data();
        setCartItems(Array.isArray(d.items) ? (d.items as CartItem[]) : []);
      },
      (err) => console.error("carts listener:", err)
    );

    const unsubOrders = onSnapshot(
      query(collection(bizRef, "orders"), where("customerUserId", "==", webUid)),
      (snap) => {
        const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as OrderRecord));
        list.sort((a, b) => tsSeconds(b.createdAt) - tsSeconds(a.createdAt));
        setMyOrders(list);
      },
      (err) => console.error("orders listener:", err)
    );

    const unsubIntents = onSnapshot(
      query(collection(bizRef, "paymentIntents"), where("customerUserId", "==", webUid)),
      (snap) => {
        setMyPaymentIntents(
          snap.docs.map((d) => ({ id: d.id, ...d.data() } as PaymentIntent))
        );
      },
      (err) => console.error("paymentIntents listener:", err)
    );

    return () => {
      unsubCats();
      unsubProds();
      unsubAi();
      unsubOrderSettings();
      unsubZones();
      unsubSlots();
      unsubPayConfig();
      unsubCart();
      unsubOrders();
      unsubIntents();
    };
  }, [businessId, webUid]);

  const setLang = useCallback((nextLang: StorefrontLanguage) => {
    setLangState(nextLang);
    try {
      window.localStorage.setItem("bv_web_lang", nextLang);
    } catch {
      // ignore storage errors
    }
  }, []);

  const saveCart = useCallback(
    async (nextItems: CartItem[]) => {
      setCartItems(nextItems);
      try {
        await setDoc(doc(db, "businesses", businessId, "carts", webUid), {
          businessId,
          customerUserId: webUid,
          preferredLanguage: lang,
          items: nextItems.slice(0, 100),
          updatedAt: serverTimestamp(),
        });
      } catch (err) {
        console.error("saveCart failed:", err);
      }
    },
    [businessId, lang, webUid]
  );

  const setItemQuantity = useCallback(
    async (product: CatalogProduct, optionId: string, nextQty: number) => {
      const opt = product.saleOptions.find((o) => o.id === optionId && o.isActive);
      if (!opt) return;
      const minQty = opt.minimumSaleQty > 0 ? opt.minimumSaleQty : 0;
      const maxByOption = opt.maximumSaleQty > 0 ? opt.maximumSaleQty : 99;
      const maxByStock =
        product.trackInventory && !product.allowBackorder && opt.baseUnitConversion > 0
          ? Math.max(0, Math.floor(product.availableQuantity / opt.baseUnitConversion))
          : maxByOption;
      const maxAllowed = Math.floor(Math.min(maxByOption, maxByStock));
      const rawClamped = nextQty <= 0 ? 0 : Math.min(nextQty, maxAllowed);
      const clampedQty =
        rawClamped <= 0 || (minQty > 0 && rawClamped + 1e-6 < minQty)
          ? 0
          : rawClamped;

      const without = cartItems.filter(
        (i) => !(i.productId === product.id && i.saleOptionId === optionId)
      );
      if (clampedQty <= 0) {
        await saveCart(without);
        return;
      }
      const next: CartItem[] = [
        ...without,
        {
          productId: product.id,
          saleOptionId: optionId,
          optionName: opt.optionName,
          unitCode: opt.unitCode,
          quantity: Number(clampedQty.toFixed(2)),
          addedVia: "WEB_STOREFRONT",
          addedAtMs: Date.now(),
        },
      ];
      await saveCart(next);
    },
    [cartItems, saveCart]
  );

  const clearCart = useCallback(async () => {
    await saveCart([]);
  }, [saveCart]);

  const placeOrder = useCallback(
    async (params: {
      fulfilmentType: "PICKUP" | "DELIVERY";
      selectedZone: DeliveryZone | null;
      selectedSlot: FulfilmentSlot | null;
      customerName: string;
      customerMobile: string;
      customerEmail: string;
      deliveryAddress: string;
      deliveryLandmark: string;
      customerNotes: string;
      appliedPromoCode: string;
    }): Promise<{ order: OrderRecord; intent: PaymentIntent }> => {
      if (!aiSettings.websiteEnabled) {
        throw new Error(aiSettings.maintenanceMessageEn || "Storefront checkout is currently paused.");
      }
      if (
        !paymentConfig ||
        !paymentConfig.paymentSubmissionEnabled ||
        !paymentConfig.activeQrVersionId ||
        !paymentConfig.merchantVpa
      ) {
        throw new Error("Store merchant UPI QR is currently inactive. Please contact BAJRANG VEGETABLE.");
      }
      const cleanMobile = params.customerMobile.replace(/\D/g, "").slice(-10);
      if (params.customerName.trim().length < 2) {
        throw new Error("Please enter your full name.");
      }
      if (cleanMobile.length < 10) {
        throw new Error("Please enter a valid 10-digit mobile number.");
      }
      if (params.fulfilmentType === "DELIVERY" && params.deliveryAddress.trim().length < 8) {
        throw new Error("Please enter your complete delivery address.");
      }
      if (cartItems.length === 0) {
        throw new Error("Your cart is empty.");
      }

      setMutating(true);
      try {
        const bizRef = doc(db, "businesses", businessId);
        const year = new Date().getFullYear();
        const counterId = `year_${year}`;
        const customerDocId = `cust_${webUid.slice(0, 24)}_${cleanMobile}`;
        const orderId = `ord_${generateUuidShort(16)}`;
        const intentId = `pi_${generateUuidShort(16)}`;
        const tokenHash = await sha256HexString(generateUuidShort(16));
        const idempotencyKey = `web_${generateUuidShort(16)}`;

        const result = await runTransaction(db, async (tx) => {
          const settingsSnap = await tx.get(doc(bizRef, "orderSettings", "primary"));
          const liveOrderSettings = settingsSnap.exists()
            ? ({ ...DEFAULT_ORDER_SETTINGS, ...settingsSnap.data() } as OrderSettings)
            : orderSettings;

          const aiSnap = await tx.get(doc(bizRef, "aiSettings", "primary"));
          const liveAi = aiSnap.exists()
            ? ({ ...DEFAULT_AI_SETTINGS, ...aiSnap.data() } as AiAndStorefrontSettings)
            : aiSettings;
          if (!liveAi.websiteEnabled) {
            throw new Error(liveAi.maintenanceMessageEn || "Storefront checkout is temporarily paused.");
          }

          if (params.fulfilmentType === "PICKUP" && !liveOrderSettings.pickupEnabled) {
            throw new Error("Store pickup is currently disabled by store admin.");
          }
          if (params.fulfilmentType === "DELIVERY" && !liveOrderSettings.deliveryEnabled) {
            throw new Error("Local delivery is currently disabled. Please choose Store Pickup.");
          }

          const counterRef = doc(bizRef, "orderCounters", counterId);
          const counterSnap = await tx.get(counterRef);
          const customerRef = doc(bizRef, "customers", customerDocId);
          const customerSnap = await tx.get(customerRef);
          const slotRef = params.selectedSlot
            ? doc(bizRef, "fulfilmentSlots", params.selectedSlot.id)
            : null;
          const slotSnap = slotRef ? await tx.get(slotRef) : null;
          const zoneRef =
            params.fulfilmentType === "DELIVERY" && params.selectedZone
              ? doc(bizRef, "deliveryZones", params.selectedZone.id)
              : null;
          const zoneSnap = zoneRef ? await tx.get(zoneRef) : null;

          const prodSnaps = await Promise.all(
            cartItems.map((line) => tx.get(doc(bizRef, "publicCatalog", line.productId)))
          );
          const masterProdSnaps = await Promise.all(
            cartItems.map((line) => tx.get(doc(bizRef, "products", line.productId)))
          );

          const liveZone =
            zoneSnap && zoneSnap.exists()
              ? ({ id: zoneSnap.id, ...zoneSnap.data() } as DeliveryZone)
              : params.selectedZone;
          if (params.fulfilmentType === "DELIVERY" && liveOrderSettings.deliveryEnabled && liveZone && !liveZone.active) {
            throw new Error(`Delivery zone '${liveZone.zoneName}' is currently inactive.`);
          }

          if (slotSnap && slotRef) {
            if (!slotSnap.exists()) throw new Error("Selected time slot no longer exists.");
            const slotData = slotSnap.data() as FulfilmentSlot;
            if (!slotData.active || slotData.reservedOrders >= slotData.maxOrders) {
              throw new Error(`Time slot '${slotData.windowLabel}' just filled up.`);
            }
          }

          const nowMs = Date.now();
          let recomputedSubtotal = 0;
          const orderItemsPayload: Array<Record<string, unknown>> = [];
          const reservationItemsPayload: Array<Record<string, unknown>> = [];
          const stockUpdates: Array<{
            pubRef: ReturnType<typeof doc>;
            masterRef: ReturnType<typeof doc> | null;
            newReserved: number;
            newAvail: number;
            pubNextVersion: number;
            masterNextVersion: number;
          }> = [];

          for (let i = 0; i < cartItems.length; i++) {
            const line = cartItems[i];
            const snap = prodSnaps[i];
            const masterSnap = masterProdSnaps[i];
            if (!snap.exists()) {
              throw new Error("One of your cart items was removed from the catalogue.");
            }
            const prod = snap.data() as Record<string, unknown>;
            const masterProd = masterSnap.exists()
              ? (masterSnap.data() as Record<string, unknown>)
              : null;
            const stockSource = masterProd || prod;
            const prodName = String(prod.nameEn || prod.nameGu || prod.canonicalName || "Produce");
            if (prod.isActive === false || prod.publicationStatus !== "PUBLISHED") {
              throw new Error(`${prodName} is currently unavailable.`);
            }
            const rawOpts = Array.isArray(prod.saleOptions)
              ? (prod.saleOptions as Array<Record<string, unknown>>)
              : [];
            const rawOpt = rawOpts.find(
              (o) => o.id === line.saleOptionId && o.isActive !== false && o.active !== false
            );
            if (!rawOpt) {
              throw new Error(`Selected pack size for ${prodName} is no longer active.`);
            }
            const opt: SaleOption = {
              id: String(rawOpt.id || ""),
              optionName: String(rawOpt.optionName || ""),
              unitCode: String(rawOpt.unitCode || "kg"),
              baseUnitConversion: Number(rawOpt.baseUnitConversion || 1),
              quantityStep: Number(rawOpt.quantityStep || 1),
              minimumSaleQty: Number(rawOpt.minimumSaleQty || 1),
              maximumSaleQty: Number(rawOpt.maximumSaleQty || 25),
              regularPricePaise: Number(rawOpt.regularPricePaise || 0),
              sellingPricePaise: Number(rawOpt.sellingPricePaise || 0),
              promoPricePaise: Number(rawOpt.promoPricePaise || 0),
              promoStartMs: Number(rawOpt.promoStartMs || 0),
              promoEndMs: Number(rawOpt.promoEndMs || 0),
              isDefault: Boolean(rawOpt.isDefault ?? rawOpt.defaultOption),
              isActive: true,
            };

            const unitPrice = effectiveOptionPricePaise(opt, nowMs);
            if (unitPrice <= 0) throw new Error(`Price unavailable for ${prodName}.`);

            const baseRequired = Number((line.quantity * opt.baseUnitConversion).toFixed(4));
            const trackInv = stockSource.trackInventory !== false;
            const allowBack = Boolean(stockSource.allowBackorder);
            const curAvail = Number(stockSource.availableQuantity || 0);
            const onHand = Number(stockSource.onHandQuantity || 0);
            const curReserved = Number(stockSource.reservedQuantity || 0);
            if (trackInv && !allowBack && baseRequired > curAvail + 1e-6) {
              throw new Error(
                `Insufficient stock for ${prodName} (${curAvail} ${String(prod.baseStockUnit || "kg")} left).`
              );
            }

            const lineTotal = Math.round(unitPrice * line.quantity);
            recomputedSubtotal += lineTotal;
            const newReserved = Number((curReserved + baseRequired).toFixed(4));
            const rawAvail = Number((onHand - newReserved).toFixed(4));
            const newAvail = allowBack ? rawAvail : Math.max(0, rawAvail);

            stockUpdates.push({
              pubRef: doc(bizRef, "publicCatalog", snap.id),
              masterRef: masterProd ? doc(bizRef, "products", snap.id) : null,
              newReserved,
              newAvail,
              pubNextVersion: Number(prod.version || 1) + 1,
              masterNextVersion: Number(masterProd?.version || 1) + 1,
            });

            const itemId = `oi_${generateUuidShort(12)}`;
            orderItemsPayload.push({
              id: itemId,
              businessId,
              orderId,
              productId: snap.id,
              sku: String(prod.sku || ""),
              saleOptionId: opt.id,
              optionName: opt.optionName,
              unitCode: opt.unitCode,
              baseUnitConversion: opt.baseUnitConversion,
              nameEn: String(prod.nameEn || ""),
              nameGu: String(prod.nameGu || ""),
              nameHi: String(prod.nameHi || ""),
              imageDataUri: String(prod.primaryImageDataUri || ""),
              unitPricePaiseSnapshot: unitPrice,
              quantityRequested: line.quantity,
              quantityPicked: 0,
              baseStockReserved: baseRequired,
              lineTotalPaise: lineTotal,
              adjustedLineTotalPaise: lineTotal,
              pickingStatus: "NOT_STARTED",
              staffNote: "",
              substitutedWithProductId: "",
              substitutedWithName: "",
            });

            reservationItemsPayload.push({
              orderItemId: itemId,
              productId: snap.id,
              sku: String(prod.sku || ""),
              productName: prodName,
              unitCode: String(prod.baseStockUnit || "kg"),
              baseStockReserved: baseRequired,
            });
          }

          if (liveAi.minimumCartValuePaise > 0 && recomputedSubtotal < liveAi.minimumCartValuePaise) {
            throw new Error(
              `Minimum cart value is ₹${Math.round(liveAi.minimumCartValuePaise / 100)}. Please add more items.`
            );
          }

          if (
            params.fulfilmentType === "DELIVERY" &&
            liveZone &&
            liveZone.minOrderPaise > 0 &&
            recomputedSubtotal < liveZone.minOrderPaise
          ) {
            throw new Error(
              `Minimum order for ${liveZone.zoneName} delivery is ₹${Math.round(
                liveZone.minOrderPaise / 100
              )}.`
            );
          }

          const normalizedCode = params.appliedPromoCode.trim().toUpperCase();
          const activeOffers = Array.isArray(liveAi.offers) ? liveAi.offers : [];
          const matchedOffer = normalizedCode
            ? activeOffers.find(
                (o) => o.active && String(o.promoCode || "").toUpperCase() === normalizedCode
              )
            : null;
          const discountPaise = Math.round(computeOfferDiscountPaise(matchedOffer, recomputedSubtotal));

          const deliveryFeePaise =
            params.fulfilmentType === "DELIVERY" && liveOrderSettings.deliveryEnabled && liveZone
              ? liveZone.freeDeliveryThresholdPaise > 0 &&
                recomputedSubtotal >= liveZone.freeDeliveryThresholdPaise
                ? 0
                : Math.round(Math.max(0, liveZone.deliveryFeePaise))
              : 0;

          const taxPaise =
            liveOrderSettings.gstTaxEnabled && liveOrderSettings.gstPercentBps > 0
              ? Math.floor(
                  ((Math.max(0, recomputedSubtotal - discountPaise) + deliveryFeePaise) *
                    liveOrderSettings.gstPercentBps) /
                    10000
                )
              : 0;

          const grandTotal = Math.max(
            100,
            Math.round(recomputedSubtotal - discountPaise + deliveryFeePaise + taxPaise)
          );
          const nextSeq = Number(counterSnap.data()?.lastSequence || 0) + 1;
          const orderNumber = formatOrderNumber(year, nextSeq);

          // All writes after all reads
          tx.set(counterRef, {
            businessId,
            year,
            lastSequence: nextSeq,
            updatedAt: serverTimestamp(),
          });

          if (slotSnap && slotRef) {
            const slotData = slotSnap.data() as FulfilmentSlot;
            tx.update(slotRef, {
              reservedOrders: slotData.reservedOrders + 1,
              updatedAt: serverTimestamp(),
            });
          }

          stockUpdates.forEach((su) => {
            if (su.masterRef) {
              tx.update(su.masterRef, {
                reservedQuantity: su.newReserved,
                availableQuantity: su.newAvail,
                version: su.masterNextVersion,
                updatedBy: webUid,
                updatedAt: serverTimestamp(),
              });
            }
            tx.update(su.pubRef, {
              reservedQuantity: su.newReserved,
              availableQuantity: su.newAvail,
              version: su.pubNextVersion,
              updatedBy: webUid,
              updatedAt: serverTimestamp(),
            });
          });

          const existingCust = customerSnap.exists() ? customerSnap.data() : null;
          const prevAddresses = Array.isArray(existingCust?.savedAddresses)
            ? (existingCust.savedAddresses as string[])
            : [];
          const cleanAddr = params.deliveryAddress.trim();
          const mergedAddresses = Array.from(
            new Set([...prevAddresses, ...(cleanAddr ? [cleanAddr] : [])])
          ).slice(0, 10);

          tx.set(customerRef, {
            businessId,
            userId: webUid,
            fullName: params.customerName.trim().slice(0, 100),
            mobile: cleanMobile,
            email: params.customerEmail.trim().slice(0, 150),
            savedAddresses: mergedAddresses,
            defaultAddress: cleanAddr || String(existingCust?.defaultAddress || ""),
            totalOrders: Number(existingCust?.totalOrders || 0) + 1,
            verifiedOrdersCount: Number(existingCust?.verifiedOrdersCount || 0),
            lifetimeVerifiedSpendPaise: Number(existingCust?.lifetimeVerifiedSpendPaise || 0),
            notes: String(existingCust?.notes || ""),
            lastOrderAt: serverTimestamp(),
            createdAt: existingCust?.createdAt || serverTimestamp(),
            updatedAt: serverTimestamp(),
          });

          const orderRef = doc(bizRef, "orders", orderId);
          const orderPayload: OrderRecord = {
            id: orderId,
            businessId,
            orderNumber,
            customerId: customerDocId,
            customerUserId: webUid,
            customerName: params.customerName.trim().slice(0, 100),
            customerMobile: cleanMobile,
            customerEmail: params.customerEmail.trim().slice(0, 150),
            deliveryAddress: cleanAddr.slice(0, 300),
            deliveryLandmark: params.deliveryLandmark.trim().slice(0, 120),
            deliveryZoneId: params.selectedZone?.id || "",
            deliveryZoneName: params.selectedZone?.zoneName || "",
            fulfilmentType: params.fulfilmentType,
            slotDateIso: params.selectedSlot?.dateIso || "",
            slotWindowLabel: params.selectedSlot?.windowLabel || "",
            orderStatus: "PENDING_PAYMENT",
            paymentStatus: "AWAITING_EVIDENCE",
            paymentIntentId: intentId,
            trackingLast4Pin: cleanMobile.slice(-4),
            subtotalPaise: recomputedSubtotal,
            deliveryFeePaise,
            discountPaise,
            appliedPromoCode: matchedOffer?.promoCode || "",
            taxPaise,
            grandTotalPaise: grandTotal,
            verifiedPaidPaise: 0,
            balanceDuePaise: grandTotal,
            currency: "INR",
            customerNotes: params.customerNotes.trim().slice(0, 300),
            hasPendingCustomerApproval: false,
            version: 1,
          };

          tx.set(orderRef, {
            ...orderPayload,
            idempotencyKey,
            slotId: params.selectedSlot?.id || "",
            verifiedTransactionRef: "",
            publicTrackingTokenHash: tokenHash,
            internalStaffNotes: "",
            assignedStaffId: "",
            assignedStaffName: "",
            deliveryAgentName: "",
            deliveryAgentMobile: "",
            inventoryCommitted: false,
            source: "VERCEL_WEBSITE",
            createdBy: webUid,
            updatedBy: webUid,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });

          orderItemsPayload.forEach((item) => {
            const { id: itemId, ...rest } = item;
            tx.set(doc(orderRef, "orderItems", String(itemId)), rest);
          });

          const expiresAtMs =
            nowMs + Math.min(Math.max(liveOrderSettings.reservationTimeoutMinutes, 5), 180) * 60_000;
          tx.set(doc(bizRef, "orderReservations", orderId), {
            businessId,
            orderId,
            orderNumber,
            status: "PAYMENT_PENDING",
            expiresAtMs,
            items: reservationItemsPayload,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });

          const intentPayload: PaymentIntent = {
            id: intentId,
            businessId,
            orderId,
            orderReference: orderNumber,
            orderStatus: "PENDING_PAYMENT",
            customerUserId: webUid,
            expectedAmountPaise: grandTotal,
            merchantQrVersionId: paymentConfig.activeQrVersionId,
            expectedMerchantName: paymentConfig.merchantDisplayName,
            expectedMerchantVpa: paymentConfig.merchantVpa,
            status: "AWAITING_EVIDENCE",
            retryCount: 0,
            latestSubmissionId: "",
          };

          tx.set(doc(bizRef, "paymentIntents", intentId), {
            ...intentPayload,
            customerName: params.customerName.trim().slice(0, 100),
            customerMobileMasked: `XXXXXX${cleanMobile.slice(-4)}`,
            currency: "INR",
            orderCreatedAt: Timestamp.now(),
            expiresAt: Timestamp.fromMillis(expiresAtMs),
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          });

          tx.set(doc(orderRef, "orderEvents", `evt_${generateUuidShort(12)}`), {
            businessId,
            orderId,
            orderNumber,
            previousOrderStatus: "CART",
            newOrderStatus: "PENDING_PAYMENT",
            previousPaymentStatus: "NONE",
            newPaymentStatus: "AWAITING_EVIDENCE",
            action: "WEB_ORDER_CREATED_AND_STOCK_RESERVED",
            detail: `Website customer reserved ${orderItemsPayload.length} item(s). Awaiting UPI screenshot & merchant verification.`,
            actorUserId: webUid,
            actorName: params.customerName.trim().slice(0, 80),
            createdAt: serverTimestamp(),
          });

          tx.set(doc(bizRef, "carts", webUid), {
            businessId,
            customerUserId: webUid,
            preferredLanguage: lang,
            items: [],
            updatedAt: serverTimestamp(),
          });

          return { order: orderPayload, intent: intentPayload };
        });

        setLookedUpOrder(result.order);
        setLookedUpIntent(result.intent);
        return result;
      } finally {
        setMutating(false);
      }
    },
    [aiSettings, businessId, cartItems, lang, orderSettings, paymentConfig, webUid]
  );

  const submitPaymentEvidence = useCallback(
    async (params: {
      order: OrderRecord;
      intent: PaymentIntent;
      claimedPayerName: string;
      claimedUtrReference: string;
      claimedAmountPaise: number;
      file: File;
    }) => {
      setMutating(true);
      try {
        const processed = await compressAndHashEvidenceFile(params.file);
        const submissionId = `sub_${generateUuidShort(14)}`;
        const bizRef = doc(db, "businesses", businessId);
        const orderRef = doc(bizRef, "orders", params.order.id);
        const batch = writeBatch(db);

        batch.set(doc(bizRef, "paymentSubmissions", submissionId), {
          businessId,
          paymentIntentId: params.intent.id,
          orderReference: params.order.orderNumber,
          customerUserId: params.order.customerUserId || webUid,
          customerNameSnapshot: params.order.customerName,
          claimedPayerName:
            params.claimedPayerName.trim().slice(0, 80) || params.order.customerName,
          claimedTransactionReference:
            params.claimedUtrReference.trim().slice(0, 64) || "UNPROVIDED",
          claimedAmountPaise: Math.max(0, Math.round(params.claimedAmountPaise)),
          expectedAmountPaise: Math.max(
            100,
            Math.round(params.intent.expectedAmountPaise || params.order.grandTotalPaise)
          ),
          expectedMerchantName: params.intent.expectedMerchantName,
          expectedMerchantVpa: params.intent.expectedMerchantVpa,
          originalFilename: processed.filename.slice(0, 160),
          fileFormat: "image/jpeg",
          fileSizeBytes: processed.sizeBytes,
          imageWidth: processed.width,
          imageHeight: processed.height,
          originalEvidenceDataUri: processed.dataUri,
          screenshotSha256: processed.sha256,
          screenshotPerceptualHash: processed.perceptualHash,
          exifTimestamp: "",
          exifSoftware: "WebBrowserUpload",
          exifDevice: "CustomerWebsite",
          reportedPaymentAt: serverTimestamp(),
          serverReceivedAt: serverTimestamp(),
          orderCreatedAt: params.order.createdAt || serverTimestamp(),
          submissionStatus: "EVIDENCE_SUBMITTED",
          riskLevel: "MEDIUM",
          freshnessBucket: "MISSING_TIMESTAMP",
          duplicateStatus: "REFERENCE_NOT_EXTRACTED",
          firstApprovedByUserId: "",
          firstApprovedAt: null,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });

        batch.update(doc(bizRef, "paymentIntents", params.intent.id), {
          status: "EVIDENCE_SUBMITTED",
          orderStatus: "PAYMENT_REVIEW",
          latestSubmissionId: submissionId,
          retryCount: (params.intent.retryCount || 0) + 1,
          updatedAt: serverTimestamp(),
        });

        batch.update(orderRef, {
          paymentStatus: "PAYMENT_REVIEW",
          orderStatus: "PAYMENT_REVIEW",
          version: (params.order.version || 1) + 1,
          updatedBy: webUid,
          updatedAt: serverTimestamp(),
        });

        batch.update(doc(bizRef, "orderReservations", params.order.id), {
          status: "PAYMENT_REVIEW",
          updatedAt: serverTimestamp(),
        });

        batch.set(doc(orderRef, "orderEvents", `evt_${generateUuidShort(12)}`), {
          businessId,
          orderId: params.order.id,
          orderNumber: params.order.orderNumber,
          previousOrderStatus: params.order.orderStatus,
          newOrderStatus: "PAYMENT_REVIEW",
          previousPaymentStatus: params.order.paymentStatus,
          newPaymentStatus: "PAYMENT_REVIEW",
          action: "CUSTOMER_WEB_UPI_EVIDENCE_UPLOADED",
          detail: `Website customer uploaded payment proof (UTR: ${
            params.claimedUtrReference.trim() || "Pending OCR"
          }). Merchant verification pending.`,
          actorUserId: webUid,
          actorName: params.order.customerName.slice(0, 80),
          createdAt: serverTimestamp(),
        });

        batch.set(doc(bizRef, "paymentNotifications", `notif_${generateUuidShort(12)}`), {
          businessId,
          submissionId,
          notificationType: "NEW_SUBMISSION",
          title: `Website Payment Proof: ${params.order.orderNumber}`,
          message: `${params.order.customerName} submitted ₹${Math.round(
            params.claimedAmountPaise / 100
          )} evidence from bajrangvegetablestore.vercel.app.`,
          severity: "MEDIUM",
          read: false,
          createdAt: serverTimestamp(),
        });

        await batch.commit();
        return submissionId;
      } finally {
        setMutating(false);
      }
    },
    [businessId, webUid]
  );

  const lookupOrderByNumberAndPin = useCallback(
    async (orderNumberInput: string, last4PinInput: string) => {
      const normalizedNumber = orderNumberInput.trim().toUpperCase();
      const pin = last4PinInput.replace(/\D/g, "").slice(-4);
      if (!normalizedNumber || pin.length !== 4) {
        throw new Error("Enter your full Order Number (e.g. BV-2026-000001) and 4-digit mobile PIN.");
      }
      const bizRef = doc(db, "businesses", businessId);
      const snap = await getDocs(
        query(collection(bizRef, "orders"), where("orderNumber", "==", normalizedNumber))
      );
      if (snap.empty) {
        throw new Error(`No order found with number ${normalizedNumber}.`);
      }
      const docSnap = snap.docs[0];
      const ord = { id: docSnap.id, ...docSnap.data() } as OrderRecord;
      const actualPin = (ord.trackingLast4Pin || ord.customerMobile.slice(-4)).slice(-4);
      if (actualPin !== pin) {
        throw new Error("Mobile PIN does not match this order.");
      }
      setLookedUpOrder(ord);
      if (ord.paymentIntentId) {
        const piSnap = await getDoc(doc(bizRef, "paymentIntents", ord.paymentIntentId));
        if (piSnap.exists()) {
          setLookedUpIntent({ id: piSnap.id, ...piSnap.data() } as PaymentIntent);
        }
      }
      return ord;
    },
    [businessId]
  );

  const respondToOrderConsent = useCallback(
    async (
      order: OrderRecord,
      kind: "SUBSTITUTION" | "ADJUSTMENT",
      recordId: string,
      approved: boolean
    ) => {
      setMutating(true);
      try {
        const bizRef = doc(db, "businesses", businessId);
        const orderRef = doc(bizRef, "orders", order.id);
        const subCol = kind === "SUBSTITUTION" ? "orderSubstitutions" : "orderAdjustments";

        const [subsSnap, adjsSnap] = await Promise.all([
          getDocs(collection(orderRef, "orderSubstitutions")),
          getDocs(collection(orderRef, "orderAdjustments")),
        ]);
        const otherPending =
          subsSnap.docs.some(
            (d) =>
              !(kind === "SUBSTITUTION" && d.id === recordId) &&
              d.data().customerApprovalStatus === "PENDING"
          ) ||
          adjsSnap.docs.some(
            (d) =>
              !(kind === "ADJUSTMENT" && d.id === recordId) &&
              d.data().customerApprovalStatus === "PENDING"
          );

        const batch = writeBatch(db);
        batch.update(doc(orderRef, subCol, recordId), {
          customerApprovalStatus: approved ? "APPROVED" : "REJECTED",
          respondedAt: serverTimestamp(),
        });
        batch.update(orderRef, {
          hasPendingCustomerApproval: otherPending,
          version: (order.version || 1) + 1,
          updatedBy: webUid,
          updatedAt: serverTimestamp(),
        });
        batch.set(doc(orderRef, "orderEvents", `evt_${generateUuidShort(12)}`), {
          businessId,
          orderId: order.id,
          orderNumber: order.orderNumber,
          previousOrderStatus: order.orderStatus,
          newOrderStatus: order.orderStatus,
          previousPaymentStatus: order.paymentStatus,
          newPaymentStatus: order.paymentStatus,
          action: approved ? "CUSTOMER_WEB_APPROVED_CHANGE" : "CUSTOMER_WEB_REJECTED_CHANGE",
          detail: `Customer ${approved ? "approved" : "declined"} ${kind.toLowerCase()} on website.`,
          actorUserId: webUid,
          actorName: order.customerName.slice(0, 80),
          createdAt: serverTimestamp(),
        });
        await batch.commit();
      } finally {
        setMutating(false);
      }
    },
    [businessId, webUid]
  );

  return {
    webUid,
    businessId,
    loading,
    error,
    mutating,
    storeDirectory,
    categories,
    products,
    aiSettings,
    orderSettings,
    deliveryZones,
    fulfilmentSlots,
    paymentConfig,
    cartItems,
    lang,
    setLang,
    myOrders,
    myPaymentIntents,
    lookedUpOrder,
    lookedUpIntent,
    setLookedUpOrder,
    setItemQuantity,
    clearCart,
    placeOrder,
    submitPaymentEvidence,
    lookupOrderByNumberAndPin,
    respondToOrderConsent,
  };
}

export function useOrderDetailStreams(businessId: string, orderId: string | null) {
  const [events, setEvents] = useState<OrderEventRecord[]>([]);
  const [substitutions, setSubstitutions] = useState<OrderSubstitutionRecord[]>([]);
  const [adjustments, setAdjustments] = useState<OrderAdjustmentRecord[]>([]);
  const [liveOrder, setLiveOrder] = useState<OrderRecord | null>(null);
  const [liveIntent, setLiveIntent] = useState<PaymentIntent | null>(null);

  useEffect(() => {
    if (!businessId || !orderId) {
      setEvents([]);
      setSubstitutions([]);
      setAdjustments([]);
      setLiveOrder(null);
      setLiveIntent(null);
      return;
    }

    const orderRef = doc(db, "businesses", businessId, "orders", orderId);
    let unsubPi: (() => void) | null = null;

    const unsubOrder = onSnapshot(orderRef, (snap) => {
      if (!snap.exists()) return;
      const ord = { id: snap.id, ...snap.data() } as OrderRecord;
      setLiveOrder(ord);
      if (ord.paymentIntentId && !unsubPi) {
        unsubPi = onSnapshot(
          doc(db, "businesses", businessId, "paymentIntents", ord.paymentIntentId),
          (piSnap) => {
            if (piSnap.exists()) {
              setLiveIntent({ id: piSnap.id, ...piSnap.data() } as PaymentIntent);
            }
          }
        );
      }
    });

    const unsubEvents = onSnapshot(collection(orderRef, "orderEvents"), (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() } as OrderEventRecord));
      list.sort((a, b) => (b.createdAt?.seconds || 0) - (a.createdAt?.seconds || 0));
      setEvents(list);
    });

    const unsubSubs = onSnapshot(collection(orderRef, "orderSubstitutions"), (snap) => {
      setSubstitutions(
        snap.docs.map((d) => ({ id: d.id, ...d.data() } as OrderSubstitutionRecord))
      );
    });

    const unsubAdjs = onSnapshot(collection(orderRef, "orderAdjustments"), (snap) => {
      setAdjustments(
        snap.docs.map((d) => ({ id: d.id, ...d.data() } as OrderAdjustmentRecord))
      );
    });

    return () => {
      unsubOrder();
      unsubEvents();
      unsubSubs();
      unsubAdjs();
      if (unsubPi) unsubPi();
    };
  }, [businessId, orderId]);

  return { liveOrder, liveIntent, events, substitutions, adjustments };
}
