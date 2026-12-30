import React, { useMemo, useState } from "react";
import { Minus, Plus, ShoppingCart } from "lucide-react";
import {
  AiAndStorefrontSettings,
  CartItem,
  CatalogProduct,
  StorefrontLanguage,
} from "../types";
import {
  effectiveOptionPricePaise,
  formatPaiseToInr,
  localizedProductName,
} from "../utils/commerce";

interface Props {
  product: CatalogProduct;
  lang: StorefrontLanguage;
  settings: AiAndStorefrontSettings;
  cartItems: CartItem[];
  onSetQuantity: (product: CatalogProduct, optionId: string, nextQty: number) => void;
}

export const ProductCard: React.FC<Props> = ({
  product,
  lang,
  settings,
  cartItems,
  onSetQuantity,
}) => {
  const activeOptions = useMemo(
    () => product.saleOptions.filter((o) => o.isActive && effectiveOptionPricePaise(o) > 0),
    [product.saleOptions]
  );

  const [selectedOptId, setSelectedOptId] = useState<string>(
    () => activeOptions.find((o) => o.isDefault)?.id || activeOptions[0]?.id || ""
  );
  const [imgFailed, setImgFailed] = useState(false);

  const selectedOpt =
    activeOptions.find((o) => o.id === selectedOptId) || activeOptions[0] || null;

  const { primary, secondary } = localizedProductName(product, lang);
  const effectivePrice = selectedOpt
    ? effectiveOptionPricePaise(selectedOpt)
    : product.minSellingPricePaise;
  const regularPrice = selectedOpt?.regularPricePaise || 0;
  const hasDiscount = regularPrice > effectivePrice && effectivePrice > 0;

  const outOfStock =
    product.trackInventory && !product.allowBackorder && product.availableQuantity <= 0;
  const lowStock =
    !outOfStock &&
    product.trackInventory &&
    product.availableQuantity <= product.lowStockThreshold;

  const inCartLine = selectedOpt
    ? cartItems.find(
        (c) => c.productId === product.id && c.saleOptionId === selectedOpt.id
      )
    : undefined;
  const inCartQty = inCartLine?.quantity || 0;
  const step = Math.max(0.25, selectedOpt?.quantityStep || 1);

  const maxOrderablePacks = useMemo(() => {
    if (!selectedOpt) return 0;
    const maxOpt = selectedOpt.maximumSaleQty > 0 ? selectedOpt.maximumSaleQty : 20;
    if (!product.trackInventory || product.allowBackorder || selectedOpt.baseUnitConversion <= 0) {
      return Math.floor(maxOpt);
    }
    return Math.max(
      0,
      Math.floor(Math.min(maxOpt, product.availableQuantity / selectedOpt.baseUnitConversion))
    );
  }, [selectedOpt, product]);

  const packOutOfStock = outOfStock || maxOrderablePacks <= 0;
  const atMaxPackLimit = inCartQty >= maxOrderablePacks && maxOrderablePacks > 0;

  const oosLabel =
    lang === "gu"
      ? settings.outOfStockLabelGu
      : lang === "hi"
      ? settings.outOfStockLabelHi
      : settings.outOfStockLabelEn;

  const fallbackImg = useMemo(() => {
    const skuMatch = /^BV-(\d{4})$/i.exec(product.sku || "");
    if (skuMatch) return `/produce/bv-${skuMatch[1]}.jpg`;
    return "";
  }, [product.sku]);

  const imgSrc = product.primaryImageDataUri || fallbackImg;

  return (
    <article className={`product-card ${packOutOfStock ? "is-oos" : ""}`}>
      <div className="product-media">
        {imgSrc && !imgFailed ? (
          <img
            src={imgSrc}
            alt={primary}
            loading="lazy"
            onError={() => setImgFailed(true)}
          />
        ) : (
          <div className="media-fallback">{primary.slice(0, 2).toUpperCase()}</div>
        )}

        <span className="sku-pill">#{product.sortOrder || product.sku}</span>
        {product.isFeatured && (
          <span className="tag-featured">
            {lang === "gu" ? "લોકપ્રિય" : lang === "hi" ? "लोकप्रिय" : "Fresh Pick"}
          </span>
        )}
        {hasDiscount && (
          <span className="tag-save">
            {Math.round(((regularPrice - effectivePrice) / regularPrice) * 100)}% OFF
          </span>
        )}
      </div>

      <div className="product-body">
        <div className="product-titles">
          <h3>{primary}</h3>
          {secondary && <span className="secondary-name">{secondary}</span>}
        </div>

        {/* Admin-controlled Inventory Display */}
        {settings.showInventoryOnWebsite && (
          <div className="stock-row">
            {outOfStock ? (
              <span className="stock-pill oos">{oosLabel || "Out of Stock"}</span>
            ) : lowStock && settings.showLowStockBadgeOnWebsite ? (
              <span className="stock-pill low">
                {lang === "gu" ? "ઓછો સ્ટોક" : lang === "hi" ? "कम स्टॉक" : "Low Stock"}
                {settings.showExactStockCountOnWebsite
                  ? ` • ${product.availableQuantity} ${product.baseStockUnit}`
                  : ""}
              </span>
            ) : (
              <span className="stock-pill in">
                {lang === "gu"
                  ? "તાજો સ્ટોક"
                  : lang === "hi"
                  ? "ताज़ा स्टॉक"
                  : "Fresh In Stock"}
                {settings.showExactStockCountOnWebsite && product.trackInventory
                  ? ` • ${product.availableQuantity} ${product.baseStockUnit}`
                  : ""}
              </span>
            )}
          </div>
        )}

        {/* Sale pack selector */}
        {activeOptions.length > 0 && (
          <div className="pack-row" role="group" aria-label={`Pack sizes for ${primary}`}>
            {activeOptions.map((opt) => (
              <button
                key={opt.id}
                type="button"
                className={`pack-chip ${selectedOpt?.id === opt.id ? "pack-active" : ""}`}
                onClick={() => setSelectedOptId(opt.id)}
              >
                {opt.optionName}
              </button>
            ))}
          </div>
        )}

        <div className="product-foot">
          <div className="price-stack">
            <strong className="price-now">
              {effectivePrice > 0 ? formatPaiseToInr(effectivePrice) : "—"}
            </strong>
            {hasDiscount && (
              <span className="price-mrp">{formatPaiseToInr(regularPrice)}</span>
            )}
          </div>

          {inCartQty > 0 && selectedOpt ? (
            <div className="qty-stepper compact">
              <button
                type="button"
                onClick={() => onSetQuantity(product, selectedOpt.id, inCartQty - step)}
                aria-label={`Decrease ${primary}`}
              >
                <Minus size={14} />
              </button>
              <span>{inCartQty}</span>
              <button
                type="button"
                disabled={packOutOfStock || atMaxPackLimit}
                onClick={() => onSetQuantity(product, selectedOpt.id, inCartQty + step)}
                aria-label={`Increase ${primary}`}
              >
                <Plus size={14} />
              </button>
            </div>
          ) : (
            <button
              type="button"
              disabled={packOutOfStock || !selectedOpt || effectivePrice <= 0}
              onClick={() =>
                selectedOpt &&
                onSetQuantity(
                  product,
                  selectedOpt.id,
                  Math.max(selectedOpt.minimumSaleQty || step, step)
                )
              }
              className="btn-add"
            >
              <ShoppingCart size={15} />
              <span>
                {lang === "gu" ? "ઉમેરો" : lang === "hi" ? "जोड़ें" : "Add"}
              </span>
            </button>
          )}
        </div>
      </div>
    </article>
  );
};
