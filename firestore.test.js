const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_customer_1";
const BOB_UID = "bob_customer_2";
const OWNER_UID = "owner_abdul_1";
const OWNER_EMAIL = "abdulmohidshaikh724@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function ownerDb() {
  return testEnv
    .authenticatedContext(OWNER_UID, {
      email: OWNER_EMAIL,
      email_verified: true,
    })
    .firestore();
}

function validOrderPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    orderNumber: "BM-123456",
    userId: uid,
    customerName: "Alice Customer",
    customerPhone: "+923001234567",
    customerEmail: "alice@example.com",
    fulfilmentType: "DELIVERY",
    deliveryAddressText: "House 12, Latifabad Unit No. 8, Hyderabad",
    deliveryArea: "Latifabad Unit No. 8",
    distanceKm: 0.8,
    items: [
      {
        itemId: "item_biryani_1",
        nameEn: "Sindhi Mutton Biryani",
        nameUr: "سندھی مٹن بریانی",
        unitPricePkr: 900,
        quantity: 1,
        selectedOption: "Medium Spice",
        specialInstructions: "",
      },
    ],
    subtotalPkr: 900,
    discountPkr: 0,
    deliveryFeePkr: 80,
    totalPkr: 980,
    advancePercent: 70,
    advanceAmountPkr: 686,
    remainingAmountPkr: 294,
    remainingPaymentMethod: "Cash to Rider",
    paymentMethod: "JAZZCASH_TRANSFER",
    paymentReference: "JC-445566",
    paymentVerified: false,
    status: "PAYMENT_SUBMITTED",
    customerAcknowledged: false,
    idempotencyKey: "idemp_abc12345",
    whatsappDispatchStatus: "NOT_CONFIGURED",
    whatsappAttempts: 0,
    whatsappLastError: "Pending owner WhatsApp Business API webhook dispatch",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users: denied across all Firestore collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("menu_items").get());
  await assertFails(unauth.collection("public_config").doc("main").get());
  await assertFails(unauth.collection("orders").get());
  await assertFails(unauth.collection("owner_private").doc("settings").get());
  await assertFails(
    unauth.collection("orders").doc("ord_1").set(validOrderPayload(ALICE_UID))
  );
});

test("User profile: valid create/update succeeds, privilege escalation and cross-user fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Khan",
      email: "alice@example.com",
      phoneNumber: "+923001112233",
      phoneVerified: false,
      avatarKey: "avatar_chef",
      photoUri: "",
      boundDeviceId: "dev_1",
      subscriptionTier: "BASIC",
      loyaltyPoints: 0,
      membershipTier: "BRONZE",
      referralCode: "BM-ALICE",
      notifyOrders: true,
      notifyOffers: true,
      notifyRewards: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject creating with tampered loyaltyPoints or VIP tier
  await assertFails(
    bob.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      fullName: "Bob Hack",
      email: "bob@example.com",
      subscriptionTier: "VIP",
      loyaltyPoints: 9999,
      membershipTier: "PLATINUM",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer partial update succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      fullName: "Alice Updated",
      phoneNumber: "+923009998877",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer cannot self-grant points or tier
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      loyaltyPoints: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read fails
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
});

test("Customer subcollections (carts, addresses, favourites, notifications): owner-only isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("carts").doc("cart_1").set({
      name: "Lunch Box",
      items: [{ itemId: "item_1", nameEn: "Biryani", nameUr: "", unitPricePkr: 550, quantity: 2, selectedOption: "", specialInstructions: "" }],
      specialInstructions: "Less spicy",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("addresses").doc("addr_1").set({
      label: "HOME",
      recipientName: "Alice",
      recipientPhone: "+923001112233",
      area: "Latifabad Unit No. 8",
      houseNumber: "House 4",
      street: "Street 2",
      landmark: "Park",
      instructions: "",
      latitude: 25.3792,
      longitude: 68.3683,
      distanceKm: 0.8,
      defaultAddress: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("favourites").doc("item_1").set({
      itemId: "item_1",
      itemName: "Sindhi Mutton Biryani",
      createdAt: now,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("notifications").doc("n_1").set({
      title: "Order Submitted",
      body: "Saved",
      category: "ORDER_SUBMITTED",
      orderId: "ord_1",
      readFlag: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("carts").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("addresses").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("favourites").get());
});

test("Orders: create, query filter, 5-min cancellation window, and fake-status guards", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(
    alice.collection("orders").doc("ord_alice_1").set(validOrderPayload(ALICE_UID))
  );

  // Reject customer faking paymentVerified = true or CONFIRMED status
  await assertFails(
    alice
      .collection("orders")
      .doc("ord_fake_1")
      .set(validOrderPayload(ALICE_UID, { paymentVerified: true }))
  );
  await assertFails(
    alice
      .collection("orders")
      .doc("ord_fake_2")
      .set(validOrderPayload(ALICE_UID, { status: "CONFIRMED" }))
  );

  // Query alignment: filtered succeeds, unfiltered fails
  await assertSucceeds(alice.collection("orders").where("userId", "==", ALICE_UID).get());
  await assertFails(alice.collection("orders").get());
  await assertFails(bob.collection("orders").doc("ord_alice_1").get());

  // Seed confirmed order within 5 minutes -> cancel succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const recentConfirm = new Date(Date.now() - 60 * 1000);
    await ctx
      .firestore()
      .collection("orders")
      .doc("ord_within_5m")
      .set(
        validOrderPayload(ALICE_UID, {
          status: "CONFIRMED",
          paymentVerified: true,
          confirmedAt: recentConfirm,
        })
      );

    const expiredConfirm = new Date(Date.now() - 360 * 1000);
    await ctx
      .firestore()
      .collection("orders")
      .doc("ord_expired_5m")
      .set(
        validOrderPayload(ALICE_UID, {
          status: "CONFIRMED",
          paymentVerified: true,
          confirmedAt: expiredConfirm,
        })
      );
  });

  await assertSucceeds(
    alice.collection("orders").doc("ord_within_5m").update({
      status: "CANCELLED",
      cancellationReason: "Changed mind",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // After 5-minute window, customer cancel MUST fail
  await assertFails(
    alice.collection("orders").doc("ord_expired_5m").update({
      status: "CANCELLED",
      cancellationReason: "Too late",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Customer attaches updated payment proof before verification (Action 3)
  await assertSucceeds(
    alice.collection("orders").doc("ord_alice_1").update({
      paymentReference: "JC-445566-UPDATED",
      paymentProofUri: "content://media/picker/1234",
      status: "PAYMENT_SUBMITTED",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Verified owner confirms & verifies payment, then marks DELIVERED, then customer acknowledges
  const owner = ownerDb();
  await assertSucceeds(
    owner.collection("orders").doc("ord_alice_1").update({
      paymentVerified: true,
      status: "CONFIRMED",
      confirmedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    owner.collection("orders").doc("ord_alice_1").update({
      status: "DELIVERED",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    alice.collection("orders").doc("ord_alice_1").update({
      customerAcknowledged: true,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Reviews, Referrals, and Rider Interest: integrity & anti-self-referral rules", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Review fails without delivered order
  await assertFails(
    alice.collection("reviews").doc("rev_no_order").set({
      userId: ALICE_UID,
      authorName: "Alice",
      itemId: "item_1",
      orderId: "ord_missing",
      rating: 5,
      comment: "Great!",
      hiddenByOwner: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Seed delivered order for Alice -> review succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("orders")
      .doc("ord_delivered")
      .set(validOrderPayload(ALICE_UID, { status: "DELIVERED" }));
  });

  await assertSucceeds(
    alice.collection("reviews").doc("rev_valid").set({
      userId: ALICE_UID,
      authorName: "Alice",
      itemId: "item_1",
      orderId: "ord_delivered",
      rating: 5,
      comment: "Fresh and aromatic!",
      hiddenByOwner: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Self-referral blocked
  await assertFails(
    alice.collection("referrals").doc("ref_self").set({
      referrerUserId: ALICE_UID,
      refereeUserId: ALICE_UID,
      referralCode: "BM-ALICE",
      rewardStatus: "PENDING",
      rewardPoints: 100,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid referral between Bob and Alice succeeds
  await assertSucceeds(
    bob.collection("referrals").doc("ref_ok").set({
      referrerUserId: ALICE_UID,
      refereeUserId: BOB_UID,
      referralCode: "BM-ALICE",
      rewardStatus: "PENDING",
      rewardPoints: 100,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Rider interest form
  await assertSucceeds(
    alice.collection("rider_applications").doc("rider_1").set({
      userId: ALICE_UID,
      applicantName: "Hamza Ali",
      phone: "+923001234567",
      area: "Latifabad Unit No. 7",
      vehicleType: "Motorcycle",
      note: "Available evenings",
      status: "SUBMITTED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bob.collection("rider_applications").doc("rider_1").get());
});

test("Private Owner Isolation: verified owner allowed; customers and unverified spoof rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofOwner = testEnv
    .authenticatedContext("spoof_1", {
      email: OWNER_EMAIL,
      email_verified: false,
    })
    .firestore();
  const owner = ownerDb();
  const now = new Date(Date.now() - 2000);

  const privatePayload = {
    ownerWhatsappNumber: "+923001234567",
    whatsappWebhookUrl: "https://example.com/whatsapp-hook",
    whatsappConfigured: true,
    jazzcashAccountTitle: "Abdul Mohid",
    jazzcashAccountNumber: "03001234567",
    easypaisaAccountTitle: "Abdul Mohid",
    easypaisaAccountNumber: "03001234567",
    bankIban: "PK00MEZN0000000000000000",
    bankName: "Meezan Bank",
    updatedAt: now,
  };

  await assertFails(alice.collection("owner_private").doc("settings").set(privatePayload));
  await assertFails(spoofOwner.collection("owner_private").doc("settings").set(privatePayload));
  await assertSucceeds(owner.collection("owner_private").doc("settings").set(privatePayload));

  await assertFails(alice.collection("owner_private").doc("settings").get());
  await assertFails(spoofOwner.collection("owner_private").doc("settings").get());
  await assertSucceeds(owner.collection("owner_private").doc("settings").get());

  // Verified owner can list all orders and manage menu items
  await assertSucceeds(owner.collection("orders").get());
  await assertSucceeds(
    owner.collection("menu_items").doc("item_new").set({
      nameEn: "Reshmi Kabab",
      nameUr: "ریشمی کباب",
      descriptionEn: "Tender chicken kabab",
      descriptionUr: "نرم چکن کباب",
      categoryId: "cat_bbq",
      pricePkr: 650,
      originalPricePkr: 700,
      foodType: "NON_VEG",
      ingredients: "Chicken, cream, spices",
      allergens: "Dairy",
      keywords: ["kabab", "bbq"],
      customOptions: ["Mild", "Spicy"],
      imageKey: "bbq",
      imageUrl: "",
      available: true,
      featured: true,
      popular: false,
      promoBadge: "NEW",
      popularityScore: 100,
      ratingAvg: 4.8,
      ratingCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});
