import React, { useMemo, useState } from "react";
import {
  AlertTriangle,
  Leaf,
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
  const [promoToApply, setPromoToApply] = useState<string>("");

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

  return (
    <div className="app-shell">
      {/* Top Sticky Navbar */}
      <header className="topbar">
        <div className="container topbar-inner">
          <div className="brand-block">
            <div className="brand-logo">
              <Leaf size={20} />
            </div>
            <div>
              <h1>{sf.storeDirectory.gujaratiBusinessName || "બજરંગ વેજીટબલ"}</h1>
              <span className="brand-sub">
                {sf.storeDirectory.businessName || "BAJRANG VEGETABLE"} •{" "}
                {sf.orderSettings.storeHoursSummary}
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
                {sf.lang === "gu" ? "ઓર્ડર" : "Orders"}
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
                {cartItemCount > 0 ? formatPaiseToInr(cartSubtotalPaise) : "Cart"}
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
                : "Storefront Temporarily Paused"}
            </h2>
            <p>
              {sf.lang === "gu"
                ? sf.aiSettings.maintenanceMessageGu
                : sf.aiSettings.maintenanceMessageEn}
            </p>
            <div className="chip-row" style={{ justifyContent: "center", marginTop: 12 }}>
              {sf.storeDirectory.mobile && (
                <a href={`tel:${sf.storeDirectory.mobile}`} className="btn-primary btn-sm">
                  <Phone size={14} />
                  <span>Call {sf.storeDirectory.mobile}</span>
                </a>
              )}
              <button
                type="button"
                className="btn-outline btn-sm"
                onClick={() => setTrackerOpen(true)}
              >
                Track Existing Order
              </button>
            </div>
          </section>
        ) : (
          <>
            {/* Hero Banner */}
            <section className="hero-banner">
              <div className="hero-copy">
                <span className="hero-pill">
                  <Sparkles size={14} />
                  <span>
                    {sf.aiSettings.minimumCartValuePaise > 0
                      ? `Min Order ${formatPaiseToInr(sf.aiSettings.minimumCartValuePaise)}`
                      : sf.lang === "gu"
                      ? "રોજિંદા તાજા શાકભાજી અને ફળો"
                      : "Fresh Daily Harvest"}
                  </span>
                </span>
                <h2>
                  {sf.lang === "gu"
                    ? sf.aiSettings.heroBannerHeadlineGu
                    : sf.aiSettings.heroBannerHeadlineEn}
                </h2>
                <p>
                  {sf.lang === "gu"
                    ? sf.aiSettings.heroBannerSubtextGu
                    : sf.aiSettings.heroBannerSubtextEn}
                </p>
              </div>
              <div className="hero-stats">
                <div className="stat-box">
                  <strong>{filteredProducts.length}</strong>
                  <span>{sf.lang === "gu" ? "વસ્તુઓ" : "Items Live"}</span>
                </div>
                <div className="stat-box">
                  <strong>{activeOffers.length}</strong>
                  <span>{sf.lang === "gu" ? "ઓફર" : "Active Deals"}</span>
                </div>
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
                            setPromoToApply(offer.promoCode);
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
                        ? "શોધો: ટમેટા, બટાકા, કાંદા, કેરી..."
                        : sf.lang === "hi"
                        ? "खोजें: टमाटर, आलू, प्याज..."
                        : "Search tomato, potato, mango, leafy..."
                    }
                    className="search-input"
                  />
                </div>
              )}

              <div className="controls-row">
                {sf.aiSettings.enableProductTypeFilter && (
                  <div className="chip-row">
                    {[
                      ["ALL", sf.lang === "gu" ? "બધું" : "All"],
                      ["VEGETABLE", sf.lang === "gu" ? "શાકભાજી" : "Vegetables"],
                      ["FRUIT", sf.lang === "gu" ? "ફળો" : "Fruits"],
                      ["LEAFY", sf.lang === "gu" ? "પાંદડાવાળા" : "Leafy"],
                      ["SEASONAL", sf.lang === "gu" ? "મોસમી" : "Seasonal"],
                    ].map(([typeKey, label]) => (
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
                    <option value="RECOMMENDED">Popular &amp; Fresh</option>
                    <option value="PRICE_ASC">Price: Low to High</option>
                    <option value="PRICE_DESC">Price: High to Low</option>
                    <option value="IN_STOCK">Highest Stock First</option>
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
                    {sf.lang === "gu" ? "બધી કેટેગરી" : "All Categories"}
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
                  Reset Filters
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
              {sf.aiSettings.minimumCartValuePaise > 0 &&
                cartSubtotalPaise < sf.aiSettings.minimumCartValuePaise && (
                  <span className="mobile-min-note">
                    Add{" "}
                    {formatPaiseToInr(
                      sf.aiSettings.minimumCartValuePaise - cartSubtotalPaise
                    )}{" "}
                    more for min cart
                  </span>
                )}
            </div>
            <span className="cta-label">Checkout →</span>
          </button>
        </div>
      )}

      <footer className="store-footer">
        <div className="container footer-inner">
          <div>
            <strong>
              {sf.storeDirectory.gujaratiBusinessName} • {sf.storeDirectory.businessName}
            </strong>
            <p className="muted-sm">
              {sf.lang === "gu"
                ? sf.storeDirectory.gujaratiAddress
                : sf.storeDirectory.englishAddress}
            </p>
          </div>
          <div className="muted-sm">
            WhatsApp / Phone: {sf.storeDirectory.mobile} • All prices in INR (₹)
          </div>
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
        initialPromoCode={promoToApply}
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
