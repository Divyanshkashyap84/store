import React, { useMemo, useState } from "react";
import {
  AlertTriangle,
  Instagram,
  MapPin,
  MessageCircle,
  PackageCheck,
  Phone,
  Search,
  ShoppingBag,
  Sparkles,
  Tag,
} from "lucide-react";
import { CartDrawer } from "./components/CartDrawer";
import { OrderTrackerModal } from "./components/OrderTrackerModal";
import { ProductCard } from "./components/ProductCard";
import { useStorefront } from "./hooks/useStorefront";
import { StorefrontLanguage } from "./types";
import {
  effectiveOptionPricePaise,
  formatPaiseToInr,
  localizedCategoryName,
  localizedOfferTitle,
} from "./utils/commerce";

type SortMode = "RECOMMENDED" | "PRICE_ASC" | "PRICE_DESC" | "IN_STOCK";

export const App: React.FC = () => {
  const sf = useStorefront();

  const [searchQuery, setSearchQuery] = useState("");
  const [selectedCategoryId, setSelectedCategoryId] = useState<string>("ALL");
  const [selectedType, setSelectedType] = useState<string>("ALL");
  const [sortMode, setSortMode] = useState<SortMode>("RECOMMENDED");
  const [cartOpen, setCartOpen] = useState(false);
  const [trackerOpen, setTrackerOpen] = useState(false);
  const [trackedOrderId, setTrackedOrderId] = useState<string | null>(null);
  const [promoToApply, setPromoToApply] = useState<{ code: string; seq: number }>({
    code: "",
    seq: 0,
  });

  const visibleCategories = useMemo(
    () =>
      sf.categories.filter(
        (c) => c.isActive && c.websiteVisibility === "VISIBLE"
      ),
    [sf.categories]
  );

  const visibleCategoryIds = useMemo(
    () => new Set(visibleCategories.map((c) => c.id)),
    [visibleCategories]
  );

  const filteredProducts = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = sf.products.filter((p) => {
      if (!p.isActive || p.publicationStatus !== "PUBLISHED") return false;
      if (p.websiteVisibility !== "VISIBLE" && p.websiteVisibility !== "SCHEDULED") {
        return false;
      }
      if (visibleCategoryIds.size > 0 && !visibleCategoryIds.has(p.categoryId)) {
        return false;
      }
      const isOos =
        p.trackInventory && !p.allowBackorder && p.availableQuantity <= 0;
      if (isOos && !sf.aiSettings.showOutOfStockProductsOnStorefront) {
        return false;
      }
      if (
        sf.aiSettings.enableCategoryFilter &&
        selectedCategoryId !== "ALL" &&
        p.categoryId !== selectedCategoryId
      ) {
        return false;
      }
      if (
        sf.aiSettings.enableProductTypeFilter &&
        selectedType !== "ALL" &&
        p.productType !== selectedType
      ) {
        return false;
      }
      if (q && sf.aiSettings.enableSearchBar) {
        const hay = [
          p.nameEn,
          p.nameGu,
          p.nameHi,
          p.canonicalName,
          p.sku,
          ...(p.searchAliases || []),
          ...(p.normalizedSearchTokens || []),
        ]
          .join(" ")
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    const priceOf = (prod: (typeof list)[number]) => {
      const def =
        prod.saleOptions.find((o) => o.isActive && o.isDefault) ||
        prod.saleOptions.find((o) => o.isActive);
      return def ? effectiveOptionPricePaise(def) : prod.minSellingPricePaise;
    };

    const sorted = [...list];
    if (sortMode === "PRICE_ASC") {
      sorted.sort((a, b) => priceOf(a) - priceOf(b));
    } else if (sortMode === "PRICE_DESC") {
      sorted.sort((a, b) => priceOf(b) - priceOf(a));
    } else if (sortMode === "IN_STOCK") {
      sorted.sort((a, b) => b.availableQuantity - a.availableQuantity);
    } else {
      sorted.sort((a, b) => {
        if (a.isFeatured !== b.isFeatured) return a.isFeatured ? -1 : 1;
        return a.sortOrder - b.sortOrder;
      });
    }
    return sorted;
  }, [
    sf.products,
    sf.aiSettings,
    visibleCategoryIds,
    selectedCategoryId,
    selectedType,
    searchQuery,
    sortMode,
  ]);

  const activeOffers = useMemo(
    () => sf.aiSettings.offers.filter((o) => o.active),
    [sf.aiSettings.offers]
  );

  const availableTypeChips = useMemo(() => {
    const present = new Set(
      sf.products
        .filter((p) => p.isActive && p.publicationStatus === "PUBLISHED")
        .map((p) => p.productType)
    );
    const defs: Array<{ key: string; gu: string; hi: string; en: string; always?: boolean }> = [
      { key: "ALL", gu: "બધું", hi: "सभी", en: "All", always: true },
      { key: "VEGETABLE", gu: "શાકભાજી", hi: "सब्जियाँ", en: "Vegetables", always: true },
      { key: "FRUIT", gu: "ફળો", hi: "फल", en: "Fruits", always: true },
      { key: "LEAFY", gu: "પાંદડાવાળા", hi: "हरी पत्तेदार", en: "Leafy" },
      { key: "ROOT", gu: "કંદમૂળ", hi: "जड़ वाली", en: "Roots" },
      { key: "SEASONAL", gu: "મોસમી", hi: "मौसमी", en: "Seasonal" },
      { key: "EXOTIC", gu: "વિદેશી", hi: "विदेशी", en: "Exotic" },
      { key: "PACKAGED", gu: "પેક્ડ", hi: "पैक्ड", en: "Packaged" },
      { key: "OTHER", gu: "અન્ય", hi: "अन्य", en: "Other" },
    ];
    return defs
      .filter((d) => d.always || present.has(d.key) || selectedType === d.key)
      .map((d) => [d.key, sf.lang === "gu" ? d.gu : sf.lang === "hi" ? d.hi : d.en] as const);
  }, [sf.products, sf.lang, selectedType]);

  const cartItemCount = sf.cartItems.length;
  const cartSubtotalPaise = useMemo(() => {
    const pMap = new Map(sf.products.map((p) => [p.id, p]));
    return sf.cartItems.reduce((sum, item) => {
      const p = pMap.get(item.productId);
      const o = p?.saleOptions.find((opt) => opt.id === item.saleOptionId && opt.isActive);
      if (!o) return sum;
      return sum + Math.round(effectiveOptionPricePaise(o) * item.quantity);
    }, 0);
  }, [sf.cartItems, sf.products]);

  const minCartPaise = sf.aiSettings.minimumCartValuePaise || 0;
  const minCartMet = minCartPaise <= 0 || cartSubtotalPaise >= minCartPaise;
  const minCartRemaining = Math.max(0, minCartPaise - cartSubtotalPaise);

  const invocationEn = sf.storeDirectory.invocationEn || "|| Shree Ganeshay Namah ||";
  const invocationGu = sf.storeDirectory.invocationGu || "।। શ્રી ગણેશાય નમઃ ।।";
  const sacredSymbol = sf.storeDirectory.sacredSymbol || "|| 卐 ||";

  const bizNameGu = sf.storeDirectory.gujaratiBusinessName || "બજરંગ વેજીટેબલ";
  const bizNameEn = sf.storeDirectory.businessName || "BAJRANG VEGETABLE";
  const mobileEn = sf.storeDirectory.mobile || "9408802999";
  const whatsappEn = sf.storeDirectory.whatsapp || "9408805666";
  const instaHandle = sf.storeDirectory.instagram || "@bajrangvegetable";
  const instaUrl = `https://instagram.com/${instaHandle.replace(/^@/, "")}`;
  const addressEn =
    sf.storeDirectory.englishAddress ||
    "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad.";
  const addressGu =
    sf.storeDirectory.gujaratiAddress ||
    "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ.";

  return (
    <div className="app-shell">
      {/* Sacred Invocation Top Ribbon */}
      <div className="sacred-ribbon">
        <div className="container sacred-ribbon-inner">
          <span>{invocationEn}</span>
          <span className="sacred-symbol">{sacredSymbol}</span>
          <span>{invocationGu}</span>
        </div>
      </div>

      {/* Top Sticky Navbar */}
      <header className="topbar">
        <div className="container topbar-inner">
          <div className="brand-block">
            <img
              src="/brand/woven-basket.jpg"
              alt={`${bizNameEn} emblem`}
              className="brand-crest-img"
            />
            <div>
              <h1 className="font-display">{bizNameGu}</h1>
              <span className="brand-sub">
                {bizNameEn} • {sf.orderSettings.storeHoursSummary}
              </span>
            </div>
          </div>

          <div className="topbar-actions">
            <div className="lang-switch" role="group" aria-label="Language switcher">
              {(
                [
                  ["gu", "ગુજ"],
                  ["hi", "हिं"],
                  ["en", "EN"],
                ] as Array<[StorefrontLanguage, string]>
              ).map(([code, label]) => (
                <button
                  key={code}
                  type="button"
                  className={`lang-btn ${sf.lang === code ? "active" : ""}`}
                  onClick={() => sf.setLang(code)}
                >
                  {label}
                </button>
              ))}
            </div>

            <button
              type="button"
              className="btn-outline btn-sm"
              onClick={() => setTrackerOpen(true)}
            >
              <PackageCheck size={16} />
              <span className="hide-xs">
                {sf.lang === "gu" ? "ઓર્ડર" : sf.lang === "hi" ? "ऑर्डर" : "Orders"}
                {sf.myOrders.length > 0 ? ` (${sf.myOrders.length})` : ""}
              </span>
            </button>

            <button
              type="button"
              className="btn-primary btn-sm cart-trigger"
              onClick={() => setCartOpen(true)}
            >
              <ShoppingBag size={16} />
              <span>
                {cartItemCount > 0
                  ? formatPaiseToInr(cartSubtotalPaise)
                  : sf.lang === "gu"
                  ? "કાર્ટ"
                  : sf.lang === "hi"
                  ? "कार्ट"
                  : "Cart"}
              </span>
              {cartItemCount > 0 && <span className="cart-badge">{cartItemCount}</span>}
            </button>
          </div>
        </div>
      </header>

      <main className="container main-content">
        {/* Maintenance Lock Guard managed live by Admin App */}
        {!sf.aiSettings.websiteEnabled ? (
          <section className="maintenance-card">
            <AlertTriangle size={36} className="warn-icon" />
            <h2>
              {sf.lang === "gu"
                ? "સ્ટોર હાલ મેઈન્ટેનન્સમાં છે"
                : sf.lang === "hi"
                ? "स्टोर अभी अस्थायी रूप से बंद है"
                : "Storefront Temporarily Paused"}
            </h2>
            <p>
              {sf.lang === "gu"
                ? sf.aiSettings.maintenanceMessageGu
                : sf.aiSettings.maintenanceMessageEn}
            </p>
            <div className="chip-row" style={{ justifyContent: "center", marginTop: 12 }}>
              {mobileEn && (
                <a href={`tel:${mobileEn}`} className="btn-primary btn-sm">
                  <Phone size={14} />
                  <span>Call {mobileEn}</span>
                </a>
              )}
              <button
                type="button"
                className="btn-outline btn-sm"
                onClick={() => setTrackerOpen(true)}
              >
                {sf.lang === "gu"
                  ? "ઓર્ડર ટ્રેક કરો"
                  : sf.lang === "hi"
                  ? "ऑर्डर ट्रैक करें"
                  : "Track Existing Order"}
              </button>
            </div>
          </section>
        ) : (
          <>
            {/* Symmetrical Heritage Woven-Basket Storefront Hero Card */}
            <section className="hero-business-card" aria-label="Bajrang Vegetable Official Card">
              <div className="hero-basket-frame left">
                <img
                  src="/brand/woven-basket.jpg"
                  alt="Fresh vegetables and fruits in a woven basket"
                />
                <span>{sf.lang === "gu" ? "તાજું મંડીથી" : "Farm Fresh"}</span>
              </div>

              <div className="hero-card-center">
                <div className="hero-invocation-line">
                  <span>{invocationEn}</span>
                  <span>•</span>
                  <span>{sacredSymbol}</span>
                  <span>•</span>
                  <span>{invocationGu}</span>
                </div>

                <h2 className="hero-brand-title font-display">
                  {bizNameGu} • {bizNameEn}
                </h2>

                <p className="hero-brand-sub">
                  {sf.lang === "gu"
                    ? sf.aiSettings.heroBannerHeadlineGu
                    : sf.aiSettings.heroBannerHeadlineEn}
                  {" — "}
                  {sf.lang === "gu"
                    ? sf.aiSettings.heroBannerSubtextGu
                    : sf.aiSettings.heroBannerSubtextEn}
                </p>

                <div className="hero-address-card">
                  <div className="addr-line">
                    <MapPin size={14} style={{ flexShrink: 0, marginTop: 2 }} />
                    <span>{addressGu}</span>
                  </div>
                  <div className="addr-line" style={{ opacity: 0.9 }}>
                    <span>{addressEn}</span>
                  </div>
                </div>

                <div className="hero-contact-pills">
                  <a href={`tel:${mobileEn}`} className="hero-contact-pill">
                    <Phone size={14} />
                    <span>
                      {mobileEn} (૯૪૦૮૮૦૨૯૯૯)
                    </span>
                  </a>
                  <a
                    href={`https://wa.me/91${whatsappEn}`}
                    target="_blank"
                    rel="noreferrer"
                    className="hero-contact-pill whatsapp"
                  >
                    <MessageCircle size={14} />
                    <span>
                      WhatsApp: {whatsappEn} (૯૪૦૮૮૦૫૬૬૬)
                    </span>
                  </a>
                  <a
                    href={instaUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="hero-contact-pill"
                  >
                    <Instagram size={14} />
                    <span>{instaHandle}</span>
                  </a>
                </div>

                <div className="hero-meta-bar">
                  <span className="hero-stat-pill">
                    <Sparkles size={13} />
                    <span>
                      {filteredProducts.length}{" "}
                      {sf.lang === "gu" ? "વસ્તુઓ" : sf.lang === "hi" ? "आइटम" : "Items Live"}
                    </span>
                  </span>

                  <span className="hero-stat-pill subtle">
                    <Tag size={13} />
                    <span>
                      {activeOffers.length}{" "}
                      {sf.lang === "gu" ? "ઓફર" : sf.lang === "hi" ? "ऑफ़र" : "Active Deals"}
                    </span>
                  </span>

                  {minCartPaise > 0 && (
                    <button
                      type="button"
                      className={`hero-mincart-chip ${minCartMet ? "met" : ""}`}
                      onClick={() => setCartOpen(true)}
                    >
                      <span>
                        {cartItemCount > 0
                          ? minCartMet
                            ? sf.lang === "gu"
                              ? `ન્યૂનતમ કાર્ટ ${formatPaiseToInr(minCartPaise)} પૂર્ણ`
                              : `Min Cart ${formatPaiseToInr(minCartPaise)} Met`
                            : sf.lang === "gu"
                            ? `મિનિમમ ઓર્ડર ${formatPaiseToInr(minCartPaise)} • ${formatPaiseToInr(minCartRemaining)} વધુ ઉમેરો`
                            : `Min Cart ${formatPaiseToInr(minCartPaise)} • Add ${formatPaiseToInr(minCartRemaining)} more`
                          : sf.lang === "gu"
                          ? `ન્યૂનતમ ઓર્ડર: ${formatPaiseToInr(minCartPaise)}`
                          : sf.lang === "hi"
                          ? `न्यूनतम ऑर्डर: ${formatPaiseToInr(minCartPaise)}`
                          : `Min Order: ${formatPaiseToInr(minCartPaise)}`}
                      </span>
                    </button>
                  )}
                </div>
              </div>

              <div className="hero-basket-frame right">
                <img
                  src="/brand/woven-basket.jpg"
                  alt="Woven produce basket illustration"
                />
                <span>{sf.lang === "gu" ? "વસ્ત્રાલ સ્ટોર" : "Vastral Store"}</span>
              </div>
            </section>

            {/* Admin-Managed Active Offers Carousel */}
            {activeOffers.length > 0 && (
              <section className="offers-strip" aria-label="Store Offers">
                {activeOffers.map((offer) => (
                  <div key={offer.id} className="offer-card">
                    <div className="offer-top">
                      <span className="offer-badge">
                        <Tag size={12} /> {offer.badgeText || "DEAL"}
                      </span>
                      {offer.promoCode && (
                        <button
                          type="button"
                          className="promo-apply-btn"
                          onClick={() => {
                            setPromoToApply((prev) => ({
                              code: offer.promoCode,
                              seq: prev.seq + 1,
                            }));
                            setCartOpen(true);
                          }}
                        >
                          Use {offer.promoCode}
                        </button>
                      )}
                    </div>
                    <strong>{localizedOfferTitle(offer, sf.lang)}</strong>
                    {offer.subtitleEn && (
                      <span className="muted-sm">{offer.subtitleEn}</span>
                    )}
                  </div>
                ))}
              </section>
            )}

            {/* Admin-Controlled Search, Produce Type & Category Filters */}
            <section className="filters-toolbar">
              {sf.aiSettings.enableSearchBar && (
                <div className="search-wrap">
                  <Search size={18} className="search-icon" />
                  <input
                    type="search"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder={
                      sf.lang === "gu"
                        ? "શોધો: બટાકા, ડુંગળી, ટામેટા, કેરી..."
                        : sf.lang === "hi"
                        ? "खोजें: बटाका, टमाटर, प्याज..."
                        : "Search potato, onion, tomato, mango, leafy..."
                    }
                    className="search-input"
                  />
                </div>
              )}

              <div className="controls-row">
                {sf.aiSettings.enableProductTypeFilter && (
                  <div className="chip-row">
                    {availableTypeChips.map(([typeKey, label]) => (
                      <button
                        key={typeKey}
                        type="button"
                        className={`chip ${selectedType === typeKey ? "chip-active" : ""}`}
                        onClick={() => setSelectedType(typeKey)}
                      >
                        {label}
                      </button>
                    ))}
                  </div>
                )}

                {sf.aiSettings.enablePriceSort && (
                  <select
                    value={sortMode}
                    onChange={(e) => setSortMode(e.target.value as SortMode)}
                    className="sort-select"
                    aria-label="Sort produce"
                  >
                    <option value="RECOMMENDED">
                      {sf.lang === "gu"
                        ? "ક્રમ અને લોકપ્રિય"
                        : sf.lang === "hi"
                        ? "लोकप्रिय और ताज़ा"
                        : "Catalog Order & Fresh"}
                    </option>
                    <option value="PRICE_ASC">
                      {sf.lang === "gu"
                        ? "ભાવ: ઓછા થી વધુ"
                        : sf.lang === "hi"
                        ? "कीमत: कम से ज़्यादा"
                        : "Price: Low to High"}
                    </option>
                    <option value="PRICE_DESC">
                      {sf.lang === "gu"
                        ? "ભાવ: વધુ થી ઓછા"
                        : sf.lang === "hi"
                        ? "कीमत: ज़्यादा से कम"
                        : "Price: High to Low"}
                    </option>
                    <option value="IN_STOCK">
                      {sf.lang === "gu"
                        ? "વધુ સ્ટોક પહેલા"
                        : sf.lang === "hi"
                        ? "ज़्यादा स्टॉक पहले"
                        : "Highest Stock First"}
                    </option>
                  </select>
                )}
              </div>

              {sf.aiSettings.enableCategoryFilter && visibleCategories.length > 0 && (
                <div className="cat-scroll">
                  <button
                    type="button"
                    className={`cat-pill ${selectedCategoryId === "ALL" ? "active" : ""}`}
                    onClick={() => setSelectedCategoryId("ALL")}
                  >
                    {sf.lang === "gu"
                      ? "બધી કેટેગરી"
                      : sf.lang === "hi"
                      ? "सभी श्रेणियाँ"
                      : "All Categories"}
                  </button>
                  {visibleCategories.map((cat) => (
                    <button
                      key={cat.id}
                      type="button"
                      className={`cat-pill ${selectedCategoryId === cat.id ? "active" : ""}`}
                      onClick={() => setSelectedCategoryId(cat.id)}
                    >
                      {localizedCategoryName(cat, sf.lang)}
                    </button>
                  ))}
                </div>
              )}
            </section>

            {/* Product Catalogue Grid */}
            {sf.loading ? (
              <div className="loading-grid">
                {[1, 2, 3, 4, 5, 6].map((n) => (
                  <div key={n} className="skeleton-card" />
                ))}
              </div>
            ) : sf.error ? (
              <div className="error-banner">{sf.error}</div>
            ) : filteredProducts.length === 0 ? (
              <div className="empty-state">
                <p>
                  {sf.lang === "gu"
                    ? "કોઈ વસ્તુ મળી નથી. ફિલ્ટર રીસેટ કરો."
                    : sf.lang === "hi"
                    ? "कोई आइटम नहीं मिला। फ़िल्टर रीसेट करें।"
                    : "No produce matches your current filter."}
                </p>
                <button
                  type="button"
                  className="btn-outline"
                  onClick={() => {
                    setSearchQuery("");
                    setSelectedCategoryId("ALL");
                    setSelectedType("ALL");
                  }}
                >
                  {sf.lang === "gu"
                    ? "ફિલ્ટર રીસેટ કરો"
                    : sf.lang === "hi"
                    ? "फ़िल्टर रीसेट करें"
                    : "Reset Filters"}
                </button>
              </div>
            ) : (
              <section className="product-grid" aria-label="Produce Catalogue">
                {filteredProducts.map((product) => (
                  <ProductCard
                    key={product.id}
                    product={product}
                    lang={sf.lang}
                    settings={sf.aiSettings}
                    cartItems={sf.cartItems}
                    onSetQuantity={sf.setItemQuantity}
                  />
                ))}
              </section>
            )}
          </>
        )}
      </main>

      {/* Mobile Floating Cart Bar */}
      {cartItemCount > 0 && (
        <div className="mobile-cart-bar">
          <button
            type="button"
            className="mobile-cart-btn"
            onClick={() => setCartOpen(true)}
          >
            <div>
              <strong>
                {cartItemCount} {cartItemCount === 1 ? "item" : "items"} •{" "}
                {formatPaiseToInr(cartSubtotalPaise)}
              </strong>
              {minCartPaise > 0 && cartSubtotalPaise < minCartPaise && (
                <span className="mobile-min-note">
                  Add {formatPaiseToInr(minCartRemaining)} more for min cart
                </span>
              )}
            </div>
            <span className="cta-label">
              {sf.lang === "gu" ? "ચેકઆઉટ →" : sf.lang === "hi" ? "चेकआउट →" : "Checkout →"}
            </span>
          </button>
        </div>
      )}

      {/* Symmetrical Heritage Footer Business Card */}
      <footer className="store-footer">
        <div className="container footer-business-strip">
          <img
            src="/brand/woven-basket.jpg"
            alt="Bajrang Vegetable basket"
            className="footer-basket-thumb"
          />
          <div className="footer-center">
            <strong className="font-display">
              {invocationEn} • {sacredSymbol} • {invocationGu}
            </strong>
            <strong>
              {bizNameGu} • {bizNameEn}
            </strong>
            <p className="muted-sm">{addressGu}</p>
            <p className="muted-sm">{addressEn}</p>
            <p className="footer-contact-line">
              Mobile: {mobileEn} (૯૪૦૮૮૦૨૯૯૯) • WhatsApp: {whatsappEn} (૯૪૦૮૮૦૫૬૬૬) •{" "}
              {instaHandle} • All prices in INR (₹)
            </p>
          </div>
          <img
            src="/brand/woven-basket.jpg"
            alt="Bajrang Vegetable basket"
            className="footer-basket-thumb"
          />
        </div>
      </footer>

      <CartDrawer
        open={cartOpen}
        onClose={() => setCartOpen(false)}
        lang={sf.lang}
        products={sf.products}
        cartItems={sf.cartItems}
        aiSettings={sf.aiSettings}
        orderSettings={sf.orderSettings}
        deliveryZones={sf.deliveryZones}
        fulfilmentSlots={sf.fulfilmentSlots}
        paymentConfig={sf.paymentConfig}
        mutating={sf.mutating}
        onSetQuantity={sf.setItemQuantity}
        onClearCart={sf.clearCart}
        onPlaceOrder={sf.placeOrder}
        onSubmitEvidence={sf.submitPaymentEvidence}
        initialPromoCode={promoToApply.code}
        promoApplySeq={promoToApply.seq}
        onOrderCompletedAndSubmitted={(oid) => {
          setTrackedOrderId(oid);
          setTrackerOpen(true);
        }}
      />

      <OrderTrackerModal
        open={trackerOpen}
        onClose={() => setTrackerOpen(false)}
        businessId={sf.businessId}
        lang={sf.lang}
        myOrders={sf.myOrders}
        myPaymentIntents={sf.myPaymentIntents}
        selectedOrderId={trackedOrderId}
        onSelectOrder={setTrackedOrderId}
        paymentConfig={sf.paymentConfig}
        mutating={sf.mutating}
        onLookupOrder={sf.lookupOrderByNumberAndPin}
        onSubmitEvidence={sf.submitPaymentEvidence}
        onRespondConsent={sf.respondToOrderConsent}
      />
    </div>
  );
};

export default App;
