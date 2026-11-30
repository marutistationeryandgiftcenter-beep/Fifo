const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_01";
const OPERATOR_UID = "operator_uid_02";
const VIEWER_UID = "viewer_uid_03";
const OUTSIDER_UID = "outsider_uid_99";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

async function seedWorkspaceWithRoles() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const t = pastDate(10000);
    await db.collection("workspaces").doc(ADMIN_UID).set({
      ownerId: ADMIN_UID,
      name: "Maruti Depot",
      memberUids: [ADMIN_UID, OPERATOR_UID, VIEWER_UID],
      memberRoles: {
        [ADMIN_UID]: "ADMIN",
        [OPERATOR_UID]: "OPERATOR",
        [VIEWER_UID]: "VIEWER",
      },
      createdAt: t,
      updatedAt: t,
    });

    await db.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_1").set({
      workspaceId: ADMIN_UID,
      sku: "SKU-101",
      name: "Basmati Rice 25kg",
      category: "Grains",
      unit: "bag",
      reorderLevel: 10,
      totalQuantity: 50,
      totalValue: 2500.0,
      latestPurchaseRate: 50.0,
      createdBy: ADMIN_UID,
      memberUids: [ADMIN_UID, OPERATOR_UID, VIEWER_UID],
      createdAt: t,
      updatedAt: t,
    });

    await db.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_restricted").set({
      workspaceId: ADMIN_UID,
      sku: "SKU-999",
      name: "Admin Vault Item",
      category: "Private",
      unit: "pcs",
      reorderLevel: 1,
      totalQuantity: 5,
      totalValue: 500.0,
      latestPurchaseRate: 100.0,
      createdBy: ADMIN_UID,
      memberUids: [ADMIN_UID],
      createdAt: t,
      updatedAt: t,
    });
  });
}

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("workspaces").doc(ADMIN_UID).get());
  await assertFails(
    unauthDb.collection("workspaces").doc(ADMIN_UID).collection("products").get()
  );
  await assertFails(
    unauthDb.collection("workspaces").doc(ADMIN_UID).set({
      ownerId: ADMIN_UID,
      name: "Hack",
      memberUids: [ADMIN_UID],
      memberRoles: { [ADMIN_UID]: "ADMIN" },
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Admin bootstrap: owner creates workspace, member, product, batch, tx, alert", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "admin@example.com",
    email_verified: true,
  }).firestore();
  const t = pastDate(5000);

  await assertSucceeds(
    adminDb.collection("workspaces").doc(ADMIN_UID).set({
      ownerId: ADMIN_UID,
      name: "Main Warehouse",
      memberUids: [ADMIN_UID],
      memberRoles: { [ADMIN_UID]: "ADMIN" },
      createdAt: t,
      updatedAt: t,
    })
  );

  // Reject ghost field on workspace create
  await assertFails(
    adminDb.collection("workspaces").doc("other_ws").set({
      ownerId: ADMIN_UID,
      name: "Illegal ID",
      memberUids: [ADMIN_UID],
      memberRoles: { [ADMIN_UID]: "ADMIN" },
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(ADMIN_UID).collection("members").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      workspaceId: ADMIN_UID,
      displayName: "Admin Owner",
      email: "admin@example.com",
      role: "ADMIN",
      status: "ACTIVE",
      memberUids: [ADMIN_UID],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_1").set({
      workspaceId: ADMIN_UID,
      sku: "SKU-001",
      name: "Copper Wire",
      category: "Electrical",
      unit: "coil",
      reorderLevel: 5,
      totalQuantity: 20,
      totalValue: 4000.0,
      latestPurchaseRate: 200.0,
      createdBy: ADMIN_UID,
      memberUids: [ADMIN_UID],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(ADMIN_UID).collection("batches").doc("batch_1").set({
      workspaceId: ADMIN_UID,
      productId: "prod_1",
      productName: "Copper Wire",
      sku: "SKU-001",
      batchCode: "B-001",
      supplierName: "Apex Traders",
      purchaseRate: 200.0,
      initialQty: 20,
      remainingQty: 20,
      purchaseDateMillis: Date.now() - 5000,
      status: "ACTIVE",
      createdBy: ADMIN_UID,
      memberUids: [ADMIN_UID],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(ADMIN_UID).collection("transactions").doc("tx_1").set({
      workspaceId: ADMIN_UID,
      productId: "prod_1",
      productName: "Copper Wire",
      sku: "SKU-001",
      type: "STOCK_IN",
      quantity: 20,
      effectiveUnitRate: 200.0,
      totalCost: 4000.0,
      sellingUnitRate: 0.0,
      referenceNote: "Opening batch",
      performedByUid: ADMIN_UID,
      performedByName: "Admin Owner",
      batchAllocations: [{ batchId: "batch_1", batchCode: "B-001", qty: 20, purchaseRate: 200.0, lineCost: 4000.0 }],
      memberUids: [ADMIN_UID],
      createdAt: t,
    })
  );

  await assertSucceeds(
    adminDb.collection("workspaces").doc(ADMIN_UID).collection("alerts").doc("alert_1").set({
      workspaceId: ADMIN_UID,
      productId: "prod_1",
      productName: "Copper Wire",
      sku: "SKU-001",
      alertType: "LOW_STOCK",
      severity: "WARNING",
      message: "Low stock threshold reached",
      currentQty: 4,
      reorderLevel: 5,
      status: "ACTIVE",
      memberUids: [ADMIN_UID],
      createdAt: t,
      updatedAt: t,
    })
  );
});

test("RBAC enforcement: OPERATOR can record stock batch/tx, cannot create/delete product; VIEWER is read-only", async () => {
  await seedWorkspaceWithRoles();
  const t = pastDate(2000);

  const operatorDb = testEnv.authenticatedContext(OPERATOR_UID).firestore();
  const viewerDb = testEnv.authenticatedContext(VIEWER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Filtered list succeeds for operator & viewer, fails for outsider & unfiltered
  await assertSucceeds(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("products")
      .where("memberUids", "array-contains", OPERATOR_UID).get()
  );
  await assertSucceeds(
    viewerDb.collection("workspaces").doc(ADMIN_UID).collection("products")
      .where("memberUids", "array-contains", VIEWER_UID).get()
  );
  await assertFails(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("products").get()
  );
  await assertFails(
    outsiderDb.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_1").get()
  );
  await assertFails(
    outsiderDb.collection("workspaces").doc(ADMIN_UID).collection("products")
      .where("memberUids", "array-contains", ADMIN_UID).get()
  );
  const outsiderSnap = await assertSucceeds(
    outsiderDb.collection("workspaces").doc(ADMIN_UID).collection("products")
      .where("memberUids", "array-contains", OUTSIDER_UID).get()
  );
  if (outsiderSnap.size !== 0) {
    throw new Error("Expected 0 docs for outsider");
  }

  // Operator cannot create or delete products
  await assertFails(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_2").set({
      workspaceId: ADMIN_UID,
      sku: "SKU-102",
      name: "Blocked",
      category: "Misc",
      unit: "pcs",
      reorderLevel: 5,
      totalQuantity: 0,
      totalValue: 0.0,
      latestPurchaseRate: 0.0,
      createdBy: OPERATOR_UID,
      memberUids: [ADMIN_UID, OPERATOR_UID, VIEWER_UID],
      createdAt: t,
      updatedAt: t,
    })
  );
  await assertFails(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_1").delete()
  );

  // Operator CAN add a batch and update product stock totals
  await assertSucceeds(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("batches").doc("batch_op").set({
      workspaceId: ADMIN_UID,
      productId: "prod_1",
      productName: "Basmati Rice 25kg",
      sku: "SKU-101",
      batchCode: "B-OP1",
      supplierName: "Kisan Mills",
      purchaseRate: 55.0,
      initialQty: 10,
      remainingQty: 10,
      purchaseDateMillis: Date.now() - 3000,
      status: "ACTIVE",
      createdBy: OPERATOR_UID,
      memberUids: [ADMIN_UID, OPERATOR_UID, VIEWER_UID],
      createdAt: t,
      updatedAt: t,
    })
  );

  await assertSucceeds(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_1").update({
      totalQuantity: 60,
      totalValue: 3050.0,
      latestPurchaseRate: 55.0,
      updatedAt: pastDate(500),
    })
  );

  // Batch purchaseRate & initialQty are immutable once created!
  await assertFails(
    operatorDb.collection("workspaces").doc(ADMIN_UID).collection("batches").doc("batch_op").update({
      purchaseRate: 10.0,
      updatedAt: pastDate(100),
    })
  );

  // Viewer cannot update stock or create batches
  await assertFails(
    viewerDb.collection("workspaces").doc(ADMIN_UID).collection("products").doc("prod_1").update({
      totalQuantity: 10,
      updatedAt: pastDate(500),
    })
  );
});

test("Invite flow: verified email can accept invite and join workspace with exact role; unverified email fails", async () => {
  await seedWorkspaceWithRoles();
  const t = pastDate(4000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "admin@example.com",
    email_verified: true,
  }).firestore();

  const inviteeEmail = "newstaff@example.com";
  const inviteId = `${ADMIN_UID}__newstaff_example_com`;

  await assertSucceeds(
    adminDb.collection("invites").doc(inviteId).set({
      workspaceId: ADMIN_UID,
      workspaceName: "Maruti Depot",
      invitedEmail: inviteeEmail,
      role: "MANAGER",
      status: "PENDING",
      invitedByUid: ADMIN_UID,
      createdAt: t,
      updatedAt: t,
    })
  );

  // Unverified email spoof attack must fail
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: inviteeEmail,
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("invites").doc(inviteId).get());

  // Verified invitee can read & accept invite, and join workspace with MANAGER role (not ADMIN!)
  const staffUid = "staff_uid_55";
  const staffDb = testEnv.authenticatedContext(staffUid, {
    email: inviteeEmail,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    staffDb.collection("invites").where("invitedEmail", "==", inviteeEmail).get()
  );

  // Self-escalation to ADMIN must fail
  await assertFails(
    staffDb.collection("workspaces").doc(ADMIN_UID).update({
      memberUids: [ADMIN_UID, OPERATOR_UID, VIEWER_UID, staffUid],
      memberRoles: {
        [ADMIN_UID]: "ADMIN",
        [OPERATOR_UID]: "OPERATOR",
        [VIEWER_UID]: "VIEWER",
        [staffUid]: "ADMIN",
      },
      updatedAt: pastDate(500),
    })
  );

  // Joining with exact invited role (MANAGER) succeeds
  await assertSucceeds(
    staffDb.collection("workspaces").doc(ADMIN_UID).update({
      memberUids: [ADMIN_UID, OPERATOR_UID, VIEWER_UID, staffUid],
      memberRoles: {
        [ADMIN_UID]: "ADMIN",
        [OPERATOR_UID]: "OPERATOR",
        [VIEWER_UID]: "VIEWER",
        [staffUid]: "MANAGER",
      },
      updatedAt: pastDate(500),
    })
  );
});
