const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ORG_ID = "marfoti_sangathan";
const SUPER_ADMIN_UID = "super_admin_uid";
const ADMIN_UID = "finance_admin_uid";
const MEMBER_A_UID = "member_a_uid";
const MEMBER_B_UID = "member_b_uid";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 5000) {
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

async function seedRoles() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const ts = pastDate(20000);
    await db.collection("users").doc(SUPER_ADMIN_UID).set({
      userId: SUPER_ADMIN_UID,
      name: "Super Admin",
      email: "rahimabashir1990@gmail.com",
      phone: "01700000000",
      organizationId: ORG_ID,
      role: "super_admin",
      permissions: ["manage_members", "manage_finance", "manage_services"],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      name: "Finance Admin",
      email: "admin@example.org",
      phone: "01700000001",
      organizationId: ORG_ID,
      role: "admin",
      permissions: ["manage_finance", "manage_notices"],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(MEMBER_A_UID).set({
      userId: MEMBER_A_UID,
      name: "Member A",
      email: "a@example.org",
      phone: "01700000002",
      organizationId: ORG_ID,
      role: "member",
      permissions: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(MEMBER_B_UID).set({
      userId: MEMBER_B_UID,
      name: "Member B",
      email: "b@example.org",
      phone: "01700000003",
      organizationId: ORG_ID,
      role: "member",
      permissions: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("services").where("organizationId", "==", ORG_ID).get());
  await assertFails(unauth.collection("notices").where("organizationId", "==", ORG_ID).get());
  await assertFails(unauth.collection("bloodRequests").where("organizationId", "==", ORG_ID).get());
  await assertFails(unauth.collection("users").doc(MEMBER_A_UID).get());
});

test("New user registration forces role=member and blocks privilege escalation", async () => {
  const db = testEnv.authenticatedContext(MEMBER_A_UID, {
    email: "member@example.org",
    email_verified: true,
  }).firestore();
  const ts = pastDate();

  // Attempting to register as admin or super_admin must fail
  await assertFails(
    db.collection("users").doc(MEMBER_A_UID).set({
      userId: MEMBER_A_UID,
      name: "Attacker",
      email: "member@example.org",
      phone: "01711111111",
      organizationId: ORG_ID,
      role: "admin",
      permissions: ["manage_finance"],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid member registration succeeds (no id field)
  await assertSucceeds(
    db.collection("users").doc(MEMBER_A_UID).set({
      userId: MEMBER_A_UID,
      name: "Member A",
      email: "member@example.org",
      phone: "01711111111",
      organizationId: ORG_ID,
      role: "member",
      permissions: [],
      status: "active",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Member cannot elevate own role or permissions
  await assertFails(
    db.collection("users").doc(MEMBER_A_UID).update({
      role: "super_admin",
      updatedAt: pastDate(1000),
    })
  );

  // Member can update own name/phone
  await assertSucceeds(
    db.collection("users").doc(MEMBER_A_UID).update({
      name: "Member A Updated",
      updatedAt: pastDate(1000),
    })
  );
});

test("Super Admin email bootstrap and role management work securely", async () => {
  await seedRoles();
  const superDb = testEnv.authenticatedContext(SUPER_ADMIN_UID, {
    email: "rahimabashir1990@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    superDb.collection("users").doc(MEMBER_A_UID).update({
      role: "admin",
      permissions: ["manage_members"],
      updatedAt: pastDate(1000),
    })
  );

  // Spoofed unverified email cannot read or elevate
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "rahimabashir1990@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("users").doc(MEMBER_A_UID).update({
      role: "super_admin",
      updatedAt: pastDate(1000),
    })
  );
});

test("PII and Financial data isolation: members cannot read others' PII or financial ledger", async () => {
  await seedRoles();
  const ts = pastDate(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("contributions").doc("contrib_b").set({
      organizationId: ORG_ID,
      userId: MEMBER_B_UID,
      memberName: "Member B",
      expectedAmount: 500,
      paidAmount: 500,
      dueAmount: 0,
      month: "Dec 2026",
      paymentDate: "2026-12-01",
      paymentMethod: "bKash",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("expenses").doc("exp_1").set({
      organizationId: ORG_ID,
      title: "Winter Blankets",
      category: "Winter Clothing",
      amount: 5000,
      expenseDate: "2026-12-05",
      approvedBy: "Super Admin",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID).firestore();
  const financeAdminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  // Member A cannot read Member B's user profile, contributions, or org expenses
  await assertFails(memberADb.collection("users").doc(MEMBER_B_UID).get());
  await assertFails(memberADb.collection("contributions").doc("contrib_b").get());
  await assertFails(memberADb.collection("expenses").where("organizationId", "==", ORG_ID).get());

  // Finance Admin can list contributions & expenses with organizationId filter
  await assertSucceeds(
    financeAdminDb.collection("contributions").where("organizationId", "==", ORG_ID).get()
  );
  await assertSucceeds(
    financeAdminDb.collection("expenses").where("organizationId", "==", ORG_ID).get()
  );
});

test("1:1 Conversations & Messages are strictly scoped to participantIds", async () => {
  await seedRoles();
  const ts = pastDate(10000);
  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID).firestore();
  const memberBDb = testEnv.authenticatedContext(MEMBER_B_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();

  await assertSucceeds(
    memberADb.collection("conversations").doc("conv_ab").set({
      organizationId: ORG_ID,
      participantIds: [MEMBER_A_UID, MEMBER_B_UID],
      participantNames: { [MEMBER_A_UID]: "Member A", [MEMBER_B_UID]: "Member B" },
      participantPhotos: {},
      lastMessage: "Assalamu Alaikum",
      lastSenderId: MEMBER_A_UID,
      unreadBy: [MEMBER_B_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    memberADb.collection("messages").doc("msg_1").set({
      organizationId: ORG_ID,
      conversationId: "conv_ab",
      participantIds: [MEMBER_A_UID, MEMBER_B_UID],
      senderId: MEMBER_A_UID,
      senderName: "Member A",
      text: "Assalamu Alaikum",
      seenBy: [MEMBER_A_UID],
      createdAt: ts,
    })
  );

  // Member B can query conversations & messages
  await assertSucceeds(
    memberBDb.collection("conversations").where("organizationId", "==", ORG_ID).where("participantIds", "array-contains", MEMBER_B_UID).get()
  );
  await assertSucceeds(
    memberBDb.collection("messages").where("organizationId", "==", ORG_ID).where("participantIds", "array-contains", MEMBER_B_UID).get()
  );

  // Non-participant cannot read or write the private conversation or message
  await assertFails(adminDb.collection("conversations").doc("conv_ab").get());
  await assertFails(adminDb.collection("messages").doc("msg_1").get());
});

test("Notifications query with targetUserId in [uid, ALL] succeeds", async () => {
  await seedRoles();
  const ts = pastDate(5000);
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID).firestore();

  await assertSucceeds(
    adminDb.collection("notifications").doc("notif_1").set({
      organizationId: ORG_ID,
      targetUserId: "ALL",
      title: "New Notice",
      body: "Monthly meeting tomorrow",
      category: "notice",
      readBy: [],
      createdAt: ts,
    })
  );

  await assertSucceeds(
    memberADb
      .collection("notifications")
      .where("organizationId", "==", ORG_ID)
      .where("targetUserId", "in", [MEMBER_A_UID, "ALL"])
      .get()
  );

  // Unfiltered query must fail
  await assertFails(memberADb.collection("notifications").get());
});

test("User can update own fcmToken and notification preferences without escalating role", async () => {
  await seedRoles();
  const ts = pastDate(2000);
  const memberADb = testEnv.authenticatedContext(MEMBER_A_UID).firestore();
  const memberBDb = testEnv.authenticatedContext(MEMBER_B_UID).firestore();

  await assertSucceeds(
    memberADb.collection("users").doc(MEMBER_A_UID).update({
      fcmToken: "fcm_test_token_12345",
      notifyBlood: true,
      notifyMessages: true,
      notifyAnnouncements: false,
      updatedAt: ts,
    })
  );

  // Cross-user token read/update must fail
  await assertFails(memberBDb.collection("users").doc(MEMBER_A_UID).get());
  await assertFails(
    memberBDb.collection("users").doc(MEMBER_A_UID).update({
      fcmToken: "hijacked_token",
      updatedAt: ts,
    })
  );
});

