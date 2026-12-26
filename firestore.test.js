const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";

const ADMIN_UID = "admin_uid_1";
const ADMIN_EMAIL = "karthik24kkd@gmail.com";

const OPERATOR_UID = "operator_uid_2";
const OPERATOR_EMAIL = "operator@dairycoop.org";

const FARMER_A_UID = "farmer_a_uid_3";
const FARMER_A_EMAIL = "rajesh.farmer@gmail.com";

const FARMER_B_UID = "farmer_b_uid_4";
const FARMER_B_EMAIL = "sunita.farmer@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

function authedDb(uid, email, emailVerified = true) {
  return testEnv
    .authenticatedContext(uid, { email, email_verified: emailVerified })
    .firestore();
}

function validRoleAssignment(email, role, linkedFarmerId = null) {
  const ts = pastDate(10000);
  const doc = {
    email,
    displayName: "Assigned User",
    role,
    centerName: "Green Valley Center",
    assignedBy: ADMIN_EMAIL,
    createdAt: ts,
    updatedAt: ts,
  };
  if (linkedFarmerId) doc.linkedFarmerId = linkedFarmerId;
  return doc;
}

function validFarmer(code, name, email) {
  const ts = pastDate(10000);
  return {
    farmerCode: code,
    name,
    email,
    phone: "+91 9876543210",
    village: "Anandpur",
    cattleCount: 12,
    centerName: "Green Valley Center",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validCollection(farmerId, farmerCode, farmerName, farmerEmail) {
  const ts = pastDate(10000);
  return {
    farmerId,
    farmerCode,
    farmerName,
    farmerEmail,
    recordedAtMillis: Date.now() - 3600000,
    shift: "MORNING",
    quantityLiters: 42.5,
    fatPercent: 4.6,
    snfPercent: 8.7,
    proteinPercent: 3.4,
    temperatureC: 5.5,
    density: 1.031,
    acidityPercent: 0.14,
    phLevel: 6.65,
    qualityGrade: "A",
    qualityScore: 95,
    ratePerLiter: 52.4,
    payableAmount: 2227.0,
    centerName: "Green Valley Center",
    vehicleId: "TNK-01",
    remarks: "Clean chilled morning batch",
    sensorSource: "MANUAL",
    alertFlags: [],
    createdAt: ts,
    updatedAt: ts,
  };
}

function validStandards() {
  const ts = pastDate(10000);
  return {
    minFatGradeA: 4.2,
    minFatGradeB: 3.5,
    minSnfGradeA: 8.5,
    minSnfGradeB: 8.0,
    maxTempOptimalC: 7.0,
    maxTempRejectC: 12.0,
    minPh: 6.5,
    maxPh: 6.8,
    baseRatePerLiter: 42.0,
    fatBonusPerPercent: 5.5,
    snfBonusPerPercent: 3.0,
    currencySymbol: "₹",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validAuditLog(role = "ADMIN") {
  return {
    action: "COLLECTION_CREATED",
    actorRole: role,
    summary: "Logged 42.5L Grade A",
    severity: "INFO",
    acknowledged: false,
    createdAt: pastDate(5000),
  };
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

test("Unauthenticated users and spoofed unverified emails are completely blocked", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("dairy_farmers").get());
  await assertFails(unauthDb.collection("dairy_collections").get());
  await assertFails(unauthDb.collection("dairy_settings").doc("quality_standards").get());

  // Email spoofing test: admin email with email_verified: false MUST fail
  const spoofedAdminDb = authedDb("spoof_uid", ADMIN_EMAIL, false);
  await assertFails(
    spoofedAdminDb.collection("dairy_settings").doc("quality_standards").set(validStandards())
  );
  await assertFails(
    spoofedAdminDb.collection("role_assignments").doc(OPERATOR_EMAIL).set(validRoleAssignment(OPERATOR_EMAIL, "OPERATOR"))
  );
});

test("Admin: full CRUD on roles, farmers, collections, standards, and audit logs", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);

  await assertSucceeds(
    adminDb.collection("role_assignments").doc(OPERATOR_EMAIL).set(validRoleAssignment(OPERATOR_EMAIL, "OPERATOR"))
  );
  await assertSucceeds(
    adminDb.collection("role_assignments").doc(FARMER_A_EMAIL).set(validRoleAssignment(FARMER_A_EMAIL, "FARMER", "farmer_a"))
  );
  await assertSucceeds(adminDb.collection("role_assignments").get());

  await assertSucceeds(
    adminDb.collection("dairy_settings").doc("quality_standards").set(validStandards())
  );
  await assertSucceeds(
    adminDb.collection("dairy_farmers").doc("farmer_a").set(validFarmer("FRM-101", "Rajesh Patel", FARMER_A_EMAIL))
  );
  await assertSucceeds(
    adminDb.collection("dairy_collections").doc("col_1").set(validCollection("farmer_a", "FRM-101", "Rajesh Patel", FARMER_A_EMAIL))
  );
  await assertSucceeds(
    adminDb.collection("dairy_audit_logs").doc("log_1").set(validAuditLog("ADMIN"))
  );

  // Admin can delete farmers
  await assertSucceeds(adminDb.collection("dairy_farmers").doc("farmer_a").delete());
});

test("Operator: can log milk & add/edit farmers, CANNOT edit standards, delete farmers, or escalate roles", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  await assertSucceeds(
    adminDb.collection("role_assignments").doc(OPERATOR_EMAIL).set(validRoleAssignment(OPERATOR_EMAIL, "OPERATOR"))
  );
  await assertSucceeds(
    adminDb.collection("dairy_settings").doc("quality_standards").set(validStandards())
  );

  const opDb = authedDb(OPERATOR_UID, OPERATOR_EMAIL);

  // Operator CAN read standards, add/edit farmers, log/delete collections, read/create/ack audit logs
  await assertSucceeds(opDb.collection("dairy_settings").doc("quality_standards").get());
  await assertSucceeds(
    opDb.collection("dairy_farmers").doc("farmer_a").set(validFarmer("FRM-101", "Rajesh Patel", FARMER_A_EMAIL))
  );
  await assertSucceeds(
    opDb.collection("dairy_farmers").doc("farmer_a").update({ cattleCount: 15, updatedAt: pastDate(1000) })
  );
  await assertSucceeds(
    opDb.collection("role_assignments").doc(FARMER_A_EMAIL).set(validRoleAssignment(FARMER_A_EMAIL, "FARMER", "farmer_a"))
  );
  await assertSucceeds(
    opDb.collection("dairy_collections").doc("col_1").set(validCollection("farmer_a", "FRM-101", "Rajesh Patel", FARMER_A_EMAIL))
  );
  await assertSucceeds(opDb.collection("dairy_collections").orderBy("recordedAtMillis", "desc").get());
  await assertSucceeds(opDb.collection("dairy_audit_logs").doc("log_op").set(validAuditLog("OPERATOR")));
  await assertSucceeds(opDb.collection("dairy_audit_logs").doc("log_op").update({ acknowledged: true }));

  // Operator CANNOT delete farmers
  await assertFails(opDb.collection("dairy_farmers").doc("farmer_a").delete());

  // Operator CANNOT edit quality standards
  await assertFails(
    opDb.collection("dairy_settings").doc("quality_standards").update({
      baseRatePerLiter: 99.0,
      updatedAt: pastDate(1000),
    })
  );

  // Operator CANNOT escalate self or anyone else to ADMIN or OPERATOR
  await assertFails(
    opDb.collection("role_assignments").doc(OPERATOR_EMAIL).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    opDb.collection("role_assignments").doc("friend@gmail.com").set(validRoleAssignment("friend@gmail.com", "ADMIN"))
  );
  // Operator CAN check an unassigned email or existing FARMER assignment, CANNOT read ADMIN assignments
  await assertSucceeds(
    adminDb.collection("role_assignments").doc("admin2@dairycoop.org").set(validRoleAssignment("admin2@dairycoop.org", "ADMIN"))
  );
  await assertSucceeds(opDb.collection("role_assignments").doc("unassigned@gmail.com").get());
  await assertSucceeds(opDb.collection("role_assignments").doc(FARMER_A_EMAIL).get());
  await assertFails(opDb.collection("role_assignments").doc(ADMIN_EMAIL).get());
  await assertFails(opDb.collection("role_assignments").doc("admin2@dairycoop.org").get());
  await assertFails(opDb.collection("role_assignments").get());
});

test("Farmer: strictly isolated to own farmer profile & collections; cannot see other farmers, log milk, or escalate role", async () => {
  const adminDb = authedDb(ADMIN_UID, ADMIN_EMAIL);
  await assertSucceeds(adminDb.collection("dairy_settings").doc("quality_standards").set(validStandards()));
  await assertSucceeds(adminDb.collection("role_assignments").doc(FARMER_A_EMAIL).set(validRoleAssignment(FARMER_A_EMAIL, "FARMER", "farmer_a")));
  await assertSucceeds(adminDb.collection("dairy_farmers").doc("farmer_a").set(validFarmer("FRM-101", "Rajesh Patel", FARMER_A_EMAIL)));
  await assertSucceeds(adminDb.collection("dairy_farmers").doc("farmer_b").set(validFarmer("FRM-102", "Sunita Devi", FARMER_B_EMAIL)));
  await assertSucceeds(adminDb.collection("dairy_collections").doc("col_a").set(validCollection("farmer_a", "FRM-101", "Rajesh Patel", FARMER_A_EMAIL)));
  await assertSucceeds(adminDb.collection("dairy_collections").doc("col_b").set(validCollection("farmer_b", "FRM-102", "Sunita Devi", FARMER_B_EMAIL)));
  await assertSucceeds(adminDb.collection("dairy_audit_logs").doc("log_1").set(validAuditLog("ADMIN")));

  const farmerADb = authedDb(FARMER_A_UID, FARMER_A_EMAIL);

  // Farmer A CAN read own role assignment, own farmer profile, own collections (filtered by farmerEmail), and standards
  await assertSucceeds(farmerADb.collection("role_assignments").doc(FARMER_A_EMAIL).get());
  await assertSucceeds(farmerADb.collection("dairy_farmers").where("email", "==", FARMER_A_EMAIL).get());
  await assertSucceeds(farmerADb.collection("dairy_collections").where("farmerEmail", "==", FARMER_A_EMAIL).get());
  await assertSucceeds(farmerADb.collection("dairy_settings").doc("quality_standards").get());

  // Farmer A CANNOT read unfiltered farmers/collections or Farmer B's records
  await assertFails(farmerADb.collection("dairy_farmers").get());
  await assertFails(farmerADb.collection("dairy_farmers").doc("farmer_b").get());
  await assertFails(farmerADb.collection("dairy_collections").get());
  await assertFails(farmerADb.collection("dairy_collections").doc("col_b").get());
  await assertFails(farmerADb.collection("dairy_collections").where("farmerEmail", "==", FARMER_B_EMAIL).get());

  // Farmer A CANNOT read audit logs or write collections/farmers/standards/roles
  await assertFails(farmerADb.collection("dairy_audit_logs").get());
  await assertFails(
    farmerADb.collection("dairy_collections").doc("col_fake").set(validCollection("farmer_a", "FRM-101", "Rajesh Patel", FARMER_A_EMAIL))
  );
  await assertFails(farmerADb.collection("dairy_collections").doc("col_a").delete());
  await assertFails(
    farmerADb.collection("role_assignments").doc(FARMER_A_EMAIL).update({
      role: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );
});

test("UserProfile: owner manages own language/theme only; rejects RBAC shadow fields", async () => {
  const farmerADb = authedDb(FARMER_A_UID, FARMER_A_EMAIL);
  const ts = pastDate(10000);
  await assertSucceeds(
    farmerADb.collection("users").doc(FARMER_A_UID).set({
      userId: FARMER_A_UID,
      displayName: "Rajesh Patel",
      email: FARMER_A_EMAIL,
      preferredLanguage: "EN",
      darkThemeMode: "SYSTEM",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    farmerADb.collection("users").doc(FARMER_A_UID).update({
      preferredLanguage: "HI",
      darkThemeMode: "DARK",
      updatedAt: pastDate(1000),
    })
  );
  // Attempting to inject workspaceMode/role into UserProfile MUST fail
  await assertFails(
    farmerADb.collection("users").doc(FARMER_A_UID).update({
      workspaceMode: "ADMIN",
      updatedAt: pastDate(1000),
    })
  );
});
