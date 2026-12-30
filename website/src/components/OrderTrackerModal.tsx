import React, { useState } from "react";
import { CheckCircle2, Clock, PackageCheck, Search, X } from "lucide-react";
import {
  OrderRecord,
  PaymentIntent,
  PublicPaymentConfigSnapshot,
  StorefrontLanguage,
} from "../types";
import { useOrderDetailStreams } from "../hooks/useStorefront";
import { formatPaiseToInr } from "../utils/commerce";
import { UpiPaymentPanel } from "./UpiPaymentPanel";

interface Props {
  open: boolean;
  onClose: () => void;
  businessId: string;
  lang: StorefrontLanguage;
  myOrders: OrderRecord[];
  myPaymentIntents: PaymentIntent[];
  selectedOrderId: string | null;
  onSelectOrder: (id: string | null) => void;
  paymentConfig: PublicPaymentConfigSnapshot | null;
  mutating: boolean;
  onLookupOrder: (orderNum: string, pin: string) => Promise<OrderRecord>;
  onSubmitEvidence: (params: {
    order: OrderRecord;
    intent: PaymentIntent;
    claimedPayerName: string;
    claimedUtrReference: string;
    claimedAmountPaise: number;
    file: File;
  }) => Promise<string>;
  onRespondConsent: (
    order: OrderRecord,
    kind: "SUBSTITUTION" | "ADJUSTMENT",
    recordId: string,
    approved: boolean
  ) => Promise<void>;
}

const TIMELINE_STEPS = [
  "PENDING_PAYMENT",
  "PAYMENT_REVIEW",
  "PAYMENT_VERIFIED",
  "PREPARING",
  "READY_FOR_PICKUP",
  "COMPLETED",
];

export const OrderTrackerModal: React.FC<Props> = ({
  open,
  onClose,
  businessId,
  lang,
  myOrders,
  myPaymentIntents,
  selectedOrderId,
  onSelectOrder,
  paymentConfig,
  mutating,
  onLookupOrder,
  onSubmitEvidence,
  onRespondConsent,
}) => {
  const [lookupNumber, setLookupNumber] = useState("");
  const [lookupPin, setLookupPin] = useState("");
  const [lookupErr, setLookupErr] = useState<string | null>(null);
  const [showPayAgain, setShowPayAgain] = useState(false);

  const activeOrderId = selectedOrderId || myOrders[0]?.id || null;
  const { liveOrder, liveIntent, events, substitutions, adjustments } =
    useOrderDetailStreams(businessId, activeOrderId);

  if (!open) return null;

  const fallbackOrder = myOrders.find((o) => o.id === activeOrderId) || null;
  const order = liveOrder || fallbackOrder;
  const intent =
    liveIntent ||
    myPaymentIntents.find((pi) => pi.id === order?.paymentIntentId) ||
    null;

  const handleLookup = async (e: React.FormEvent) => {
    e.preventDefault();
    setLookupErr(null);
    try {
      const found = await onLookupOrder(lookupNumber, lookupPin);
      onSelectOrder(found.id);
    } catch (err) {
      setLookupErr(err instanceof Error ? err.message : "Order not found.");
    }
  };

  const currentStepIdx = order ? TIMELINE_STEPS.indexOf(order.orderStatus) : -1;

  return (
    <div className="drawer-backdrop" onClick={onClose}>
      <aside className="drawer-panel" onClick={(e) => e.stopPropagation()}>
        <div className="drawer-head">
          <div className="drawer-title">
            <PackageCheck size={20} />
            <h2>
              {lang === "gu"
                ? "ઓર્ડર ટ્રેકિંગ"
                : lang === "hi"
                ? "ऑर्डर ट्रैकिंग"
                : "Track Orders"}
            </h2>
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close orders">
            <X size={20} />
          </button>
        </div>

        <div className="drawer-body">
          <form onSubmit={handleLookup} className="lookup-box">
            <div className="lookup-fields">
              <input
                type="text"
                placeholder="Order No (e.g. BV-2026-000001)"
                value={lookupNumber}
                onChange={(e) => setLookupNumber(e.target.value)}
                className="input"
              />
              <input
                type="text"
                maxLength={4}
                placeholder="4-digit Mobile PIN"
                value={lookupPin}
                onChange={(e) => setLookupPin(e.target.value.replace(/\D/g, ""))}
                className="input input-pin"
              />
            </div>
            <button type="submit" className="btn-outline btn-sm">
              <Search size={14} />
              <span>Find Order</span>
            </button>
            {lookupErr && <div className="error-banner">{lookupErr}</div>}
          </form>

          {myOrders.length > 0 && (
            <div className="chip-row" style={{ marginTop: 8 }}>
              {myOrders.slice(0, 6).map((o) => (
                <button
                  key={o.id}
                  type="button"
                  className={`chip ${order?.id === o.id ? "chip-active" : ""}`}
                  onClick={() => {
                    setShowPayAgain(false);
                    onSelectOrder(o.id);
                  }}
                >
                  {o.orderNumber}
                </button>
              ))}
            </div>
          )}

          {!order ? (
            <div className="empty-state">
              <Clock size={36} className="muted-icon" />
              <p>
                {lang === "gu"
                  ? "તમારો ઓર્ડર અહીં દેખાશે. અથવા ઉપર ઓર્ડર નંબર અને મોબાઇલના છેલ્લા ૪ આંકડા નાખીને શોધો."
                  : lang === "hi"
                  ? "आपका ऑर्डर यहाँ दिखेगा, या ऊपर ऑर्डर नंबर व मोबाइल के अंतिम 4 अंक डालकर खोजें।"
                  : "Place an order or enter your Order Number + last 4 digits of mobile above to track live."}
              </p>
            </div>
          ) : (
            <div className="order-detail-card">
              <div className="order-head-row">
                <div>
                  <strong>{order.orderNumber}</strong>
                  <span className="muted-sm">
                    {order.fulfilmentType} • {order.customerName}
                  </span>
                </div>
                <strong className="price-green">{formatPaiseToInr(order.grandTotalPaise)}</strong>
              </div>

              <div className="status-pills">
                <span className="badge-green">Order: {order.orderStatus}</span>
                <span className="badge-amber">Payment: {order.paymentStatus}</span>
              </div>

              <div className="timeline-bars">
                {TIMELINE_STEPS.map((st, idx) => (
                  <div
                    key={st}
                    className={`timeline-step ${idx <= currentStepIdx ? "done" : ""}`}
                    title={st}
                  />
                ))}
              </div>

              {order.paymentStatus === "AWAITING_EVIDENCE" && intent && (
                <div style={{ marginTop: 10 }}>
                  {!showPayAgain ? (
                    <button
                      type="button"
                      className="btn-primary btn-full"
                      onClick={() => setShowPayAgain(true)}
                    >
                      Pay via UPI QR &amp; Upload Screenshot
                    </button>
                  ) : (
                    <UpiPaymentPanel
                      order={order}
                      intent={intent}
                      paymentConfig={paymentConfig}
                      lang={lang}
                      mutating={mutating}
                      onSubmitEvidence={onSubmitEvidence}
                      onSuccess={() => setShowPayAgain(false)}
                    />
                  )}
                </div>
              )}

              {substitutions
                .filter((s) => s.customerApprovalStatus === "PENDING")
                .map((sub) => (
                  <div key={sub.id} className="consent-card">
                    <strong>Substitution Proposed</strong>
                    <p>
                      Replace {sub.originalProductName} with {sub.proposedProductName} (
                      {sub.proposedOptionName} × {sub.proposedQuantity}). Diff:{" "}
                      {formatPaiseToInr(sub.priceDifferencePaise)}. {sub.reason}
                    </p>
                    <div className="chip-row">
                      <button
                        type="button"
                        disabled={mutating}
                        className="btn-primary btn-sm"
                        onClick={() => onRespondConsent(order, "SUBSTITUTION", sub.id, true)}
                      >
                        Approve
                      </button>
                      <button
                        type="button"
                        disabled={mutating}
                        className="btn-outline btn-sm"
                        onClick={() => onRespondConsent(order, "SUBSTITUTION", sub.id, false)}
                      >
                        Decline
                      </button>
                    </div>
                  </div>
                ))}

              {adjustments
                .filter((a) => a.customerApprovalStatus === "PENDING")
                .map((adj) => (
                  <div key={adj.id} className="consent-card">
                    <strong>Weight Adjustment</strong>
                    <p>
                      {adj.productName}: {adj.originalQuantity} → {adj.adjustedQuantity} (
                      {formatPaiseToInr(adj.deltaAmountPaise)}). {adj.reason}
                    </p>
                    <div className="chip-row">
                      <button
                        type="button"
                        disabled={mutating}
                        className="btn-primary btn-sm"
                        onClick={() => onRespondConsent(order, "ADJUSTMENT", adj.id, true)}
                      >
                        Approve
                      </button>
                      <button
                        type="button"
                        disabled={mutating}
                        className="btn-outline btn-sm"
                        onClick={() => onRespondConsent(order, "ADJUSTMENT", adj.id, false)}
                      >
                        Decline
                      </button>
                    </div>
                  </div>
                ))}

              <div className="events-list">
                <h4>Live Order Timeline</h4>
                {events.map((ev) => (
                  <div key={ev.id} className="event-row">
                    <CheckCircle2 size={14} className="event-icon" />
                    <div>
                      <strong>{ev.newOrderStatus}</strong>
                      <p>{ev.detail}</p>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </aside>
    </div>
  );
};
