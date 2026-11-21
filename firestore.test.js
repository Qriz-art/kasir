const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_store_owner";
const BOB_UID = "bob_other_owner";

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

test("Unauthenticated user cannot read or write any KasirKita collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("products").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("store_settings")
      .doc("default")
      .set({
        userId: ALICE_UID,
        storeName: "Toko Gelap",
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
});

test("Store settings: owner can create and update store name, non-owner denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const settingsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("store_settings")
    .doc("default");

  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      storeName: "Warung Kopi Nusantara",
      storeAddress: "Jl. Merdeka No. 12",
      storePhone: "081234567890",
      receiptFooter: "Terima kasih sudah mampir!",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update of storeName & updatedAt succeeds
  await assertSucceeds(
    settingsRef.update({
      storeName: "Kedai Kopi Maju",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    settingsRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field
  await assertFails(
    settingsRef.update({
      storeName: "Hack",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("store_settings")
      .doc("default")
      .get()
  );
});

test("Products: owner can create, list, restock/update, and delete; invalid payloads rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const productsCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("products");

  await assertSucceeds(
    productsCol.doc("prod_kopi").set({
      userId: ALICE_UID,
      name: "Kopi Susu Gula Aren",
      category: "Minuman",
      unit: "cup",
      costPrice: 8000,
      sellPrice: 18000,
      stock: 25,
      minStock: 5,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner list query succeeds even without secondary filter
  await assertSucceeds(productsCol.get());

  // Partial stock update succeeds
  await assertSucceeds(
    productsCol.doc("prod_kopi").update({
      stock: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Negative stock rejected
  await assertFails(
    productsCol.doc("prod_kopi").update({
      stock: -1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // @DocumentId `id` field inside payload rejected
  await assertFails(
    productsCol.doc("prod_2").set({
      id: "prod_2",
      userId: ALICE_UID,
      name: "Teh Tarik",
      category: "Minuman",
      unit: "cup",
      costPrice: 5000,
      sellPrice: 12000,
      stock: 10,
      minStock: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    productsCol.doc("prod_3").set({
      userId: ALICE_UID,
      name: "Roti Bakar",
      category: "Makanan",
      unit: "porsi",
      costPrice: 7000,
      sellPrice: 15000,
      stock: 10,
      minStock: 2,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Cross-user list & write denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("products").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("products")
      .doc("prod_kopi")
      .delete()
  );
});

test("Transactions and Stock Movements: valid immutable ledger creation succeeds; updates denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions")
    .doc("tx_001");

  await assertSucceeds(
    txRef.set({
      userId: ALICE_UID,
      invoiceNumber: "INV-20261121-001",
      storeNameSnapshot: "Warung Kopi Nusantara",
      items: [
        {
          productId: "prod_kopi",
          productName: "Kopi Susu Gula Aren",
          unit: "cup",
          quantity: 2,
          unitCost: 8000,
          unitPrice: 18000,
          subtotal: 36000,
        },
      ],
      totalAmount: 36000,
      totalCost: 16000,
      profit: 20000,
      paymentMethod: "TUNAI",
      amountPaid: 50000,
      changeAmount: 14000,
      customerName: "Budi",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Transaction update denied (immutable ledger)
  await assertFails(
    txRef.update({
      totalAmount: 1000,
    })
  );

  // Invalid payment method rejected
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_002")
      .set({
        userId: ALICE_UID,
        invoiceNumber: "INV-002",
        storeNameSnapshot: "Toko",
        items: [{ productId: "p1", productName: "A", quantity: 1 }],
        totalAmount: 1000,
        totalCost: 500,
        profit: 500,
        paymentMethod: "CRYPTO",
        amountPaid: 1000,
        changeAmount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Stock movement creation succeeds
  const moveRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("stock_movements")
    .doc("move_001");

  await assertSucceeds(
    moveRef.set({
      userId: ALICE_UID,
      productId: "prod_kopi",
      productName: "Kopi Susu Gula Aren",
      movementType: "IN",
      quantityDelta: 20,
      stockAfter: 45,
      unitCost: 8000,
      note: "Restok Supplier Pagi",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Stock movement update denied
  await assertFails(moveRef.update({ quantityDelta: 99 }));
});
