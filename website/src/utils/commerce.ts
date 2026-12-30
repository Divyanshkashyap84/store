import {
  AiAndStorefrontSettings,
  CatalogProduct,
  ProductCategory,
  SaleOption,
  StorefrontLanguage,
  WebsiteOffer,
} from "../types";

export const DEFAULT_AI_SETTINGS: AiAndStorefrontSettings = {
  businessId: "",
  websiteEnabled: true,
  websiteUrl: "https://bajrangvegetablestore.vercel.app",
  maintenanceMessageGu:
    "હાલ ઓર્ડર લેવાનું થોડા સમય માટે બંધ છે. ટૂંક સમયમાં ફરી શરૂ થશે.",
  maintenanceMessageEn:
    "Storefront orders are briefly paused by BAJRANG VEGETABLE. Please check back shortly.",
  minimumCartValuePaise: 0,
  showInventoryOnWebsite: true,
  showExactStockCountOnWebsite: true,
  showLowStockBadgeOnWebsite: true,
  showOutOfStockProductsOnStorefront: true,
  outOfStockLabelGu: "હાલ ઉપલબ્ધ નથી",
  outOfStockLabelHi: "स्टॉक में नहीं",
  outOfStockLabelEn: "Currently Out of Stock",
  enableCategoryFilter: true,
  enableSearchBar: true,
  enableProductTypeFilter: true,
  enablePriceSort: true,
  offers: [],
  heroBannerHeadlineGu: "તાજા અને શુદ્ધ શાકભાજી તથા ફળો — સીધા ઘરે",
  heroBannerHeadlineEn: "Fresh Daily Vegetables & Seasonal Fruits",
  heroBannerSubtextGu: "વસ્ત્રાલ, અમદાવાદ • ગુણવત્તાની સંપૂર્ણ ખાતરી • સત્તાવાર UPI QR ચુકવણી",
  heroBannerSubtextEn: "Vastral, Ahmedabad • Verified Fresh Produce • Official Merchant UPI QR",
};

export function formatPaiseToInr(paise: number): string {
  const safe = Number.isFinite(paise) ? paise : 0;
  const rupees = safe / 100;
  return new Intl.NumberFormat("en-IN", {
    style: "currency",
    currency: "INR",
    minimumFractionDigits: rupees % 1 === 0 ? 0 : 2,
    maximumFractionDigits: 2,
  }).format(rupees);
}

export function localizedProductName(
  product: Pick<CatalogProduct, "nameEn" | "nameGu" | "nameHi" | "canonicalName">,
  lang: StorefrontLanguage
): { primary: string; secondary: string } {
  if (lang === "gu") {
    const primary = product.nameGu || product.nameEn || product.canonicalName;
    const secondary = product.nameEn && product.nameEn !== primary ? product.nameEn : "";
    return { primary, secondary };
  }
  if (lang === "hi") {
    const primary = product.nameHi || product.nameEn || product.canonicalName;
    const secondary =
      product.nameGu && product.nameGu !== primary
        ? `${product.nameGu}${product.nameEn ? ` • ${product.nameEn}` : ""}`
        : product.nameEn || "";
    return { primary, secondary };
  }
  const primary = product.nameEn || product.nameGu || product.canonicalName;
  const secondary = product.nameGu && product.nameGu !== primary ? product.nameGu : "";
  return { primary, secondary };
}

export function localizedCategoryName(
  cat: Pick<ProductCategory, "nameEn" | "nameGu" | "nameHi">,
  lang: StorefrontLanguage
): string {
  if (lang === "gu") return cat.nameGu || cat.nameEn;
  if (lang === "hi") return cat.nameHi || cat.nameEn;
  return cat.nameEn || cat.nameGu;
}

export function localizedOfferTitle(offer: WebsiteOffer, lang: StorefrontLanguage): string {
  if (lang === "gu") return offer.titleGu || offer.titleEn;
  if (lang === "hi") return offer.titleHi || offer.titleEn;
  return offer.titleEn || offer.titleGu;
}

export function effectiveOptionPricePaise(
  opt: SaleOption,
  nowMs: number = Date.now()
): number {
  const hasActivePromo =
    opt.promoPricePaise > 0 &&
    opt.promoPricePaise < opt.sellingPricePaise &&
    (opt.promoStartMs === 0 || nowMs >= opt.promoStartMs) &&
    (opt.promoEndMs === 0 || nowMs <= opt.promoEndMs);
  if (hasActivePromo) return opt.promoPricePaise;
  if (opt.sellingPricePaise > 0) return opt.sellingPricePaise;
  return opt.regularPricePaise > 0 ? opt.regularPricePaise : 0;
}

export function computeOfferDiscountPaise(
  offer: WebsiteOffer | null | undefined,
  subtotalPaise: number
): number {
  if (!offer || !offer.active || subtotalPaise <= 0) return 0;
  if (offer.minCartPaise > 0 && subtotalPaise < offer.minCartPaise) return 0;

  let raw = 0;
  if (offer.discountType === "PERCENT") {
    const pct = Math.min(Math.max(offer.discountValue, 0), 90);
    raw = Math.round((subtotalPaise * pct) / 100);
  } else if (offer.discountType === "FLAT_PAISE") {
    raw = Math.max(offer.discountValue, 0);
  }
  const capped =
    offer.maxDiscountPaise > 0 ? Math.min(raw, offer.maxDiscountPaise) : raw;
  return Math.min(capped, Math.max(subtotalPaise - 100, 0));
}

export function formatOrderNumber(year: number, sequence: number): string {
  return `BV-${year}-${String(sequence).padStart(6, "0")}`;
}

export function buildUpiIntentUri(params: {
  vpa: string;
  merchantName: string;
  amountPaise: number;
  orderNumber: string;
}): string {
  const am = (params.amountPaise / 100).toFixed(2);
  const qs = new URLSearchParams({
    pa: params.vpa,
    pn: params.merchantName,
    tr: params.orderNumber,
    tn: `Order ${params.orderNumber} BAJRANG VEGETABLE`,
    am,
    cu: "INR",
  });
  return `upi://pay?${qs.toString()}`;
}

export async function sha256HexString(input: string): Promise<string> {
  const bytes = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export async function sha256HexBytes(bytes: ArrayBuffer): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", bytes);
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export function generateUuidShort(len: number): string {
  if (typeof crypto !== "undefined" && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID().replace(/-/g, "").slice(0, len);
  }
  return (Math.random().toString(36).slice(2) + Date.now().toString(36)).slice(0, len);
}

export async function compressAndHashEvidenceFile(file: File): Promise<{
  dataUri: string;
  sizeBytes: number;
  width: number;
  height: number;
  sha256: string;
  perceptualHash: string;
  filename: string;
}> {
  const imgUrl = URL.createObjectURL(file);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error("Could not read selected image file."));
      el.src = imgUrl;
    });

    const maxDim = 1080;
    const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
    const width = Math.max(1, Math.round(img.width * scale));
    const height = Math.max(1, Math.round(img.height * scale));

    const canvas = document.createElement("canvas");
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext("2d");
    if (!ctx) throw new Error("Canvas image processing unavailable.");
    ctx.drawImage(img, 0, 0, width, height);

    // 9x8 grayscale perceptual dHash matching Android's 64-bit dHash concept
    const dCanvas = document.createElement("canvas");
    dCanvas.width = 9;
    dCanvas.height = 8;
    const dCtx = dCanvas.getContext("2d")!;
    dCtx.drawImage(canvas, 0, 0, 9, 8);
    const dData = dCtx.getImageData(0, 0, 9, 8).data;
    let dHashHex = "";
    let currentByte = 0;
    let bitIdx = 0;
    for (let y = 0; y < 8; y++) {
      for (let x = 0; x < 8; x++) {
        const i1 = (y * 9 + x) * 4;
        const i2 = (y * 9 + x + 1) * 4;
        const l1 = 0.299 * dData[i1] + 0.587 * dData[i1 + 1] + 0.114 * dData[i1 + 2];
        const l2 = 0.299 * dData[i2] + 0.587 * dData[i2 + 1] + 0.114 * dData[i2 + 2];
        currentByte = (currentByte << 1) | (l1 > l2 ? 1 : 0);
        bitIdx++;
        if (bitIdx === 4) {
          dHashHex += currentByte.toString(16);
          currentByte = 0;
          bitIdx = 0;
        }
      }
    }

    let quality = 0.84;
    let blob: Blob | null = null;
    while (quality >= 0.32) {
      blob = await new Promise<Blob | null>((res) =>
        canvas.toBlob((b) => res(b), "image/jpeg", quality)
      );
      if (blob && blob.size <= 235_000) break;
      quality -= 0.12;
    }
    if (!blob || blob.size > 260_000) {
      throw new Error("Screenshot exceeds 260 KB limit even after compression. Try a cropped screenshot.");
    }

    const arrayBuf = await blob.arrayBuffer();
    const sha256 = await sha256HexBytes(arrayBuf);
    const dataUri = await new Promise<string>((resolve, reject) => {
      const reader = new FileReader();
      reader.onload = () => resolve(String(reader.result));
      reader.onerror = () => reject(new Error("Failed to encode image."));
      reader.readAsDataURL(blob!);
    });

    return {
      dataUri,
      sizeBytes: blob.size,
      width,
      height,
      sha256,
      perceptualHash: dHashHex.padStart(16, "0"),
      filename: file.name || "upi_screenshot.jpg",
    };
  } finally {
    URL.revokeObjectURL(imgUrl);
  }
}
