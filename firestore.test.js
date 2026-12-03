const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_creator_uid";
const ADMIN_EMAIL = "aminadavletbek32@gmail.com";
const USER_UID = "student_alice_uid";
const USER_EMAIL = "student.alice@kaznu.kz";
const STAFF_UID = "staff_dauren_uid";
const STAFF_EMAIL = "dauren.seitov@kaznu.kz";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTicketPayload(authorUid, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    authorUid,
    kind: "PROBLEM",
    title: "Не работает проектор в ГУК 314",
    category: "Аудитории и техника",
    location: "ГУК, ауд. 314",
    description: "Проектор не включается перед лекцией",
    proposedSolution: "Проверить кабель HDMI",
    expectedEffect: "",
    status: "NEW",
    priority: "MEDIUM",
    assigneeName: "",
    assigneeDepartment: "",
    deadlineHours: 48,
    dueAtMillis: Date.now() + 86400000,
    reactionMinutes: 0,
    resolutionMinutes: 0,
    overdue: false,
    reopenedCount: 0,
    delayReason: "",
    completionComment: "",
    rejectionReason: "",
    feasibilityNote: "",
    riskLevel: "LOW",
    resourceEstimate: "",
    beforePhotoBase64: "",
    afterPhotoBase64: "",
    rating: 0,
    ratingFeedback: "",
    authorName: "Алиса С.",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("New user registration defaults strictly to USER and cannot self-escalate to STAFF or ADMIN", async () => {
  const past = new Date(Date.now() - 2000);
  const studentDb = testEnv.authenticatedContext(USER_UID, { email: USER_EMAIL, email_verified: true }).firestore();

  // Self-registration as USER succeeds
  await assertSucceeds(
    studentDb.collection("user_accounts").doc(USER_UID).set({
      userId: USER_UID,
      email: USER_EMAIL,
      displayName: "Алиса С.",
      role: "USER",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Self-escalation via update to STAFF or ADMIN fails
  await assertFails(
    studentDb.collection("user_accounts").doc(USER_UID).update({
      role: "STAFF",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    studentDb.collection("user_accounts").doc(USER_UID).update({
      role: "ADMIN",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Fresh registration directly claiming ADMIN or STAFF without invite fails
  const rogueDb = testEnv.authenticatedContext("rogue_uid", { email: "rogue@kaznu.kz", email_verified: true }).firestore();
  await assertFails(
    rogueDb.collection("user_accounts").doc("rogue_uid").set({
      userId: "rogue_uid",
      email: "rogue@kaznu.kz",
      displayName: "Rogue",
      role: "ADMIN",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    rogueDb.collection("user_accounts").doc("rogue_uid").set({
      userId: "rogue_uid",
      email: "rogue@kaznu.kz",
      displayName: "Rogue",
      role: "STAFF",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Spoofed unverified admin email is rejected; verified creator email has Admin powers and can grant STAFF", async () => {
  const past = new Date(Date.now() - 2000);
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("user_accounts").get());
  await assertFails(spoofDb.collection("campus_history").get());

  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(
    adminDb.collection("user_accounts").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: ADMIN_EMAIL,
      displayName: "Амина Д.",
      role: "ADMIN",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Admin creates user account or promotes an existing user to STAFF
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("user_accounts").doc(STAFF_UID).set({
      userId: STAFF_UID,
      email: STAFF_EMAIL,
      displayName: "Даурен С.",
      role: "USER",
      createdAt: past,
      updatedAt: past,
    });
  });

  await assertSucceeds(
    adminDb.collection("user_accounts").doc(STAFF_UID).update({
      role: "STAFF",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can pre-authorize STAFF via staff_invites
  await assertSucceeds(
    adminDb.collection("staff_invites").doc(STAFF_EMAIL).set({
      email: STAFF_EMAIL,
      fullName: "Даурен С.",
      department: "ИТ-департамент КазНУ",
      grantedBy: ADMIN_UID,
      createdAt: past,
    })
  );
});

test("Role isolation on campus_tickets, campus_staff, and campus_history", async () => {
  const past = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("user_accounts").doc(USER_UID).set({
      userId: USER_UID, email: USER_EMAIL, displayName: "Алиса", role: "USER", createdAt: past, updatedAt: past,
    });
    await db.collection("user_accounts").doc(STAFF_UID).set({
      userId: STAFF_UID, email: STAFF_EMAIL, displayName: "Даурен", role: "STAFF", createdAt: past, updatedAt: past,
    });
    await db.collection("campus_tickets").doc("t_other").set(validTicketPayload("other_uid"));
    await db.collection("campus_staff").doc("s1").set({
      fullName: "Даурен", department: "ИТ", specialization: "Wi-Fi", phone: "+7", active: true, createdAt: past, updatedAt: past,
    });
    await db.collection("campus_history").doc("h1").set({
      actorUid: ADMIN_UID, ticketId: "t_other", ticketTitle: "Test", actorRole: "ADMIN", actorName: "Admin", action: "Assign", details: "", createdAt: past,
    });
  });

  const userDb = testEnv.authenticatedContext(USER_UID, { email: USER_EMAIL, email_verified: true }).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true }).firestore();

  // USER cannot list all tickets, cannot read other user's ticket, cannot read staff or history
  await assertFails(userDb.collection("campus_tickets").get());
  await assertFails(userDb.collection("campus_tickets").doc("t_other").get());
  await assertFails(userDb.collection("campus_staff").get());
  await assertFails(userDb.collection("campus_history").get());

  // USER can create their own NEW ticket and query their own tickets
  await assertSucceeds(userDb.collection("campus_tickets").doc("t_alice").set(validTicketPayload(USER_UID)));
  await assertSucceeds(userDb.collection("campus_tickets").where("authorUid", "==", USER_UID).get());

  // STAFF can list campus tickets & staff roster, but CANNOT read admin audit history or add staff
  await assertSucceeds(staffDb.collection("campus_tickets").get());
  await assertSucceeds(staffDb.collection("campus_staff").get());
  await assertFails(staffDb.collection("campus_history").get());
  await assertFails(
    staffDb.collection("campus_staff").doc("s2").set({
      fullName: "Hacker", department: "ИТ", specialization: "All", phone: "", active: true, createdAt: past, updatedAt: past,
    })
  );
});
