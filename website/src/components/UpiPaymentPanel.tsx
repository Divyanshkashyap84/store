import React, { useEffect, useState } from "react";
import QRCode from "qrcode";
import { Check, Copy, ExternalLink, ShieldAlert, Upload } from "lucide-react";
import {
  OrderRecord,
  PaymentIntent,
  PublicPaymentConfigSnapshot,
  StorefrontLanguage,
} from "../types";
import { buildUpiIntentUri, formatPaiseToInr } from "../utils/commerce";

interface Props {
  order: OrderRecord;
  intent: PaymentIntent;
  paymentConfig: PublicPaymentConfigSnapshot | null;
  lang: StorefrontLanguage;
  mutating: boolean;
  onSubmitEvidence: (params: {
    order: OrderRecord;
    intent: PaymentIntent;
    claimedPayerName: string;
    claimedUtrReference: string;
    claimedAmountPaise: number;
    file: File;
  }) => Promise<string>;
  onSuccess: () => void;
}

export const UpiPaymentPanel: React.FC<Props> = ({
  order,
  intent,
  paymentConfig,
  lang,
  mutating,
  onSubmitEvidence,
  onSuccess,
}) => {
  const [payerName, setPayerName] = useState(order.customerName || "");
  const [utr, setUtr] = useState("");
  const [amountRupees, setAmountRupees] = useState(
    String(Math.round((intent.expectedAmountPaise || order.grandTotalPaise) / 100))
  );
  const [selectedFile, setSelectedFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string>("");
  const [copiedVpa, setCopiedVpa] = useState(false);
  const [generatedQr, setGeneratedQr] = useState<string>("");
  const [errMsg, setErrMsg] = useState<string | null>(null);

  const vpa = intent.expectedMerchantVpa || paymentConfig?.merchantVpa || "";
  const merchantName =
    intent.expectedMerchantName || paymentConfig?.merchantDisplayName || "Divyansh Kashyap";
  const amountPaise = intent.expectedAmountPaise || order.grandTotalPaise;
  const upiUri = vpa
    ? buildUpiIntentUri({
        vpa,
        merchantName,
        amountPaise,
        orderNumber: order.orderNumber,
      })
    : "";

  useEffect(() => {
    if (!upiUri || paymentConfig?.qrImageDataUri) return;
    QRCode.toDataURL(upiUri, { width: 320, margin: 2 })
      .then((url) => setGeneratedQr(url))
      .catch(() => setGeneratedQr(""));
  }, [upiUri, paymentConfig?.qrImageDataUri]);

  useEffect(() => {
    return () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    };
  }, [previewUrl]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0] || null;
    setSelectedFile(f);
    setErrMsg(null);
    if (previewUrl) URL.revokeObjectURL(previewUrl);
    if (f) {
      setPreviewUrl(URL.createObjectURL(f));
    } else {
      setPreviewUrl("");
    }
  };

  const handleCopyVpa = async () => {
    if (!vpa) return;
    try {
      await navigator.clipboard.writeText(vpa);
      setCopiedVpa(true);
      setTimeout(() => setCopiedVpa(false), 1800);
    } catch {
      // ignore clipboard errors
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedFile) {
      setErrMsg("Please select your UPI payment screenshot image.");
      return;
    }
    setErrMsg(null);
    try {
      const parsedAmount = Math.round((parseFloat(amountRupees) || 0) * 100);
      await onSubmitEvidence({
        order,
        intent,
        claimedPayerName: payerName,
        claimedUtrReference: utr,
        claimedAmountPaise: parsedAmount > 0 ? parsedAmount : amountPaise,
        file: selectedFile,
      });
      onSuccess();
    } catch (err) {
      setErrMsg(err instanceof Error ? err.message : "Could not upload payment screenshot.");
    }
  };

  const qrImgSrc = paymentConfig?.qrImageDataUri || generatedQr;

  return (
    <div className="upi-panel">
      <div className="upi-header">
        <div>
          <span className="badge-amber">
            {lang === "gu" ? "ઓર્ડર નોંધાયો" : lang === "hi" ? "ऑर्डर दर्ज" : "Order Created"} •{" "}
            {order.orderNumber}
          </span>
          <h3>
            {lang === "gu"
              ? `UPI QR થી ${formatPaiseToInr(amountPaise)} ચુકવો`
              : lang === "hi"
              ? `UPI QR से ${formatPaiseToInr(amountPaise)} का भुगतान करें`
              : `Pay ${formatPaiseToInr(amountPaise)} via Merchant UPI QR`}
          </h3>
        </div>
      </div>

      <div className="upi-qr-box">
        {qrImgSrc ? (
          <img
            src={qrImgSrc}
            alt={`Official UPI QR for ${merchantName}`}
            className="upi-qr-img"
          />
        ) : (
          <div className="qr-placeholder">QR loading...</div>
        )}
        <div className="upi-merchant-meta">
          <strong>{merchantName}</strong>
          <div className="vpa-row">
            <code>{vpa || "UPI ID Configured in Admin"}</code>
            {vpa && (
              <button type="button" className="btn-ghost btn-sm" onClick={handleCopyVpa}>
                {copiedVpa ? <Check size={14} /> : <Copy size={14} />}
                <span>{copiedVpa ? "Copied" : "Copy UPI ID"}</span>
              </button>
            )}
          </div>
          {upiUri && (
            <a href={upiUri} className="btn-outline btn-sm" style={{ marginTop: 6 }}>
              <ExternalLink size={14} />
              <span>Open in GPay / PhonePe / Paytm</span>
            </a>
          )}
        </div>
      </div>

      <div className="notice-warning">
        <ShieldAlert size={18} style={{ flexShrink: 0 }} />
        <span>
          {lang === "gu"
            ? "ચુકવણી નિયમ: સ્ક્રીનશોટ અપલોડ કરવાથી ઓર્ડર 'Payment Review' માં જશે. દુકાનદાર UPI જમા તપાસ્યા પછી જ ઓર્ડર તૈયાર થશે."
            : lang === "hi"
            ? "भुगतान नियम: स्क्रीनशॉट अपलोड करने के बाद ऑर्डर 'Payment Review' में जाएगा। व्यापारी द्वारा UPI सत्यापन के बाद ही ऑर्डर तैयार होगा।"
            : "Merchant verification required: uploading a UPI screenshot submits payment for review and never auto-approves preparation."}
        </span>
      </div>

      <form onSubmit={handleSubmit} className="evidence-form">
        <label className="field-label">
          <span>
            {lang === "gu"
              ? "ચુકવનારનું નામ (Payer Name)"
              : lang === "hi"
              ? "भुगतानकर्ता का नाम (Payer Name)"
              : "Payer Name"}
          </span>
          <input
            type="text"
            value={payerName}
            onChange={(e) => setPayerName(e.target.value)}
            placeholder="Name shown on UPI account"
            className="input"
          />
        </label>

        <div className="field-row-2">
          <label className="field-label">
            <span>UTR / Ref No. (12 digits)</span>
            <input
              type="text"
              value={utr}
              onChange={(e) => setUtr(e.target.value)}
              placeholder="e.g. 412345678901"
              className="input"
            />
          </label>

          <label className="field-label">
            <span>
              {lang === "gu"
                ? "ચુકવેલ રકમ (₹)"
                : lang === "hi"
                ? "भुगतान की राशि (₹)"
                : "Amount Paid (₹)"}
            </span>
            <input
              type="number"
              step="0.01"
              value={amountRupees}
              onChange={(e) => setAmountRupees(e.target.value)}
              className="input"
            />
          </label>
        </div>

        <label className="file-upload-zone">
          <Upload size={20} />
          <span>
            {selectedFile
              ? `${selectedFile.name} (${Math.round(selectedFile.size / 1024)} KB)`
              : lang === "gu"
              ? "UPI ચુકવણીનો સ્ક્રીનશોટ અપલોડ કરો *"
              : lang === "hi"
              ? "UPI भुगतान का स्क्रीनशॉट अपलोड करें *"
              : "Select UPI Payment Screenshot *"}
          </span>
          <input
            type="file"
            accept="image/*"
            onChange={handleFileChange}
            style={{ display: "none" }}
          />
        </label>

        {previewUrl && (
          <img
            src={previewUrl}
            alt="Payment screenshot preview"
            className="screenshot-preview"
          />
        )}

        {errMsg && <div className="error-banner">{errMsg}</div>}

        <button type="submit" disabled={mutating || !selectedFile} className="btn-primary btn-full">
          {mutating
            ? "Uploading Evidence..."
            : lang === "gu"
            ? "ચુકવણી પુરાવો સબમિટ કરો"
            : lang === "hi"
            ? "भुगतान प्रमाण सबमिट करें"
            : "Submit Payment Screenshot"}
        </button>
      </form>
    </div>
  );
};
