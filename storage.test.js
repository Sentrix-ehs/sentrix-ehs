const { test, describe, before, after } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-sentinel-76a4ef80-0fa8-4433-97e0-ec3ebb7ac5d9";
const COMP_A = "comp_apex_ehs";
const COMP_B = "comp_beta_build";
const SITE_A1 = "site_pune_fab";
const SITE_A2 = "site_chennai_plant";

const COMP_A_ADMIN_UID = "comp_a_admin_uid";
const COMP_B_ADMIN_UID = "comp_b_admin_uid";
const SITE_A1_MGR_UID = "site_a1_ehs_mgr_uid";
const SITE_A1_OFF_UID = "site_a1_officer_uid";
const SITE_A1_VIEWER_UID = "site_a1_viewer_uid";
const SITE_A2_MGR_UID = "site_a2_ehs_mgr_uid";
const PLATFORM_ADMIN_UID = "platform_super_admin_uid";

function recentTimestamp(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

describe("Sentinel Safe Firebase Storage Security Rules (Phase 2 Readiness)", () => {
  let testEnv;

  before(async () => {
    const firestoreRules = fs.readFileSync("firestore.rules", "utf8");
    const storageRules = fs.readFileSync("storage.rules", "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: "127.0.0.1",
        port: 8086,
        rules: firestoreRules,
      },
      storage: {
        host: "127.0.0.1",
        port: 9199,
        rules: storageRules,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  async function seedNamedDbDoc(docPath, fields) {
    const url = `http://127.0.0.1:8086/v1/projects/${PROJECT_ID}/databases/${DATABASE_ID}/documents/${docPath}`;
    const res = await fetch(url, {
      method: "PATCH",
      headers: {
        "Content-Type": "application/json",
        Authorization: "Bearer owner",
      },
      body: JSON.stringify({ fields }),
    });
    if (!res.ok) {
      throw new Error(`Failed to seed ${docPath}: ${res.status} ${await res.text()}`);
    }
  }

  async function seedMemberships() {
    await testEnv.clearFirestore();
    await testEnv.clearStorage();
    const nowIso = recentTimestamp().toISOString();
    const str = (v) => ({ stringValue: v });
    const ts = (v) => ({ timestampValue: v });

    await seedNamedDbDoc(`companies/${COMP_A}/admins/${COMP_A_ADMIN_UID}`, {
      uid: str(COMP_A_ADMIN_UID),
      companyId: str(COMP_A),
      email: str("admin@apex.com"),
      displayName: str("Apex Admin"),
      role: str("COMPANY_ADMIN"),
      status: str("APPROVED"),
      assignedByUid: str(PLATFORM_ADMIN_UID),
      createdAt: ts(nowIso),
      updatedAt: ts(nowIso),
    });

    await seedNamedDbDoc(`companies/${COMP_B}/admins/${COMP_B_ADMIN_UID}`, {
      uid: str(COMP_B_ADMIN_UID),
      companyId: str(COMP_B),
      email: str("admin@beta.com"),
      displayName: str("Beta Admin"),
      role: str("COMPANY_ADMIN"),
      status: str("APPROVED"),
      assignedByUid: str(PLATFORM_ADMIN_UID),
      createdAt: ts(nowIso),
      updatedAt: ts(nowIso),
    });

    await seedNamedDbDoc(`companies/${COMP_A}/sites/${SITE_A1}/members/${SITE_A1_MGR_UID}`, {
      uid: str(SITE_A1_MGR_UID),
      companyId: str(COMP_A),
      siteId: str(SITE_A1),
      email: str("mgr.a1@apex.com"),
      displayName: str("Site A1 EHS Manager"),
      role: str("EHS_MANAGER"),
      status: str("APPROVED"),
      approvedByUid: str(COMP_A_ADMIN_UID),
      createdAt: ts(nowIso),
      updatedAt: ts(nowIso),
    });

    await seedNamedDbDoc(`companies/${COMP_A}/sites/${SITE_A1}/members/${SITE_A1_OFF_UID}`, {
      uid: str(SITE_A1_OFF_UID),
      companyId: str(COMP_A),
      siteId: str(SITE_A1),
      email: str("officer.a1@apex.com"),
      displayName: str("Site A1 Safety Officer"),
      role: str("SAFETY_OFFICER"),
      status: str("APPROVED"),
      approvedByUid: str(SITE_A1_MGR_UID),
      createdAt: ts(nowIso),
      updatedAt: ts(nowIso),
    });

    await seedNamedDbDoc(`companies/${COMP_A}/sites/${SITE_A1}/members/${SITE_A1_VIEWER_UID}`, {
      uid: str(SITE_A1_VIEWER_UID),
      companyId: str(COMP_A),
      siteId: str(SITE_A1),
      email: str("viewer.a1@apex.com"),
      displayName: str("Site A1 Viewer"),
      role: str("VIEWER"),
      status: str("APPROVED"),
      approvedByUid: str(SITE_A1_MGR_UID),
      createdAt: ts(nowIso),
      updatedAt: ts(nowIso),
    });

    await seedNamedDbDoc(`companies/${COMP_A}/sites/${SITE_A2}/members/${SITE_A2_MGR_UID}`, {
      uid: str(SITE_A2_MGR_UID),
      companyId: str(COMP_A),
      siteId: str(SITE_A2),
      email: str("mgr.a2@apex.com"),
      displayName: str("Site A2 EHS Manager"),
      role: str("EHS_MANAGER"),
      status: str("APPROVED"),
      approvedByUid: str(COMP_A_ADMIN_UID),
      createdAt: ts(nowIso),
      updatedAt: ts(nowIso),
    });
  }

  function storageFor(uid, email = null) {
    if (!uid) {
      return testEnv.unauthenticatedContext().storage();
    }
    return testEnv.authenticatedContext(uid, email ? { email, email_verified: true } : {}).storage();
  }

  test("Phase 2 [T10]: Storage enforces authentication, MIME/size allowlist, tenant/site isolation, RBAC, and no permanent deletion", async () => {
    await seedMemberships();

    const anonStorage = storageFor(null);
    const compAAdminStorage = storageFor(COMP_A_ADMIN_UID, "admin@apex.com");
    const compBAdminStorage = storageFor(COMP_B_ADMIN_UID, "admin@beta.com");
    const siteA1MgrStorage = storageFor(SITE_A1_MGR_UID, "mgr.a1@apex.com");
    const siteA1OffStorage = storageFor(SITE_A1_OFF_UID, "officer.a1@apex.com");
    const siteA1ViewerStorage = storageFor(SITE_A1_VIEWER_UID, "viewer.a1@apex.com");
    const siteA2MgrStorage = storageFor(SITE_A2_MGR_UID, "mgr.a2@apex.com");
    const platformStorage = storageFor(PLATFORM_ADMIN_UID, "platform.admin@sentinelsafe.io");

    const obsPhotoPath = `companies/${COMP_A}/sites/${SITE_A1}/observations/obs_001/photo_1.jpg`;
    const hiraPdfPath = `companies/${COMP_A}/sites/${SITE_A1}/hira/hira_001/cleanroom_hira.pdf`;
    const jpegBytes = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10]);
    const pdfBytes = Buffer.from("%PDF-1.4\n1 0 obj\n<<>>\nendobj\n");

    // 1. Unauthenticated upload & read DENIED
    await assertFails(anonStorage.ref(obsPhotoPath).put(jpegBytes, { contentType: "image/jpeg" }));

    // 2. Disallowed MIME type (e.g. executable/script) DENIED even for authorized Safety Officer
    await assertFails(
      siteA1OffStorage.ref(`companies/${COMP_A}/sites/${SITE_A1}/observations/obs_001/malware.sh`).put(
        Buffer.from("#!/bin/sh"),
        { contentType: "application/x-sh" }
      )
    );

    // 3. Viewer CANNOT upload EHS attachments
    await assertFails(siteA1ViewerStorage.ref(obsPhotoPath).put(jpegBytes, { contentType: "image/jpeg" }));

    // 4. Cross-company admin and cross-site manager CANNOT upload to Site A1
    await assertFails(compBAdminStorage.ref(obsPhotoPath).put(jpegBytes, { contentType: "image/jpeg" }));
    await assertFails(siteA2MgrStorage.ref(obsPhotoPath).put(jpegBytes, { contentType: "image/jpeg" }));

    // 5. Authorized Safety Officer CAN upload valid JPEG to own site's observation folder
    await assertSucceeds(siteA1OffStorage.ref(obsPhotoPath).put(jpegBytes, { contentType: "image/jpeg" }));

    // 6. Authorized Viewer & Company Admin CAN read/download; Cross-company, Cross-site, Platform Super Admin, and Unauth DENIED
    await assertSucceeds(siteA1ViewerStorage.ref(obsPhotoPath).getDownloadURL());
    await assertSucceeds(compAAdminStorage.ref(obsPhotoPath).getDownloadURL());
    await assertFails(anonStorage.ref(obsPhotoPath).getDownloadURL());
    await assertFails(compBAdminStorage.ref(obsPhotoPath).getDownloadURL());
    await assertFails(siteA2MgrStorage.ref(obsPhotoPath).getDownloadURL());
    await assertFails(platformStorage.ref(obsPhotoPath).getDownloadURL());

    // 7. Safety Officer CANNOT upload HIRA/JSA/WMS PDFs (EHS Manager / Company Admin only)
    await assertFails(siteA1OffStorage.ref(hiraPdfPath).put(pdfBytes, { contentType: "application/pdf" }));

    // 8. Site EHS Manager CAN upload valid HIRA PDF; Safety Officer & Viewer CAN read it
    await assertSucceeds(siteA1MgrStorage.ref(hiraPdfPath).put(pdfBytes, { contentType: "application/pdf" }));
    await assertSucceeds(siteA1OffStorage.ref(hiraPdfPath).getDownloadURL());
    await assertSucceeds(siteA1ViewerStorage.ref(hiraPdfPath).getDownloadURL());

    // 9. Permanent delete of submitted EHS Storage attachment DENIED for ALL roles (including Company Admin & EHS Manager)
    await assertFails(siteA1OffStorage.ref(obsPhotoPath).delete());
    await assertFails(siteA1MgrStorage.ref(obsPhotoPath).delete());
    await assertFails(compAAdminStorage.ref(obsPhotoPath).delete());
  });
});
