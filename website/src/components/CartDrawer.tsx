import React, { useEffect, useMemo, useState } from "react";
import {
  Minus,
  Plus,
  ShoppingBag,
  Tag,
  Trash2,
  X,
} from "lucide-react";
import {
  AiAndStorefrontSettings,
  CartItem,
  CatalogProduct,
  DeliveryZone,
  FulfilmentSlot,
  OrderRecord,
  OrderSettings,
  PaymentIntent,
  PublicPaymentConfigSnapshot,
  StorefrontLanguage,
} from "../types";
import {
  computeOfferDiscountPaise,
  effectiveOptionPricePaise,
  formatPaiseToInr,
  localizedProductName,
} from "../utils/commerce";
import { UpiPaymentPanel } from "./UpiPaymentPanel";

interface Props {
  open: boolean;
  onClose: () => void;
  lang: StorefrontLanguage;
  products: CatalogProduct[];
  cartItems: CartItem[];
  aiSettings: AiAndStorefrontSettings;
  orderSettings: OrderSettings;
  deliveryZones: DeliveryZone[];
  fulfilmentSlots: FulfilmentSlot[];
  paymentConfig: PublicPaymentConfigSnapshot | null;
  mutating: boolean;
  onSetQuantity: (product: CatalogProduct, optionId: string, nextQty: number) => void;
  onClearCart: () => void;
  onPlaceOrder: (params: {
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
  }) => Promise<{ order: OrderRecord; intent: PaymentIntent }>;
  onSubmitEvidence: (params: {
    order: OrderRecord;
    intent: PaymentIntent;
    claimedPayerName: string;
    claimedUtrReference: string;
    claimedAmountPaise: number;
    file: File;
  }) => Promise<string>;
  onOrderCompletedAndSubmitted: (orderId: string) => void;
  initialPromoCode?: string;
  promoApplySeq?: number;
}

export const CartDrawer: React.FC<Props> = ({
  open,
  onClose,
  lang,
  products,
  cartItems,
  aiSettings,
  orderSettings,
  deliveryZones,
  fulfilmentSlots,
  paymentConfig,
  mutating,
  onSetQuantity,
  onClearCart,
  onPlaceOrder,
  onSubmitEvidence,
  onOrderCompletedAndSubmitted,
  initialPromoCode = "",
  promoApplySeq = 0,
}) => {
  const [fulfilmentType, setFulfilmentType] = useState<"PICKUP" | "DELIVERY">(
    orderSettings.pickupEnabled ? "PICKUP" : "DELIVERY"
  );
  const [selectedZoneId, setSelectedZoneId] = useState<string>("");
  const [selectedSlotId, setSelectedSlotId] = useState<string>("");
  const [customerName, setCustomerName] = useState<string>("");
  const [customerMobile, setCustomerMobile] = useState<string>("");
  const [deliveryAddress, setDeliveryAddress] = useState<string>("");
  const [customerNotes, setCustomerNotes] = useState<string>("");
  const [promoInput, setPromoInput] = useState<string>(initialPromoCode);
  const [appliedPromoCode, setAppliedPromoCode] = useState<string>(initialPromoCode);
  const [checkoutErr, setCheckoutErr] = useState<string | null>(null);
  const [activePaymentOrder, setActivePaymentOrder] = useState<{
    order: OrderRecord;
    intent: PaymentIntent;
  } | null>(null);

  useEffect(() => {
    if (initialPromoCode && promoApplySeq > 0) {
      setPromoInput(initialPromoCode);
      setAppliedPromoCode(initialPromoCode);
    }
  }, [initialPromoCode, promoApplySeq]);

  useEffect(() => {
    if (!orderSettings.deliveryEnabled && fulfilmentType === "DELIVERY" && orderSettings.pickupEnabled) {
      setFulfilmentType("PICKUP");
    } else if (!orderSettings.pickupEnabled && fulfilmentType === "PICKUP" && orderSettings.deliveryEnabled) {
      setFulfilmentType("DELIVERY");
    }
  }, [orderSettings.deliveryEnabled, orderSettings.pickupEnabled, fulfilmentType]);

  useEffect(() => {
    if (deliveryZones.length > 0 && !deliveryZones.some((z) => z.id === selectedZoneId)) {
      setSelectedZoneId(deliveryZones[0].id);
    }
  }, [deliveryZones, selectedZoneId]);

  const matchingSlots = useMemo(
    () =>
      fulfilmentSlots.filter(
        (s) => s.fulfilmentType === fulfilmentType && s.maxOrders > s.reservedOrders
      ),
    [fulfilmentSlots, fulfilmentType]
  );

  useEffect(() => {
    if (
      matchingSlots.length > 0 &&
      !matchingSlots.some((s) => s.id === selectedSlotId)
    ) {
      setSelectedSlotId(matchingSlots[0].id);
    }
  }, [matchingSlots, selectedSlotId]);

  const resolvedLines = useMemo(() => {
    const prodMap = new Map(products.map((p) => [p.id, p]));
    return cartItems
      .map((item) => {
        const prod = prodMap.get(item.productId);
        if (!prod) return null;
        const opt = prod.saleOptions.find((o) => o.id === item.saleOptionId && o.isActive);
        if (!opt) return null;
        const unitPrice = effectiveOptionPricePaise(opt);
        const lineTotal = Math.round(unitPrice * item.quantity);
        return { item, prod, opt, unitPrice, lineTotal };
      })
      .filter((x): x is NonNullable<typeof x> => x !== null);
  }, [cartItems, products]);

  const subtotalPaise = useMemo(
    () => resolvedLines.reduce((acc, l) => acc + l.lineTotal, 0),
    [resolvedLines]
  );

  const selectedZone = useMemo(
    () => deliveryZones.find((z) => z.id === selectedZoneId) || null,
    [deliveryZones, selectedZoneId]
  );
  const selectedSlot = useMemo(
    () => matchingSlots.find((s) => s.id === selectedSlotId) || null,
    [matchingSlots, selectedSlotId]
  );

  const activeOffers = useMemo(
    () => aiSettings.offers.filter((o) => o.active && o.promoCode),
    [aiSettings.offers]
  );

  const matchedOffer = useMemo(() => {
    const code = appliedPromoCode.trim().toUpperCase();
    if (!code) return null;
    return activeOffers.find((o) => o.promoCode.toUpperCase() === code) || null;
  }, [activeOffers, appliedPromoCode]);

  const discountPaise = useMemo(
    () => computeOfferDiscountPaise(matchedOffer, subtotalPaise),
    [matchedOffer, subtotalPaise]
  );

  const deliveryFeePaise = useMemo(() => {
    if (fulfilmentType !== "DELIVERY" || !orderSettings.deliveryEnabled || !selectedZone) {
      return 0;
    }
    if (
      selectedZone.freeDeliveryThresholdPaise > 0 &&
      subtotalPaise >= selectedZone.freeDeliveryThresholdPaise
    ) {
      return 0;
    }
    return Math.max(0, selectedZone.deliveryFeePaise);
  }, [fulfilmentType, orderSettings.deliveryEnabled, selectedZone, subtotalPaise]);

  const taxPaise = useMemo(() => {
    if (!orderSettings.gstTaxEnabled || orderSettings.gstPercentBps <= 0) return 0;
    return Math.floor(
      ((Math.max(0, subtotalPaise - discountPaise) + deliveryFeePaise) *
        orderSettings.gstPercentBps) /
        10000
    );
  }, [orderSettings.gstTaxEnabled, orderSettings.gstPercentBps, subtotalPaise, discountPaise, deliveryFeePaise]);

  const grandTotalPaise = Math.max(
    subtotalPaise > 0 ? 100 : 0,
    subtotalPaise - discountPaise + deliveryFeePaise + taxPaise
  );

  const minCartPaise = aiSettings.minimumCartValuePaise || 0;
  const belowMinCart = minCartPaise > 0 && subtotalPaise < minCartPaise;
  const minCartRemaining = Math.max(0, minCartPaise - subtotalPaise);
  const minCartPct = minCartPaise > 0 ? Math.min(100, Math.round((subtotalPaise / minCartPaise) * 100)) : 100;

  const zoneMinOrderPaise =
    fulfilmentType === "DELIVERY" && selectedZone ? selectedZone.minOrderPaise || 0 : 0;
  const belowZoneMinOrder = zoneMinOrderPaise > 0 && subtotalPaise < zoneMinOrderPaise;
  const noFulfilmentEnabled = !orderSettings.pickupEnabled && !orderSettings.deliveryEnabled;

  if (!open) return null;

  const handleCheckoutSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setCheckoutErr(null);
    if (noFulfilmentEnabled) {
      setCheckoutErr("Store pickup and local delivery are both paused right now.");
      return;
    }
    if (belowMinCart) {
      setCheckoutErr(
        `Minimum cart value is ${formatPaiseToInr(minCartPaise)}. Add ${formatPaiseToInr(minCartRemaining)} more.`
      );
      return;
    }
    if (belowZoneMinOrder && selectedZone) {
      setCheckoutErr(
        `Minimum order for ${selectedZone.zoneName} delivery is ${formatPaiseToInr(zoneMinOrderPaise)}.`
      );
      return;
    }
    try {
      const placed = await onPlaceOrder({
        fulfilmentType,
        selectedZone,
        selectedSlot,
        customerName,
        customerMobile,
        customerEmail: "",
        deliveryAddress,
        deliveryLandmark: "",
        customerNotes,
        appliedPromoCode: matchedOffer?.promoCode || "",
      });
      setActivePaymentOrder(placed);
    } catch (err) {
      setCheckoutErr(err instanceof Error ? err.message : "Failed to place order.");
    }
  };

  return (
    <div className="drawer-backdrop" onClick={onClose}>
      <aside className="drawer-panel" onClick={(e) => e.stopPropagation()}>
        <div className="drawer-head">
          <div className="drawer-title">
            <ShoppingBag size={20} />
            <h2>
              {activePaymentOrder
                ? lang === "gu"
                  ? "UPI ચુકવણી"
                  : lang === "hi"
                  ? "UPI भुगतान"
                  : "Complete UPI Payment"
                : lang === "gu"
                ? `તમારું કાર્ટ (${resolvedLines.length})`
                : lang === "hi"
                ? `आपका कार्ट (${resolvedLines.length})`
                : `Your Cart (${resolvedLines.length})`}
            </h2>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close cart">
            <X size={20} />
          </button>
        </div>

        <div className="drawer-body">
          {activePaymentOrder ? (
            <UpiPaymentPanel
              order={activePaymentOrder.order}
              intent={activePaymentOrder.intent}
              paymentConfig={paymentConfig}
              lang={lang}
              mutating={mutating}
              onSubmitEvidence={onSubmitEvidence}
              onSuccess={() => {
                const oid = activePaymentOrder.order.id;
                setActivePaymentOrder(null);
                onClose();
                onOrderCompletedAndSubmitted(oid);
              }}
            />
          ) : resolvedLines.length === 0 ? (
            <div className="empty-state">
              <ShoppingBag size={40} className="muted-icon" />
              <p>
                {lang === "gu"
                  ? "તમારું કાર્ટ હાલ ખાલી છે. તાજા શાકભાજી અને ફળો ઉમેરો."
                  : lang === "hi"
                  ? "आपका कार्ट अभी खाली है। ताज़ी सब्ज़ियाँ और फल जोड़ें।"
                  : "Your basket is empty. Add fresh vegetables or fruits to get started."}
              </p>
              <button type="button" className="btn-primary" onClick={onClose}>
                {lang === "gu"
                  ? "ખરીદી ચાલુ રાખો"
                  : lang === "hi"
                  ? "सब्ज़ियाँ देखें"
                  : "Browse Produce"}
              </button>
            </div>
          ) : (
            <>
              {minCartPaise > 0 && (
                <div className={`min-cart-banner ${belowMinCart ? "warn" : "ok"}`}>
                  <div className="min-cart-row">
                    <span>
                      {belowMinCart
                        ? lang === "gu"
                          ? `ઓછામાં ઓછો ઓર્ડર: ${formatPaiseToInr(minCartPaise)} (${formatPaiseToInr(minCartRemaining)} વધુ ઉમેરો)`
                          : lang === "hi"
                          ? `न्यूनतम ऑर्डर ${formatPaiseToInr(minCartPaise)} के लिए ${formatPaiseToInr(minCartRemaining)} और जोड़ें`
                          : `Add ${formatPaiseToInr(minCartRemaining)} more to reach ${formatPaiseToInr(minCartPaise)} minimum cart`
                        : lang === "gu"
                        ? `ન્યૂનતમ કાર્ટ ${formatPaiseToInr(minCartPaise)} પૂર્ણ`
                        : lang === "hi"
                        ? `न्यूनतम कार्ट ${formatPaiseToInr(minCartPaise)} पूरा हुआ`
                        : `Minimum cart ${formatPaiseToInr(minCartPaise)} met`}
                    </span>
                    <strong>{minCartPct}%</strong>
                  </div>
                  <div className="progress-track">
                    <div className="progress-fill" style={{ width: `${minCartPct}%` }} />
                  </div>
                </div>
              )}

              <div className="cart-lines">
                {resolvedLines.map(({ item, prod, opt, unitPrice, lineTotal }) => {
                  const { primary } = localizedProductName(prod, lang);
                  const step = Math.max(0.25, opt.quantityStep || 1);
                  const maxOpt = opt.maximumSaleQty > 0 ? opt.maximumSaleQty : 20;
                  const maxPacks =
                    !prod.trackInventory || prod.allowBackorder || opt.baseUnitConversion <= 0
                      ? Math.floor(maxOpt)
                      : Math.max(
                          0,
                          Math.floor(
                            Math.min(maxOpt, prod.availableQuantity / opt.baseUnitConversion)
                          )
                        );
                  const atMaxLimit = item.quantity >= maxPacks;
                  return (
                    <div key={`${item.productId}_${item.saleOptionId}`} className="cart-line">
                      <div className="cart-line-info">
                        <strong>{primary}</strong>
                        <span className="muted-sm">
                          {opt.optionName} • {formatPaiseToInr(unitPrice)}
                        </span>
                        <span className="price-green">{formatPaiseToInr(lineTotal)}</span>
                      </div>
                      <div className="qty-stepper">
                        <button
                          type="button"
                          onClick={() => onSetQuantity(prod, opt.id, item.quantity - step)}
                          aria-label={`Decrease ${primary}`}
                        >
                          <Minus size={14} />
                        </button>
                        <span>{item.quantity}</span>
                        <button
                          type="button"
                          disabled={atMaxLimit}
                          onClick={() => onSetQuantity(prod, opt.id, item.quantity + step)}
                          aria-label={`Increase ${primary}`}
                        >
                          <Plus size={14} />
                        </button>
                        <button
                          type="button"
                          className="trash-btn"
                          onClick={() => onSetQuantity(prod, opt.id, 0)}
                          aria-label={`Remove ${primary}`}
                        >
                          <Trash2 size={14} />
                        </button>
                      </div>
                    </div>
                  );
                })}
                <button type="button" className="btn-link" onClick={onClearCart}>
                  {lang === "gu"
                    ? "કાર્ટ ખાલી કરો"
                    : lang === "hi"
                    ? "कार्ट खाली करें"
                    : "Clear Cart"}
                </button>
              </div>

              {/* Promo Code & Active Deals */}
              <div className="promo-box">
                <div className="promo-input-row">
                  <Tag size={16} />
                  <input
                    type="text"
                    value={promoInput}
                    onChange={(e) => setPromoInput(e.target.value.toUpperCase())}
                    placeholder={
                      lang === "gu"
                        ? "ઓફર / પ્રોમો કોડ નાખો"
                        : lang === "hi"
                        ? "प्रोमो कोड डालें"
                        : "Enter promo code"
                    }
                    className="input"
                  />
                  {appliedPromoCode ? (
                    <button
                      type="button"
                      className="btn-outline btn-sm"
                      onClick={() => {
                        setPromoInput("");
                        setAppliedPromoCode("");
                      }}
                    >
                      Clear
                    </button>
                  ) : (
                    <button
                      type="button"
                      className="btn-outline btn-sm"
                      onClick={() => setAppliedPromoCode(promoInput.trim().toUpperCase())}
                    >
                      Apply
                    </button>
                  )}
                </div>
                {activeOffers.length > 0 && (
                  <div className="promo-chips">
                    {activeOffers.map((off) => (
                      <button
                        key={off.id}
                        type="button"
                        className={`chip ${appliedPromoCode === off.promoCode ? "chip-active" : ""}`}
                        onClick={() => {
                          setPromoInput(off.promoCode);
                          setAppliedPromoCode(off.promoCode);
                        }}
                      >
                        {off.promoCode}
                      </button>
                    ))}
                  </div>
                )}
                {appliedPromoCode && !matchedOffer && (
                  <span className="muted-sm" style={{ color: "var(--danger)" }}>
                    Promo code &quot;{appliedPromoCode}&quot; is not active right now.
                  </span>
                )}
                {appliedPromoCode && matchedOffer && discountPaise === 0 && matchedOffer.minCartPaise > 0 && (
                  <span className="muted-sm">
                    Add {formatPaiseToInr(matchedOffer.minCartPaise - subtotalPaise)} more to unlock{" "}
                    {matchedOffer.promoCode}.
                  </span>
                )}
              </div>

              {/* Checkout Form */}
              <form onSubmit={handleCheckoutSubmit} className="checkout-form">
                <h4>
                  {lang === "gu"
                    ? "ડિલિવરી / પિકઅપ વિગતો"
                    : lang === "hi"
                    ? "डिलीवरी / पिकअप विवरण"
                    : "Checkout Details"}
                </h4>

                <div className="chip-row">
                  <button
                    type="button"
                    disabled={!orderSettings.pickupEnabled}
                    className={`chip ${fulfilmentType === "PICKUP" ? "chip-active" : ""}`}
                    onClick={() => setFulfilmentType("PICKUP")}
                  >
                    Store Pickup
                  </button>
                  <button
                    type="button"
                    disabled={!orderSettings.deliveryEnabled}
                    className={`chip ${fulfilmentType === "DELIVERY" ? "chip-active" : ""}`}
                    onClick={() => setFulfilmentType("DELIVERY")}
                  >
                    {orderSettings.deliveryEnabled ? "Local Delivery" : "Delivery Off"}
                  </button>
                </div>

                {fulfilmentType === "DELIVERY" && deliveryZones.length > 0 && (
                  <label className="field-label">
                    <span>Delivery Zone</span>
                    <select
                      value={selectedZoneId}
                      onChange={(e) => setSelectedZoneId(e.target.value)}
                      className="input"
                    >
                      {deliveryZones.map((z) => (
                        <option key={z.id} value={z.id}>
                          {z.zoneName} ({formatPaiseToInr(z.deliveryFeePaise)})
                        </option>
                      ))}
                    </select>
                  </label>
                )}

                {matchingSlots.length > 0 && (
                  <label className="field-label">
                    <span>{lang === "gu" ? "સમય સ્લોટ" : "Time Slot"}</span>
                    <select
                      value={selectedSlotId}
                      onChange={(e) => setSelectedSlotId(e.target.value)}
                      className="input"
                    >
                      {matchingSlots.map((s) => (
                        <option key={s.id} value={s.id}>
                          {s.dateIso} • {s.windowLabel}
                        </option>
                      ))}
                    </select>
                  </label>
                )}

                <label className="field-label">
                  <span>{lang === "gu" ? "તમારું પૂરું નામ *" : "Full Name *"}</span>
                  <input
                    type="text"
                    required
                    value={customerName}
                    onChange={(e) => setCustomerName(e.target.value)}
                    placeholder="e.g. Kiran Patel"
                    className="input"
                  />
                </label>

                <label className="field-label">
                  <span>{lang === "gu" ? "૧૦ આંકડાનો મોબાઇલ નંબર *" : "10-Digit Mobile *"}</span>
                  <input
                    type="tel"
                    required
                    value={customerMobile}
                    onChange={(e) => setCustomerMobile(e.target.value)}
                    placeholder="e.g. 9876543210"
                    className="input"
                  />
                </label>

                {fulfilmentType === "DELIVERY" && (
                  <label className="field-label">
                    <span>Delivery Address (Vastral / Ahmedabad) *</span>
                    <textarea
                      required
                      rows={2}
                      value={deliveryAddress}
                      onChange={(e) => setDeliveryAddress(e.target.value)}
                      placeholder="House/Flat No, Society, Road, Landmark"
                      className="input"
                    />
                  </label>
                )}

                <label className="field-label">
                  <span>{lang === "gu" ? "ખાસ સૂચના (વૈકલ્પિક)" : "Order Notes (optional)"}</span>
                  <input
                    type="text"
                    value={customerNotes}
                    onChange={(e) => setCustomerNotes(e.target.value)}
                    placeholder="e.g. Keep tomatoes firm"
                    className="input"
                  />
                </label>

                <div className="totals-card">
                  <div className="total-row">
                    <span>Subtotal</span>
                    <span>{formatPaiseToInr(subtotalPaise)}</span>
                  </div>
                  {discountPaise > 0 && (
                    <div className="total-row discount-row">
                      <span>Offer Discount ({matchedOffer?.promoCode})</span>
                      <span>−{formatPaiseToInr(discountPaise)}</span>
                    </div>
                  )}
                  {deliveryFeePaise > 0 && (
                    <div className="total-row">
                      <span>Delivery Fee</span>
                      <span>{formatPaiseToInr(deliveryFeePaise)}</span>
                    </div>
                  )}
                  {taxPaise > 0 && (
                    <div className="total-row">
                      <span>GST</span>
                      <span>{formatPaiseToInr(taxPaise)}</span>
                    </div>
                  )}
                  <div className="total-row grand-row">
                    <span>{lang === "gu" ? "કુલ રકમ" : "Grand Total"}</span>
                    <span>{formatPaiseToInr(grandTotalPaise)}</span>
                  </div>
                </div>

                {belowZoneMinOrder && selectedZone && (
                  <div className="min-cart-banner warn">
                    Minimum order for {selectedZone.zoneName} delivery is{" "}
                    {formatPaiseToInr(zoneMinOrderPaise)}.
                  </div>
                )}

                {checkoutErr && <div className="error-banner">{checkoutErr}</div>}

                <button
                  type="submit"
                  disabled={
                    mutating ||
                    belowMinCart ||
                    belowZoneMinOrder ||
                    noFulfilmentEnabled ||
                    !aiSettings.websiteEnabled
                  }
                  className="btn-primary btn-full"
                >
                  {mutating
                    ? "Placing Order..."
                    : lang === "gu"
                    ? `ઓર્ડર કરો • ${formatPaiseToInr(grandTotalPaise)}`
                    : lang === "hi"
                    ? `ऑर्डर करें • ${formatPaiseToInr(grandTotalPaise)}`
                    : `Place Order & Pay • ${formatPaiseToInr(grandTotalPaise)}`}
                </button>
              </form>
            </>
          )}
        </div>
      </aside>
    </div>
  );
};
