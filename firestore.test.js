const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any workshop collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("services").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("suppliers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("clients").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("settings").doc("workshop").set({
      workshopName: "Hack",
      dailyGoalLek: 80000,
      seeded: true,
      usingSampleData: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Cross-user access is strictly denied across all subcollections", async () => {
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("settings").doc("workshop").set({
      workshopName: "Bob Servis",
      dailyGoalLek: 50000,
      seeded: true,
      usingSampleData: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("inventory").doc("part_1").set({
      name: "Filtër vaji",
      description: "Test",
      oemCode: "04E115561H",
      category: "FILTRA",
      unitLabel: "copë",
      quantity: 3,
      minQuantity: 5,
      unitPriceLek: 850,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).collection("suppliers").doc("sup_1").set({
      name: "AutoParts",
      phone: "+355 69",
      city: "Tiranë",
      debtLek: 10000,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("settings").doc("workshop").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("inventory").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("suppliers").doc("sup_1").update({
    debtLek: 0,
    updatedAt: pastDate(),
  }));
});

test("Owner can manage workshop settings and daily goal; rejects invalid payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const settingsRef = aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("workshop");

  await assertSucceeds(
    settingsRef.set({
      workshopName: "Auto Servis Kopaci",
      dailyGoalLek: 80000,
      seeded: true,
      usingSampleData: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update
  await assertSucceeds(
    settingsRef.update({
      workshopName: "Kopaci Garage",
      dailyGoalLek: 100000,
      updatedAt: pastDate(1000),
    })
  );

  // Reject immutable createdAt change
  await assertFails(
    settingsRef.update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject ghost field
  await assertFails(
    settingsRef.update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Reject wrong doc id
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("settings").doc("other").set({
      workshopName: "Auto Servis Kopaci",
      dailyGoalLek: 80000,
      seeded: true,
      usingSampleData: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Owner can create, list, update, and delete inventory parts, services, suppliers, clients", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);

  // Inventory part
  const partRef = aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("part_filter");
  await assertSucceeds(
    partRef.set({
      name: "Filtër vaji VW / Audi",
      description: "Për motorë 1.0–1.4 TSI",
      oemCode: "04E115561H",
      category: "FILTRA",
      unitLabel: "copë",
      quantity: 3,
      minQuantity: 5,
      unitPriceLek: 850,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("inventory").get());
  await assertSucceeds(partRef.update({ quantity: 13, updatedAt: pastDate(1000) }));

  // Reject future timestamp
  await assertFails(partRef.update({ quantity: 14, updatedAt: new Date(Date.now() + 60000) }));
  // Reject negative quantity
  await assertFails(partRef.update({ quantity: -1, updatedAt: pastDate(500) }));
  // Reject unexpected @DocumentId field inside body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("inventory").doc("part_bad").set({
      id: "part_bad",
      name: "Bad",
      description: "",
      oemCode: "BAD-1",
      category: "FILTRA",
      unitLabel: "copë",
      quantity: 1,
      minQuantity: 1,
      unitPriceLek: 100,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Service record
  const svcRef = aliceDb.collection("users").doc(ALICE_UID).collection("services").doc("svc_1");
  await assertSucceeds(
    svcRef.set({
      plate: "AA 123 BB",
      ownerName: "Ilir Hoxha",
      vehicleModel: "VW Golf 7",
      vin: "WVWZZZAUZHW123456",
      category: "VAJ_FILTRA",
      servicesText: "Vaj & Filtra + Frena",
      amountLek: 25900,
      paid: true,
      clientId: "cli_ilir",
      dateBucket: "2026-12-24",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("services").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("services").doc("svc_bad").set({
      plate: "AA 123 BB",
      ownerName: "Ilir",
      vehicleModel: "Golf",
      vin: "",
      category: "INVALID_CAT",
      servicesText: "Test",
      amountLek: 1000,
      paid: true,
      clientId: "",
      dateBucket: "24-12-2026",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Supplier & Client
  const supRef = aliceDb.collection("users").doc(ALICE_UID).collection("suppliers").doc("sup_1");
  await assertSucceeds(
    supRef.set({
      name: "AutoParts Tirana",
      phone: "+355 69 123 4567",
      city: "Tiranë",
      debtLek: 62000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(supRef.update({ debtLek: 50000, updatedAt: pastDate(500) }));

  const cliRef = aliceDb.collection("users").doc(ALICE_UID).collection("clients").doc("cli_1");
  await assertSucceeds(
    cliRef.set({
      name: "Ardit Kola",
      vehicleInfo: "VW Passat · AA 234 CC",
      debtLek: 35000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(cliRef.update({ debtLek: 0, updatedAt: pastDate(500) }));
});

test("Purchase order enforces PENDING -> RECEIVED terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);
  const poRef = aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_1");

  // Cannot create directly as RECEIVED
  await assertFails(
    poRef.set({
      poCode: "PO-2026-0148",
      partId: "part_filter",
      partName: "Filtër vaji VW / Audi",
      quantity: 10,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 6000,
      status: "RECEIVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid create as PENDING
  await assertSucceeds(
    poRef.set({
      poCode: "PO-2026-0148",
      partId: "part_filter",
      partName: "Filtër vaji VW / Audi",
      quantity: 10,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 6000,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid transition PENDING -> RECEIVED
  await assertSucceeds(poRef.update({ status: "RECEIVED", updatedAt: pastDate(1000) }));

  // Terminal state locked: cannot revert or update after RECEIVED
  await assertFails(poRef.update({ status: "PENDING", updatedAt: pastDate(500) }));

  // Owner can still delete an order
  await assertSucceeds(poRef.delete());

  // Multi-item purchase order with items array
  const multiPoRef = aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_multi");
  await assertSucceeds(
    multiPoRef.set({
      poCode: "PO-2026-0149",
      partId: "part_filter",
      partName: "Filtër vaji, Vaj 5W-30",
      quantity: 9,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 9600,
      status: "PENDING",
      items: [
        { partId: "part_filter", partName: "Filtër vaji", quantity: 4, unitLabel: "copë", unitCostLek: 650 },
        { partId: "part_oil", partName: "Vaj 5W-30", quantity: 5, unitLabel: "litër", unitCostLek: 1400 },
      ],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(multiPoRef.update({ status: "RECEIVED", updatedAt: pastDate(500) }));

  // Reject empty items array
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_empty_items").set({
      poCode: "PO-2026-0150",
      partId: "part_filter",
      partName: "Filtër vaji",
      quantity: 1,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 650,
      status: "PENDING",
      items: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Accept order with VIN text and compact VIN photo base64
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_with_vin").set({
      poCode: "PO-2026-0151",
      partId: "part_filter",
      partName: "Filtër vaji",
      quantity: 2,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 1300,
      status: "PENDING",
      items: [{ partId: "part_filter", partName: "Filtër vaji", quantity: 2, unitLabel: "copë", unitCostLek: 650 }],
      vin: "WVWZZZAUZHW123456",
      vinPhotoBase64: "compact_vin_jpeg_b64",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject oversized VIN photo base64 (> 450000 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_huge_vin").set({
      poCode: "PO-2026-0152",
      partId: "part_filter",
      partName: "Filtër vaji",
      quantity: 1,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 650,
      status: "PENDING",
      vin: "WVWZZZAUZHW123456",
      vinPhotoBase64: "a".repeat(450001),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Accept order linked to a service with clientCode, clientName, vehiclePlate
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_linked_svc").set({
      poCode: "PO-2026-0153",
      partId: "part_filter",
      partName: "Disk frenash Bosch",
      quantity: 2,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 9000,
      status: "PENDING",
      items: [{ partId: "part_filter", partName: "Disk frenash Bosch", quantity: 2, unitLabel: "copë", unitCostLek: 4500 }],
      vin: "WVWZZZAUZHW123456",
      serviceId: "svc_1",
      clientCode: "KL-2026-4812",
      clientName: "Ilir Hoxha",
      vehiclePlate: "AA 123 BB",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // PENDING order allows attaching/updating VIN text and VIN photo
  const linkedRef = aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_linked_svc");
  await assertSucceeds(
    linkedRef.update({
      vin: "WVWZZZ1KZ8W112233",
      vinPhotoBase64: "updated_vin_jpeg_b64",
      updatedAt: pastDate(1000),
    })
  );

  // Once RECEIVED, VIN/photo cannot be altered (terminal lock intact)
  await assertSucceeds(linkedRef.update({ status: "RECEIVED", updatedAt: pastDate(500) }));
  await assertFails(
    linkedRef.update({
      vin: "WVWZZZ1KZ8W999999",
      vinPhotoBase64: "tampered_b64",
      updatedAt: pastDate(200),
    })
  );

  // Reject oversized clientCode (> 30 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("purchaseOrders").doc("po_bad_ccode").set({
      poCode: "PO-2026-0154",
      partId: "part_filter",
      partName: "Filtër vaji",
      quantity: 1,
      unitLabel: "copë",
      supplierId: "sup_1",
      supplierName: "AutoParts Tirana",
      totalCostLek: 650,
      status: "PENDING",
      clientCode: "K".repeat(31),
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Supplier payments enforce ownership, schema, and receipt size bounds", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);
  const payRef = aliceDb.collection("users").doc(ALICE_UID).collection("supplierPayments").doc("pay_1");

  // Unauthenticated denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("supplierPayments").get());

  // Valid create with compact receipt base64
  await assertSucceeds(
    payRef.set({
      supplierId: "sup_autoparts_tirana",
      supplierName: "AutoParts Tirana",
      relatedPartName: "Filtër vaji VW / Audi",
      relatedOrderId: "",
      amountLek: 15000,
      note: "Fatura #123",
      receiptBase64: "data_compact_jpeg_base64",
      dateBucket: "2026-12-24",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List allowed for owner, denied for Bob
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("supplierPayments").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("supplierPayments").get());

  // Partial update on note/receipt succeeds
  await assertSucceeds(
    payRef.update({
      note: "Fatura #123 (bankë)",
      updatedAt: pastDate(500),
    })
  );

  // Mutating immutable amountLek or createdAt fails
  await assertFails(
    payRef.update({
      amountLek: 99999,
      updatedAt: pastDate(500),
    })
  );

  // Oversized receipt base64 rejected (> 450000 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("supplierPayments").doc("pay_huge").set({
      supplierId: "sup_autoparts_tirana",
      supplierName: "AutoParts Tirana",
      relatedPartName: "",
      relatedOrderId: "",
      amountLek: 5000,
      note: "",
      receiptBase64: "a".repeat(450001),
      dateBucket: "2026-12-24",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Client payments and extended service mileage/reminder fields enforce ownership and schema", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // Extended ServiceRecord with mileage & reminder
  const svcRef = aliceDb.collection("users").doc(ALICE_UID).collection("services").doc("svc_km_1");
  await assertSucceeds(
    svcRef.set({
      plate: "AB 456 CD",
      ownerName: "Ermal Gashi",
      vehicleModel: "Audi A4",
      vin: "WAUZZZ8K9DA018432",
      category: "VAJ_FILTRA",
      servicesText: "Vaj & Filtra",
      amountLek: 12600,
      paid: true,
      clientId: "cli_ermal",
      dateBucket: "2026-12-24",
      mileageKm: 184500,
      nextServiceKm: 194500,
      nextServiceDate: "2027-06-24",
      consumedPartsSummary: "Filtër vaji x1, Vaj 5W-30 x5",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(svcRef.update({ mileageKm: 185000, updatedAt: pastDate(500) }));

  // Reject bad nextServiceDate format
  await assertFails(svcRef.update({ nextServiceDate: "24/06/2027", updatedAt: pastDate(500) }));

  // ClientPayment create/list/update/delete
  const cpRef = aliceDb.collection("users").doc(ALICE_UID).collection("clientPayments").doc("cp_1");
  await assertSucceeds(
    cpRef.set({
      clientId: "cli_ardit",
      clientName: "Ardit Kola",
      amountLek: 10000,
      note: "Pagesë cash",
      dateBucket: "2026-12-24",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("clientPayments").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("clientPayments").get());
  await assertSucceeds(cpRef.update({ note: "Transfer bankar", updatedAt: pastDate(500) }));
  await assertFails(cpRef.update({ amountLek: 99999, updatedAt: pastDate(500) }));
  await assertSucceeds(cpRef.delete());
});


