const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "admin";
const BIZ_ID = "biz_bajrang_admin";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 1000) {
  return new Date(Date.now() - msOffset);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedBusiness() {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("businesses").doc(BIZ_ID).set({
      businessName: "BAJRANG VEGETABLE",
      legalName: "Bajrang Vegetable & Fruits",
      slug: "bajrang-vegetable",
      status: "ACTIVE",
      ownerUserId: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("businesses").doc(BIZ_ID).collection("memberships").doc(OWNER_UID).set({
      businessId: BIZ_ID,
      userId: OWNER_UID,
      role: "OWNER",
      permissionOverrides: {},
      membershipStatus: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("businesses").doc(BIZ_ID).collection("categories").doc("cat_daily").set({
      businessId: BIZ_ID,
      parentCategoryId: "",
      nameEn: "Daily Vegetables",
      nameGu: "રોજિંદા શાકભાજી",
      nameHi: "दैनिक सब्जियाँ",
      slug: "daily-vegetables",
      description: "Daily kitchen vegetables",
      imageUrl: "",
      iconName: "eco",
      displayOrder: 1,
      isActive: true,
      isFeatured: true,
      websiteVisibility: "VISIBLE",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

function sampleProductDoc(overrides = {}) {
  const ts = pastDate(1500);
  return {
    businessId: BIZ_ID,
    sku: "BV-0001",
    slug: "potato",
    originalCatalogueNumber: 1,
    catalogueSourceName: "Bataka",
    canonicalName: "Potato",
    brand: "",
    productType: "ROOT",
    categoryId: "cat_daily",
    subcategoryId: "",
    nameEn: "Potato",
    nameGu: "બટાકા",
    nameHi: "आलू",
    shortDescEn: "Fresh farm potato",
    shortDescGu: "",
    shortDescHi: "",
    fullDescEn: "",
    fullDescGu: "",
    fullDescHi: "",
    searchAliases: ["bataka", "aloo", "batata"],
    normalizedSearchTokens: ["potato", "bataka", "aloo"],
    baseStockUnit: "kg",
    saleOptions: [
      {
        id: "opt_1kg",
        optionName: "1 kg",
        unitCode: "kg",
        baseUnitConversion: 1.0,
        quantityStep: 1.0,
        minimumSaleQty: 1.0,
        maximumSaleQty: 25.0,
        regularPricePaise: 4500,
        sellingPricePaise: 4000,
        promoPricePaise: 0,
        promoStartMs: 0,
        promoEndMs: 0,
        isDefault: true,
        isActive: true,
      },
    ],
    minSellingPricePaise: 4000,
    trackInventory: true,
    allowBackorder: false,
    onHandQuantity: 50,
    reservedQuantity: 0,
    availableQuantity: 50,
    lowStockThreshold: 10,
    isFeatured: false,
    isActive: true,
    needsReview: false,
    reviewNote: "",
    publicationStatus: "DRAFT",
    websiteVisibility: "HIDDEN",
    visibleFromMs: 0,
    visibleUntilMs: 0,
    sortOrder: 1,
    version: 1,
    primaryImageId: "med_1",
    primaryImageDataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    galleryMediaIds: ["med_1"],
    createdBy: OWNER_UID,
    updatedBy: OWNER_UID,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Default admin bootstrap, publicStore, and unknown collections deny catch-all", async () => {
  const clientDb = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(1000);

  // Unknown collection denied
  await assertFails(clientDb.collection("arbitraryUnknown").doc("doc1").set({ hello: "world" }));
  await assertFails(clientDb.collection("arbitraryUnknown").get());

  // Bootstrap business + owner profile + membership succeeds without Google Auth
  await assertSucceeds(
    clientDb.collection("businesses").doc(BIZ_ID).set({
      businessName: "BAJRANG VEGETABLE",
      legalName: "Bajrang Vegetable & Fruits",
      slug: "bajrang-vegetable",
      status: "ACTIVE",
      ownerUserId: OWNER_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    clientDb.collection("businesses").doc(BIZ_ID).collection("profiles").doc(OWNER_UID).set({
      userId: OWNER_UID,
      businessId: BIZ_ID,
      fullName: "Store Owner",
      email: "admin@bajrangvegetable.local",
      mobileNumber: "9408802999",
      avatarUrl: "",
      accountStatus: "ACTIVE",
      operatorUsername: "admin",
      operatorPasscodeHash: "a".repeat(64),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    clientDb.collection("publicStore").doc("bajrang-vegetable").set({
      businessId: BIZ_ID,
      storeSlug: "bajrang-vegetable",
      businessName: "BAJRANG VEGETABLE",
      updatedAt: ts,
    })
  );

  // Listing pendingInvites by invitedByUserId and email succeeds
  await assertSucceeds(
    clientDb.collection("pendingInvites").where("invitedByUserId", "==", OWNER_UID).get()
  );
  await assertSucceeds(
    clientDb.collection("pendingInvites").where("email", "==", "staff@example.com").get()
  );

  // Listing businesses, userDirectory, or deleting business is denied
  await assertFails(clientDb.collection("businesses").get());
  await assertFails(clientDb.collection("userDirectory").get());
  await assertFails(clientDb.collection("businesses").doc(BIZ_ID).delete());
});

test("Public projection blocks DRAFT/HIDDEN/unimaged items and optimistic concurrency version is enforced", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();

  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("publicCatalog").doc("prod_1").set(
      sampleProductDoc({ publicationStatus: "DRAFT", websiteVisibility: "HIDDEN" })
    )
  );
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_no_img").set(
      sampleProductDoc({ publicationStatus: "PUBLISHED", websiteVisibility: "VISIBLE", primaryImageDataUri: "" })
    )
  );

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_1").set(
      sampleProductDoc({ publicationStatus: "PUBLISHED", websiteVisibility: "VISIBLE" })
    )
  );
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("publicCatalog").doc("prod_1").set(
      sampleProductDoc({ publicationStatus: "PUBLISHED", websiteVisibility: "VISIBLE" })
    )
  );

  // Stale version update rejected; incrementing version accepted
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_1").update({
      nameEn: "Stale Edit",
      version: 1,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_1").update({
      nameEn: "Updated Potato",
      version: 2,
      updatedAt: pastDate(300),
    })
  );
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("products").doc("prod_1").delete());
});

test("Immutable ledgers (priceHistory, inventoryMovements, auditLogs) are strictly append-only", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(500);

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("priceHistory").doc("ph_1").set({
      businessId: BIZ_ID,
      productId: "prod_1",
      productName: "Potato",
      sku: "BV-0001",
      saleOptionId: "opt_1",
      optionName: "1 kg",
      oldRegularPricePaise: 4000,
      newRegularPricePaise: 4500,
      oldSellingPricePaise: 3500,
      newSellingPricePaise: 4000,
      changeReason: "Market update",
      changedBy: OWNER_UID,
      changedByName: "Store Owner",
      createdAt: ts,
    })
  );
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("priceHistory").doc("ph_1").update({ changeReason: "Tamper" }));
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("priceHistory").doc("ph_1").delete());

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("inventoryMovements").doc("mov_1").set({
      businessId: BIZ_ID,
      productId: "prod_1",
      productName: "Potato",
      sku: "BV-0001",
      movementType: "STOCK_ADDITION",
      quantityDelta: 20,
      previousQuantity: 10,
      resultingQuantity: 30,
      stockUnit: "kg",
      adjustmentReason: "Morning mandi arrival",
      performedBy: OWNER_UID,
      performedByName: "Store Owner",
      createdAt: ts,
    })
  );
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("inventoryMovements").doc("mov_1").delete());
});

test("Strict payment-order separation & atomic unique confirmedTransactions lock", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(500);

  // Order cannot enter PREPARING while paymentStatus != VERIFIED
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("orders").doc("ord_1").set({
      businessId: BIZ_ID,
      orderNumber: "BV-2026-0001",
      customerId: "cust_1",
      customerUserId: "cust_1",
      customerName: "Asha Mehta",
      customerMobile: "9876543210",
      fulfilmentType: "PICKUP",
      orderStatus: "PENDING_PAYMENT",
      paymentStatus: "AWAITING_EVIDENCE",
      subtotalPaise: 50000,
      deliveryFeePaise: 0,
      discountPaise: 0,
      taxPaise: 0,
      grandTotalPaise: 50000,
      verifiedPaidPaise: 0,
      balanceDuePaise: 50000,
      currency: "INR",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("orders").doc("ord_1").update({
      orderStatus: "PREPARING",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("orders").doc("ord_1").update({
      orderStatus: "PREPARING",
      paymentStatus: "VERIFIED",
      verifiedPaidPaise: 50000,
      balanceDuePaise: 0,
      updatedAt: pastDate(200),
    })
  );

  // Atomic transaction lock cannot be updated or deleted once written
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("confirmedTransactions").doc("REF_412345678901").set({
      businessId: BIZ_ID,
      normalizedReference: "412345678901",
      paymentIntentId: "intent_1",
      submissionId: "sub_1",
      orderReference: "BV-ORD-1001",
      confirmedAmountPaise: 50000,
      confirmationId: "conf_1",
      confirmedBy: OWNER_UID,
      confirmedAt: ts,
    })
  );
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("confirmedTransactions").doc("REF_412345678901").update({
      paymentIntentId: "intent_other",
    })
  );
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("confirmedTransactions").doc("REF_412345678901").delete()
  );
});

test("Customer cart, preferences, and supportHandoffs work without Google Auth while forbidding enumeration/deletion", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();
  const custUid = "cust_device_abc123";
  const ts = pastDate(300);

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("customerPreferences").doc(custUid).set({
      businessId: BIZ_ID,
      customerUserId: custUid,
      preferredLanguage: "gu",
      savedCustomerName: "Kiran Patel",
      savedCustomerMobile: "9876543210",
      savedDefaultAddress: "Vastral, Ahmedabad",
      shoppingListItems: [{ id: "sl_1", noteText: "Potato 2kg", matchedProductId: "", preferredSaleOptionId: "", preferredQuantity: 1, checked: false, addedAtMs: 1000 }],
      updatedAt: ts,
    })
  );
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("customerPreferences").get());
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("carts").get());

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("supportHandoffs").doc("sup_1").set({
      businessId: BIZ_ID,
      customerUserId: custUid,
      customerName: "Kiran Patel",
      customerMobile: "9876543210",
      languageCode: "gu",
      issueSummary: "Check tomato freshness before pickup",
      orderId: "ord_100",
      orderNumber: "BV-2026-000100",
      category: "ORDER_STATUS",
      replies: [],
      staffResponseNote: "",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(db.collection("businesses").doc(BIZ_ID).collection("supportHandoffs").doc("sup_1").delete());
});

test("Website configuration (aiSettings/primary) and discount-bounded web orders enforce strict rules", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(300);

  // Reject negative minimum cart or arbitrary settingId
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("aiSettings").doc("other").set({
      businessId: BIZ_ID,
      websiteEnabled: true,
      updatedAt: ts,
    })
  );
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("aiSettings").doc("primary").set({
      businessId: BIZ_ID,
      websiteEnabled: true,
      minimumCartValuePaise: -500,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("aiSettings").doc("primary").set({
      businessId: BIZ_ID,
      websiteEnabled: true,
      websiteUrl: "https://bajrangvegetablestore.vercel.app",
      minimumCartValuePaise: 14900,
      showInventoryOnWebsite: true,
      showExactStockCountOnWebsite: true,
      showLowStockBadgeOnWebsite: true,
      enableCategoryFilter: true,
      offers: [
        {
          id: "off_1",
          titleEn: "10% Fresh Deal",
          promoCode: "FRESH10",
          discountType: "PERCENT",
          discountValue: 10,
          minCartPaise: 14900,
          active: true,
        },
      ],
      updatedAt: ts,
    })
  );

  // Reject order with discount exceeding subtotal
  await assertFails(
    db.collection("businesses").doc(BIZ_ID).collection("orders").doc("ord_bad_disc").set({
      businessId: BIZ_ID,
      orderNumber: "BV-2026-0099",
      customerId: "cust_web_1",
      customerUserId: "web_123",
      customerName: "Ramesh Patel",
      customerMobile: "9876543210",
      fulfilmentType: "PICKUP",
      orderStatus: "PENDING_PAYMENT",
      paymentStatus: "AWAITING_EVIDENCE",
      subtotalPaise: 10000,
      deliveryFeePaise: 0,
      discountPaise: 15000,
      taxPaise: 0,
      grandTotalPaise: 100,
      verifiedPaidPaise: 0,
      balanceDuePaise: 100,
      currency: "INR",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Website end-to-end checkout reserves stock on both products & publicCatalog, uploads UPI proof, and responds to consent", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(500);
  const webUid = "web_cust_998877";
  const prodId = "prod_potato_e2e";
  const orderId = "ord_web_e2e_1";
  const intentId = "pi_web_e2e_1";

  // Seed published product + publicCatalog + slot + counter + payment config
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("products").doc(prodId).set(
      sampleProductDoc({
        publicationStatus: "PUBLISHED",
        websiteVisibility: "VISIBLE",
        onHandQuantity: 25,
        reservedQuantity: 0,
        availableQuantity: 25,
        version: 1,
      })
    )
  );
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("publicCatalog").doc(prodId).set(
      sampleProductDoc({
        publicationStatus: "PUBLISHED",
        websiteVisibility: "VISIBLE",
        onHandQuantity: 25,
        reservedQuantity: 0,
        availableQuantity: 25,
        version: 1,
      })
    )
  );
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("fulfilmentSlots").doc("slot_morning").set({
      businessId: BIZ_ID,
      dateIso: "2026-12-30",
      windowLabel: "08:00 AM - 10:00 AM",
      fulfilmentType: "PICKUP",
      maxOrders: 15,
      reservedOrders: 0,
      active: true,
      updatedAt: ts,
    })
  );

  // Save cart from website
  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("carts").doc(webUid).set({
      businessId: BIZ_ID,
      customerUserId: webUid,
      preferredLanguage: "gu",
      items: [{ productId: prodId, saleOptionId: "opt_1kg", quantity: 2 }],
      updatedAt: ts,
    })
  );

  // Transaction mimicking website placeOrder() updating both products & publicCatalog
  await assertSucceeds(
    db.runTransaction(async (tx) => {
      const counterRef = db.collection("businesses").doc(BIZ_ID).collection("orderCounters").doc("year_2026");
      const slotRef = db.collection("businesses").doc(BIZ_ID).collection("fulfilmentSlots").doc("slot_morning");
      const masterRef = db.collection("businesses").doc(BIZ_ID).collection("products").doc(prodId);
      const pubRef = db.collection("businesses").doc(BIZ_ID).collection("publicCatalog").doc(prodId);
      const [counterSnap, slotSnap, masterSnap, pubSnap] = await Promise.all([
        tx.get(counterRef),
        tx.get(slotRef),
        tx.get(masterRef),
        tx.get(pubRef),
      ]);
      const nextSeq = (counterSnap.exists ? counterSnap.data().lastSequence : 0) + 1;
      const mData = masterSnap.data();
      const pData = pubSnap.data();

      tx.set(counterRef, { businessId: BIZ_ID, year: 2026, lastSequence: nextSeq, updatedAt: ts });
      tx.update(slotRef, { reservedOrders: slotSnap.data().reservedOrders + 1, updatedAt: ts });
      tx.update(masterRef, {
        reservedQuantity: mData.reservedQuantity + 2,
        availableQuantity: mData.onHandQuantity - 2,
        version: mData.version + 1,
        updatedBy: webUid,
        updatedAt: ts,
      });
      tx.update(pubRef, {
        reservedQuantity: pData.reservedQuantity + 2,
        availableQuantity: pData.onHandQuantity - 2,
        version: pData.version + 1,
        updatedBy: webUid,
        updatedAt: ts,
      });
      tx.set(db.collection("businesses").doc(BIZ_ID).collection("customers").doc("cust_web_1"), {
        businessId: BIZ_ID,
        userId: webUid,
        fullName: "Kiran Patel",
        mobile: "9876543210",
        totalOrders: 1,
        updatedAt: ts,
      });
      tx.set(db.collection("businesses").doc(BIZ_ID).collection("orders").doc(orderId), {
        businessId: BIZ_ID,
        orderNumber: "BV-2026-000001",
        customerId: "cust_web_1",
        customerUserId: webUid,
        customerName: "Kiran Patel",
        customerMobile: "9876543210",
        fulfilmentType: "PICKUP",
        orderStatus: "PENDING_PAYMENT",
        paymentStatus: "AWAITING_EVIDENCE",
        paymentIntentId: intentId,
        subtotalPaise: 8000,
        deliveryFeePaise: 0,
        discountPaise: 800,
        appliedPromoCode: "FRESH10",
        taxPaise: 0,
        grandTotalPaise: 7200,
        verifiedPaidPaise: 0,
        balanceDuePaise: 7200,
        currency: "INR",
        hasPendingCustomerApproval: false,
        version: 1,
        createdAt: ts,
        updatedAt: ts,
      });
      tx.set(
        db.collection("businesses").doc(BIZ_ID).collection("orders").doc(orderId).collection("orderItems").doc("oi_1"),
        { businessId: BIZ_ID, orderId, productId: prodId, quantityRequested: 2, lineTotalPaise: 8000 }
      );
      tx.set(db.collection("businesses").doc(BIZ_ID).collection("orderReservations").doc(orderId), {
        businessId: BIZ_ID,
        orderId,
        orderNumber: "BV-2026-000001",
        status: "PAYMENT_PENDING",
        expiresAtMs: Date.now() + 1800000,
        createdAt: ts,
        updatedAt: ts,
      });
      tx.set(db.collection("businesses").doc(BIZ_ID).collection("paymentIntents").doc(intentId), {
        businessId: BIZ_ID,
        orderId,
        orderReference: "BV-2026-000001",
        orderStatus: "PENDING_PAYMENT",
        customerUserId: webUid,
        expectedAmountPaise: 7200,
        currency: "INR",
        merchantQrVersionId: "qr_v1",
        expectedMerchantName: "Divyansh Kashyap",
        expectedMerchantVpa: "merchant@upi",
        status: "AWAITING_EVIDENCE",
        retryCount: 0,
        createdAt: ts,
        updatedAt: ts,
      });
      tx.set(
        db.collection("businesses").doc(BIZ_ID).collection("orders").doc(orderId).collection("orderEvents").doc("evt_1"),
        { businessId: BIZ_ID, orderId, action: "WEB_ORDER_CREATED_AND_STOCK_RESERVED", createdAt: ts }
      );
      tx.set(db.collection("businesses").doc(BIZ_ID).collection("carts").doc(webUid), {
        businessId: BIZ_ID,
        customerUserId: webUid,
        items: [],
        updatedAt: ts,
      });
    })
  );

  // Batch mimicking website submitPaymentEvidence()
  const subBatch = db.batch();
  subBatch.set(db.collection("businesses").doc(BIZ_ID).collection("paymentSubmissions").doc("sub_1"), {
    businessId: BIZ_ID,
    paymentIntentId: intentId,
    orderReference: "BV-2026-000001",
    customerUserId: webUid,
    expectedAmountPaise: 7200,
    claimedAmountPaise: 7200,
    screenshotSha256: "b".repeat(64),
    screenshotPerceptualHash: "0123456789abcdef",
    originalEvidenceDataUri: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    submissionStatus: "EVIDENCE_SUBMITTED",
    riskLevel: "MEDIUM",
    createdAt: ts,
    updatedAt: ts,
  });
  subBatch.update(db.collection("businesses").doc(BIZ_ID).collection("paymentIntents").doc(intentId), {
    status: "EVIDENCE_SUBMITTED",
    orderStatus: "PAYMENT_REVIEW",
    latestSubmissionId: "sub_1",
    retryCount: 1,
    updatedAt: pastDate(100),
  });
  subBatch.update(db.collection("businesses").doc(BIZ_ID).collection("orders").doc(orderId), {
    paymentStatus: "PAYMENT_REVIEW",
    orderStatus: "PAYMENT_REVIEW",
    version: 2,
    updatedBy: webUid,
    updatedAt: pastDate(100),
  });
  subBatch.update(db.collection("businesses").doc(BIZ_ID).collection("orderReservations").doc(orderId), {
    status: "PAYMENT_REVIEW",
    updatedAt: pastDate(100),
  });
  subBatch.set(db.collection("businesses").doc(BIZ_ID).collection("paymentNotifications").doc("notif_1"), {
    businessId: BIZ_ID,
    submissionId: "sub_1",
    notificationType: "NEW_SUBMISSION",
    read: false,
    createdAt: pastDate(100),
  });
  await assertSucceeds(subBatch.commit());
});

test("Business settings accepts sacred invocation fields and publicCatalog accepts CDN image URLs", async () => {
  await seedBusiness();
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate(500);

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("settings").doc("primary").set({
      businessId: BIZ_ID,
      businessName: "BAJRANG VEGETABLE",
      gujaratiBusinessName: "બજરંગ વેજીટેબલ",
      mobile: "9408802999",
      whatsapp: "9408805666",
      instagram: "@bajrangvegetable",
      englishAddress: "22-23, Swaminarayan Park, Narayan Chowk, Opp. Karnawati Meghamall, Vastral, Ahmedabad.",
      gujaratiAddress: "૨૨-૨૩, સ્વામિનારાયણ પાર્ક, નારાયણ ચોક, કર્ણાવતી મેગામોલની સામે, વસ્ત્રાલ, અમદાવાદ.",
      logoUrl: "",
      invocationEn: "|| Shree Ganeshay Namah ||",
      invocationGu: "।। શ્રી ગણેશાય નમઃ ।।",
      sacredSymbol: "|| 卐 ||",
      timezone: "Asia/Kolkata",
      preferredLanguage: "en_gu",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    db.collection("businesses").doc(BIZ_ID).collection("publicCatalog").doc("prod_bv_0001").set(
      sampleProductDoc({
        publicationStatus: "PUBLISHED",
        websiteVisibility: "VISIBLE",
        primaryImageDataUri: "https://bajrangvegetablestore.vercel.app/produce/bv-0001.jpg",
      })
    )
  );
});

