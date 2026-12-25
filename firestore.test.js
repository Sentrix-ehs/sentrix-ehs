const { test, describe, before, after } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "demo-no-project";
const DATABASE_ID = "ai-studio-android-sentinel-76a4ef80-0fa8-4433-97e0-ec3ebb7ac5d9";
const SUPER_ADMIN_UID = "super_admin_uid";
const SUPER_ADMIN_EMAIL = process.env.SUPER_ADMIN_EMAIL || "super.admin@example.com";
const OFFICER_UID = "officer_uid";
const OTHER_OFFICER_UID = "officer_two_uid";
const OUTSIDER_UID = "outsider_uid";
const MANAGER_REQ_UID = "manager_req_uid";
const WS_ID = "ws_plant_alpha";

function recentTimestamp(offsetMs = 1500) {
  return new Date(Date.now() - offsetMs);
}

describe("Sentinel Safe Firestore Security Rules", () => {
  let testEnv;

  before(async () => {
    const rules = fs.readFileSync("firestore.rules", "utf8");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: "127.0.0.1",
        port: 8085,
        rules,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  function dbFor(uid, email = null, emailVerified = true) {
    if (!uid) {
      return testEnv.unauthenticatedContext().firestore(DATABASE_ID);
    }
    const tokenOptions = email ? { email, email_verified: emailVerified } : {};
    return testEnv.authenticatedContext(uid, tokenOptions).firestore(DATABASE_ID);
  }

  async function seedWorkspace() {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      const now = recentTimestamp(2000);
      await db.collection("workspaces").doc(WS_ID).set({
        ownerUid: SUPER_ADMIN_UID,
        companyName: "Apex Cleanroom Systems",
        siteName: "Plant Alpha",
        siteLocation: "Pune, India",
        logoBase64: null,
        inviteCode: "ALPHA9",
        openingManDays: 100,
        openingManHours: 800,
        openingWorkingDays: 10,
        companyDisplayName: "Apex Cleanroom Systems",
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("workspaces").doc(WS_ID).collection("members").doc(SUPER_ADMIN_UID).set({
        uid: SUPER_ADMIN_UID,
        workspaceId: WS_ID,
        email: SUPER_ADMIN_EMAIL,
        displayName: "Rajesh Singh",
        role: "SUPERUSER",
        status: "APPROVED",
        approvedByUid: SUPER_ADMIN_UID,
        profilePhotoBase64: "abc123",
        requestedAt: now,
        updatedAt: now,
      });
      await db.collection("workspaces").doc(WS_ID).collection("members").doc(OFFICER_UID).set({
        uid: OFFICER_UID,
        workspaceId: WS_ID,
        email: "officer1@site.com",
        displayName: "Officer One",
        role: "OFFICER",
        status: "APPROVED",
        approvedByUid: SUPER_ADMIN_UID,
        profilePhotoBase64: "abc123",
        requestedAt: now,
        updatedAt: now,
      });
      await db.collection("workspaces").doc(WS_ID).collection("members").doc(OTHER_OFFICER_UID).set({
        uid: OTHER_OFFICER_UID,
        workspaceId: WS_ID,
        email: "officer2@site.com",
        displayName: "Officer Two",
        role: "OFFICER",
        status: "APPROVED",
        approvedByUid: SUPER_ADMIN_UID,
        profilePhotoBase64: "abc123",
        requestedAt: now,
        updatedAt: now,
      });
    });
  }

  test("unauthenticated users are denied everywhere", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const anonDb = dbFor(null);
    await assertFails(anonDb.collection("workspaces").doc(WS_ID).get());
    await assertFails(anonDb.collection("observations").where("workspaceId", "==", WS_ID).get());
    await assertFails(anonDb.collection("workspaceNotifications").where("workspaceId", "==", WS_ID).get());
  });

  test("Super-Admin can create workspace; regular user cannot without approval", async () => {
    await testEnv.clearFirestore();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const outsiderDb = dbFor(OUTSIDER_UID, "regular@example.com");

    await assertFails(
      outsiderDb.collection("workspaces").doc("ws_unauthorized").set({
        ownerUid: OUTSIDER_UID,
        companyName: "Rogue Co",
        siteName: "Site X",
        siteLocation: "Nowhere",
        inviteCode: "ROGUE1",
        createdAt: now,
        updatedAt: now,
      })
    );

    await assertSucceeds(
      superDb.collection("workspaces").doc("ws_super_created").set({
        ownerUid: SUPER_ADMIN_UID,
        companyName: "Sentinel Projects",
        siteName: "Cleanroom Block B",
        siteLocation: "Bengaluru",
        inviteCode: "SAFE26",
        createdAt: now,
        updatedAt: now,
      })
    );
  });

  test("Manager access request workflow enforces Super-Admin approval before workspace creation", async () => {
    await testEnv.clearFirestore();
    const now = recentTimestamp();
    const reqDb = dbFor(MANAGER_REQ_UID, "lead@contractor.com");
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);

    // User submits PENDING request
    await assertSucceeds(
      reqDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).set({
        uid: MANAGER_REQ_UID,
        email: "lead@contractor.com",
        displayName: "Site Lead",
        companyName: "Metro Engineering",
        siteName: "Fab Phase 2",
        siteLocation: "Hyderabad",
        reason: "Leading EHS for Phase 2",
        status: "PENDING",
        reviewedByEmail: "",
        createdAt: now,
        updatedAt: now,
      })
    );

    // User cannot self-approve
    await assertFails(
      reqDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).update({
        status: "APPROVED",
        reviewedByEmail: "lead@contractor.com",
        updatedAt: recentTimestamp(500),
      })
    );

    // Super-Admin approves request
    await assertSucceeds(
      superDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).update({
        status: "APPROVED",
        reviewedByEmail: SUPER_ADMIN_EMAIL,
        updatedAt: recentTimestamp(500),
      })
    );

    // Now approved manager can create workspace
    await assertSucceeds(
      reqDb.collection("workspaces").doc("ws_approved_mgr").set({
        ownerUid: MANAGER_REQ_UID,
        companyName: "Metro Engineering",
        siteName: "Fab Phase 2",
        siteLocation: "Hyderabad",
        inviteCode: "FAB202",
        createdAt: recentTimestamp(200),
        updatedAt: recentTimestamp(200),
      })
    );
  });

  test("Observations allow workspace-wide read, creator/manager edit, and deny outsider", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const officer1Db = dbFor(OFFICER_UID, "officer1@site.com");
    const officer2Db = dbFor(OTHER_OFFICER_UID, "officer2@site.com");
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");

    const obsPayload = {
      workspaceId: WS_ID,
      userId: OFFICER_UID,
      submittedByName: "Officer One",
      serialNumber: 1,
      observationDate: "2026-12-08",
      observationType: "UNSAFE_CONDITION",
      openPhotoIds: [],
      description: "Missing mid-rail on scaffold bay 4",
      category: "Work at Height",
      areaLocation: "Bay 4",
      subcontractorName: "BuildWell",
      responsiblePerson: "Site Foreman",
      correctiveMeasure: "Install mid-rail immediately",
      closingPhotoIds: [],
      complianceDate: "",
      status: "OPEN",
      reportedBy: "Officer One",
      remarks: "",
      createdAt: now,
      updatedAt: now,
    };

    await assertSucceeds(officer1Db.collection("observations").doc("obs_1").set(obsPayload));

    // Teammate in same workspace CAN read/list
    await assertSucceeds(officer2Db.collection("observations").where("workspaceId", "==", WS_ID).get());

    // Teammate CANNOT modify another officer's observation
    await assertFails(
      officer2Db.collection("observations").doc("obs_1").update({
        status: "CLOSED",
        updatedAt: recentTimestamp(500),
      })
    );

    // Manager CAN update observation status
    await assertSucceeds(
      superDb.collection("observations").doc("obs_1").update({
        status: "WORK_IN_PROGRESS",
        updatedAt: recentTimestamp(500),
      })
    );

    // Outsider CANNOT read
    await assertFails(outsiderDb.collection("observations").doc("obs_1").get());
  });

  test("Daily Manpower 24-hour lock denies officer after 24h and allows manager override with reason", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const oldTime = new Date(Date.now() - 25 * 60 * 60 * 1000);
    const docId = `${WS_ID}_2026-12-07`;

    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      await db.collection("dailyManpowerLogs").doc(docId).set({
        workspaceId: WS_ID,
        userId: OFFICER_UID,
        submittedByName: "Officer One",
        dateIso: "2026-12-07",
        dayStaff: 10,
        dayWorkers: 40,
        dayWorkingHours: 8,
        dayManHours: 400,
        nightStaff: 2,
        nightWorkers: 8,
        nightWorkingHours: 8,
        nightManHours: 80,
        manDaysPerDay: 60,
        workingHoursPerDay: 8,
        totalManHoursPerDay: 480,
        remarks: "",
        createdAt: oldTime,
        updatedAt: oldTime,
        lastEditedByUid: "",
        lastEditedByName: "",
        lastEditReason: "",
        editHistoryJson: "[]",
      });
    });

    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);

    // Officer cannot edit after 24h
    await assertFails(
      officerDb.collection("dailyManpowerLogs").doc(docId).update({
        dayWorkers: 45,
        updatedAt: recentTimestamp(500),
      })
    );

    // Manager cannot override after 24h without reason
    await assertFails(
      superDb.collection("dailyManpowerLogs").doc(docId).update({
        dayWorkers: 45,
        lastEditedByUid: SUPER_ADMIN_UID,
        lastEditedByName: "Rajesh Singh",
        lastEditReason: "",
        updatedAt: recentTimestamp(500),
      })
    );

    // Manager CAN override after 24h with valid reason (>= 3 chars)
    await assertSucceeds(
      superDb.collection("dailyManpowerLogs").doc(docId).update({
        dayWorkers: 45,
        lastEditedByUid: SUPER_ADMIN_UID,
        lastEditedByName: "Rajesh Singh",
        lastEditReason: "Corrected night contractor headcount sheet",
        updatedAt: recentTimestamp(500),
      })
    );
  });

  test("Certificates, Safety Library admin gating, and Workspace Notifications work as designed", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);

    // Officer can upload certificate metadata + chunk
    await assertSucceeds(
      officerDb.collection("certificateDocuments").doc("cert_1").set({
        workspaceId: WS_ID,
        userId: OFFICER_UID,
        uploadedBy: "Officer One",
        moduleType: "TPI",
        categoryId: "tpi_crane",
        categoryName: "Mobile Crane",
        documentName: "Crane-01 TPI.pdf",
        contractorName: "LiftCorp",
        documentType: "PDF",
        mimeType: "application/pdf",
        fileExtension: "pdf",
        fileSizeBytes: 12000,
        chunkCount: 1,
        fileRevisionId: "rev_1",
        uploadDateIso: "2026-12-08",
        expiryDateIso: "2027-06-08",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Officer CANNOT write Safety Library custom items (Manager/Owner only)
    const libItem = {
      workspaceId: WS_ID,
      userId: OFFICER_UID,
      createdByName: "Officer One",
      overrideBundledId: "",
      categoryId: "electrical_safety",
      contentType: "POSTER",
      originType: "ADMIN",
      languageSupport: "BILINGUAL",
      workActivity: "Electrical",
      titleEn: "LOTO Poster",
      titleHi: "लोटो पोस्टर",
      shortDescriptionEn: "Lock out before servicing",
      shortDescriptionHi: "काम से पहले लॉक आउट करें",
      safetyMessageEn: "Zero energy verification mandatory",
      safetyMessageHi: "शून्य ऊर्जा जांच अनिवार्य",
      sourceDocument: "Site EHS",
      sourcePages: "1",
      verificationNote: "",
      detailsJson: "{}",
      attachmentType: "NONE",
      attachmentFileName: "",
      attachmentMimeType: "",
      attachmentSizeBytes: 0,
      attachmentChunkCount: 0,
      attachmentRevisionId: "",
      archived: false,
      createdAt: now,
      updatedAt: now,
    };
    await assertFails(officerDb.collection("safetyLibraryItems").doc("lib_1").set(libItem));

    // Manager CAN write Safety Library items
    await assertSucceeds(
      superDb.collection("safetyLibraryItems").doc("lib_1").set({
        ...libItem,
        userId: SUPER_ADMIN_UID,
        createdByName: "Rajesh Singh",
      })
    );

    // Officer CAN read Safety Library items
    await assertSucceeds(officerDb.collection("safetyLibraryItems").where("workspaceId", "==", WS_ID).get());

    // Officer CAN broadcast workspace notification and read workspace notifications
    await assertSucceeds(
      officerDb.collection("workspaceNotifications").doc("notif_1").set({
        workspaceId: WS_ID,
        actorUid: OFFICER_UID,
        actorName: "Officer One",
        moduleKey: "CERTIFICATE",
        actionType: "UPLOADED",
        recordId: "cert_1",
        recordTitle: "Crane-01 TPI.pdf",
        summaryText: "Uploaded TPI certificate for Mobile Crane",
        createdAt: now,
      })
    );
    await assertSucceeds(superDb.collection("workspaceNotifications").where("workspaceId", "==", WS_ID).get());
  });

  test("Zoho-style email pre-approval and invite auto-approval enforce zero-trust server checks", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const preApprovedUid = "preapproved_ehs_uid";
    const preApprovedEmail = "gopi.ehs@gmail.com";
    const preApprovedDb = dbFor(preApprovedUid, preApprovedEmail);
    const randomUid = "random_joiner_uid";
    const randomDb = dbFor(randomUid, "random.user@gmail.com");

    // Regular officer CANNOT create pre-approval entries
    await assertFails(
      officerDb.collection("workspacePreApprovals").doc(preApprovedEmail).set({
        workspaceId: WS_ID,
        email: preApprovedEmail,
        displayName: "Gopi",
        assignedRole: "OFFICER",
        active: true,
        createdByUid: OFFICER_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Manager creates pre-approval entry for Gopi as FIRST_AIDER
    await assertSucceeds(
      superDb.collection("workspacePreApprovals").doc(preApprovedEmail).set({
        workspaceId: WS_ID,
        email: preApprovedEmail,
        displayName: "Gopi",
        assignedRole: "FIRST_AIDER",
        active: true,
        createdByUid: SUPER_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Pre-approved user can read their own pre-approval doc; another user cannot
    await assertSucceeds(preApprovedDb.collection("workspacePreApprovals").doc(preApprovedEmail).get());
    await assertFails(randomDb.collection("workspacePreApprovals").doc(preApprovedEmail).get());

    // Pre-approved user CANNOT escalate role to MANAGER
    await assertFails(
      preApprovedDb.collection("workspaces").doc(WS_ID).collection("members").doc(preApprovedUid).set({
        uid: preApprovedUid,
        workspaceId: WS_ID,
        email: preApprovedEmail,
        displayName: "Gopi",
        role: "MANAGER",
        status: "APPROVED",
        approvedByUid: SUPER_ADMIN_UID,
        profilePhotoBase64: null,
        requestedAt: now,
        updatedAt: now,
      })
    );

    // Pre-approved user CAN self-enroll as APPROVED with exact assignedRole FIRST_AIDER
    await assertSucceeds(
      preApprovedDb.collection("workspaces").doc(WS_ID).collection("members").doc(preApprovedUid).set({
        uid: preApprovedUid,
        workspaceId: WS_ID,
        email: preApprovedEmail,
        displayName: "Gopi",
        role: "FIRST_AIDER",
        status: "APPROVED",
        approvedByUid: SUPER_ADMIN_UID,
        profilePhotoBase64: null,
        requestedAt: now,
        updatedAt: now,
      })
    );

    // Non-pre-approved user CANNOT self-approve while autoApproveInviteJoins is false
    await assertFails(
      randomDb.collection("workspaces").doc(WS_ID).collection("members").doc(randomUid).set({
        uid: randomUid,
        workspaceId: WS_ID,
        email: "random.user@gmail.com",
        displayName: "Random User",
        role: "OFFICER",
        status: "APPROVED",
        approvedByUid: "AUTO_INVITE",
        profilePhotoBase64: null,
        requestedAt: now,
        updatedAt: now,
      })
    );

    // Manager toggles autoApproveInviteJoins = true on workspace
    await assertSucceeds(
      superDb.collection("workspaces").doc(WS_ID).update({
        autoApproveInviteJoins: true,
        updatedAt: recentTimestamp(400),
      })
    );

    // Still CANNOT self-elevate to MANAGER via invite auto-approve
    await assertFails(
      randomDb.collection("workspaces").doc(WS_ID).collection("members").doc(randomUid).set({
        uid: randomUid,
        workspaceId: WS_ID,
        email: "random.user@gmail.com",
        displayName: "Random User",
        role: "MANAGER",
        status: "APPROVED",
        approvedByUid: "AUTO_INVITE",
        profilePhotoBase64: null,
        requestedAt: now,
        updatedAt: now,
      })
    );

    // CAN auto-approve strictly as OFFICER with AUTO_INVITE
    await assertSucceeds(
      randomDb.collection("workspaces").doc(WS_ID).collection("members").doc(randomUid).set({
        uid: randomUid,
        workspaceId: WS_ID,
        email: "random.user@gmail.com",
        displayName: "Random User",
        role: "OFFICER",
        status: "APPROVED",
        approvedByUid: "AUTO_INVITE",
        profilePhotoBase64: null,
        requestedAt: now,
        updatedAt: now,
      })
    );
  });

  test("Org Chart nodes allow Manager edits, all approved member reads, and deny officers/outsiders", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");

    const nodePayload = {
      workspaceId: WS_ID,
      userId: SUPER_ADMIN_UID,
      fullName: "Binu T Mathew",
      designation: "General Manager",
      department: "Management",
      parentNodeId: "",
      tierLevel: 0,
      sortOrder: 1,
      phoneNumber: "+919876543210",
      whatsappNumber: "+919876543210",
      email: "binu.mathew@gmail.com",
      siteZone: "Site Head Office",
      isEmergencyResponder: true,
      autoApproveLogin: false,
      autoApproveRole: "MANAGER",
      notes: "Site Head",
      createdAt: now,
      updatedAt: now,
    };

    // Officer CANNOT create org chart node
    await assertFails(
      officerDb.collection("orgChartNodes").doc("node_gm").set({
        ...nodePayload,
        userId: OFFICER_UID,
      })
    );

    // Manager CAN create org chart node
    await assertSucceeds(superDb.collection("orgChartNodes").doc("node_gm").set(nodePayload));

    // All approved members CAN list and read org chart nodes
    await assertSucceeds(officerDb.collection("orgChartNodes").where("workspaceId", "==", WS_ID).get());
    await assertSucceeds(officerDb.collection("orgChartNodes").doc("node_gm").get());

    // Officer CANNOT edit or delete org chart node
    await assertFails(
      officerDb.collection("orgChartNodes").doc("node_gm").update({
        phoneNumber: "+910000000000",
        updatedAt: recentTimestamp(300),
      })
    );
    await assertFails(officerDb.collection("orgChartNodes").doc("node_gm").delete());

    // Outsider CANNOT read org chart node
    await assertFails(outsiderDb.collection("orgChartNodes").doc("node_gm").get());
  });

  test("HIRA, JSA & WMS PDF reference docs allow Manager writes, approved staff reads, and enforce PDF-only + RBAC", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");

    const refDoc = {
      workspaceId: WS_ID,
      userId: SUPER_ADMIN_UID,
      uploadedBy: "R H Singh Kshatri",
      category: "HIRA",
      title: "Cleanroom AHU Erection HIRA",
      documentNumber: "ICLEAN-HIRA-001",
      revisionNumber: "Rev 02",
      activityOrArea: "Cleanroom Level 2",
      effectiveDateIso: "2026-12-08",
      notes: "Approved by EHS Lead",
      fileName: "cleanroom_ahu_hira.pdf",
      mimeType: "application/pdf",
      fileSizeBytes: 120400,
      chunkCount: 1,
      fileRevisionId: "rev1234567890",
      createdAt: now,
      updatedAt: now,
    };

    const refChunk = {
      workspaceId: WS_ID,
      userId: SUPER_ADMIN_UID,
      documentId: "ref_hira_001",
      fileRevisionId: "rev1234567890",
      chunkIndex: 0,
      totalChunks: 1,
      dataBase64: "JVBERi0xLjQK",
      createdAt: now,
    };

    // Officer CANNOT upload HIRA/JSA/WMS reference document or chunk
    await assertFails(
      officerDb.collection("siteReferenceDocuments").doc("ref_hira_001").set({
        ...refDoc,
        userId: OFFICER_UID,
      })
    );
    await assertFails(
      officerDb.collection("siteReferenceFileChunks").doc("ref_hira_001_rev1234567890_0").set({
        ...refChunk,
        userId: OFFICER_UID,
      })
    );

    // Non-PDF mimeType is REJECTED even for Manager
    await assertFails(
      superDb.collection("siteReferenceDocuments").doc("ref_hira_001").set({
        ...refDoc,
        mimeType: "image/png",
      })
    );

    // Manager CAN upload PDF chunk and metadata
    await assertSucceeds(
      superDb.collection("siteReferenceFileChunks").doc("ref_hira_001_rev1234567890_0").set(refChunk)
    );
    await assertSucceeds(
      superDb.collection("siteReferenceDocuments").doc("ref_hira_001").set(refDoc)
    );

    // Approved Officer CAN list & read both document metadata and PDF chunk
    await assertSucceeds(
      officerDb.collection("siteReferenceDocuments").where("workspaceId", "==", WS_ID).get()
    );
    await assertSucceeds(
      officerDb.collection("siteReferenceFileChunks")
        .where("workspaceId", "==", WS_ID)
        .where("documentId", "==", "ref_hira_001")
        .get()
    );

    // Officer CANNOT update or delete
    await assertFails(
      officerDb.collection("siteReferenceDocuments").doc("ref_hira_001").update({
        revisionNumber: "Rev 03",
        updatedAt: recentTimestamp(300),
      })
    );
    await assertFails(officerDb.collection("siteReferenceDocuments").doc("ref_hira_001").delete());

    // Manager CAN update metadata and delete
    await assertSucceeds(
      superDb.collection("siteReferenceDocuments").doc("ref_hira_001").update({
        revisionNumber: "Rev 03",
        updatedAt: recentTimestamp(300),
      })
    );

    // Outsider CANNOT read
    await assertFails(outsiderDb.collection("siteReferenceDocuments").doc("ref_hira_001").get());
    await assertFails(
      outsiderDb.collection("siteReferenceFileChunks").doc("ref_hira_001_rev1234567890_0").get()
    );
  });

  test("appReleases/current: Super-Admin-only broadcast writes, HTTPS URL validation, signed-in reads", async () => {
    const adminCtx = testEnv.authenticatedContext("platform_admin_uid", {
      email: SUPER_ADMIN_EMAIL,
      email_verified: true,
    });
    const officerCtx = testEnv.authenticatedContext(OFFICER_UID, {
      email: "officer@site.com",
      email_verified: true,
    });
    const unauthCtx = testEnv.unauthenticatedContext();

    const adminDb = adminCtx.firestore();
    const officerDb = officerCtx.firestore();
    const unauthDb = unauthCtx.firestore();

    const validRelease = {
      latestVersionCode: 2,
      latestVersionName: "1.1.0",
      minSupportedVersionCode: 1,
      releaseTitle: "Sentinel Safe v1.1.0 Available",
      releaseNotes: "Fixed Excel/PDF sharing, added photo preview sharing, and parallel updates.",
      updateUrl: "https://play.google.com/store/apps/details?id=com.aistudio.sentinelsafe.qvrmzk",
      forceUpdate: false,
      publishedByEmail: SUPER_ADMIN_EMAIL,
      updatedAt: recentTimestamp(1000),
    };

    // Officer CANNOT write app release broadcast
    await assertFails(officerDb.collection("appReleases").doc("current").set(validRelease));

    // Super-Admin CANNOT write non-HTTPS update URL (security validation)
    await assertFails(
      adminDb.collection("appReleases").doc("current").set({
        ...validRelease,
        updateUrl: "http://insecure.example.com/app.apk",
      })
    );

    // Super-Admin CANNOT write minSupportedVersionCode > latestVersionCode
    await assertFails(
      adminDb.collection("appReleases").doc("current").set({
        ...validRelease,
        minSupportedVersionCode: 5,
      })
    );

    // Super-Admin CAN publish valid release broadcast
    await assertSucceeds(adminDb.collection("appReleases").doc("current").set(validRelease));

    // Any signed-in user CAN get appReleases/current
    await assertSucceeds(officerDb.collection("appReleases").doc("current").get());

    // Unauthenticated user CANNOT get appReleases/current
    await assertFails(unauthDb.collection("appReleases").doc("current").get());

    // Listing or deleting appReleases is DENIED
    await assertFails(officerDb.collection("appReleases").get());
    await assertFails(adminDb.collection("appReleases").doc("current").delete());
  });

  test("workspaceNotifications allow author self-cleanup and manager delete, while denying non-author officer delete", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");

    // Officer creates own notification
    await assertSucceeds(
      officerDb.collection("workspaceNotifications").doc("ntf_officer_1").set({
        workspaceId: WS_ID,
        actorUid: OFFICER_UID,
        actorName: "Officer One",
        moduleKey: "OBSERVATION",
        actionType: "UPLOADED",
        recordId: "obs_123",
        recordTitle: "Cable hazard",
        summaryText: "Logged unsafe condition",
        createdAt: now,
      })
    );

    // Manager creates manager notification
    await assertSucceeds(
      superDb.collection("workspaceNotifications").doc("ntf_manager_1").set({
        workspaceId: WS_ID,
        actorUid: SUPER_ADMIN_UID,
        actorName: "R H Singh Kshatri",
        moduleKey: "SITE_REFERENCE",
        actionType: "UPLOADED",
        recordId: "ref_hira_001",
        recordTitle: "HIRA PDF",
        summaryText: "Uploaded HIRA PDF (Rev 00)",
        createdAt: now,
      })
    );

    // Officer CANNOT delete Manager's notification
    await assertFails(officerDb.collection("workspaceNotifications").doc("ntf_manager_1").delete());

    // Officer CAN delete own notification when deleting own record
    await assertSucceeds(officerDb.collection("workspaceNotifications").doc("ntf_officer_1").delete());

    // Manager CAN delete any workspace notification
    await assertSucceeds(superDb.collection("workspaceNotifications").doc("ntf_manager_1").delete());
  });

  // =========================================================================
  // PHASE 2 MULTI-COMPANY RBAC, TENANT ISOLATION, SOFT-DELETE & AUDIT TESTS
  // =========================================================================

  const COMP_A = "comp_apex_ehs";
  const COMP_B = "comp_beta_build";
  const SITE_A1 = "site_pune_fab";
  const SITE_A2 = "site_chennai_plant";
  const SITE_B1 = "site_mumbai_depot";

  const PLATFORM_ADMIN_UID = "platform_super_admin_uid";
  const COMP_A_ADMIN_UID = "comp_a_admin_uid";
  const COMP_A_VIEWER_UID = "comp_a_viewer_uid";
  const COMP_B_ADMIN_UID = "comp_b_admin_uid";
  const SITE_A1_MGR_UID = "site_a1_ehs_mgr_uid";
  const SITE_A1_OFF_UID = "site_a1_officer_uid";
  const SITE_A1_OFF2_UID = "site_a1_officer2_uid";
  const SITE_A1_VIEWER_UID = "site_a1_viewer_uid";
  const SITE_A2_MGR_UID = "site_a2_ehs_mgr_uid";

  async function seedMultiCompanyWorld() {
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      const now = recentTimestamp(5000);

      // Platform Super Admin registry entry
      await db.collection("platformAdmins").doc(PLATFORM_ADMIN_UID).set({
        uid: PLATFORM_ADMIN_UID,
        email: "platform.admin@sentinelsafe.io",
        displayName: "Platform Super Admin",
        active: true,
        grantedByUid: PLATFORM_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });

      // Company A & Company B
      await db.collection("companies").doc(COMP_A).set({
        companyId: COMP_A,
        companyName: "Apex Cleanroom Systems",
        displayName: "Apex EHS",
        industry: "Semiconductor Cleanroom",
        status: "ACTIVE",
        createdByUid: PLATFORM_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("companies").doc(COMP_B).set({
        companyId: COMP_B,
        companyName: "Beta Infrastructure Ltd",
        displayName: "Beta Infra",
        industry: "Industrial Construction",
        status: "ACTIVE",
        createdByUid: PLATFORM_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });

      // Company-level admins & viewer
      await db.collection("companies").doc(COMP_A).collection("admins").doc(COMP_A_ADMIN_UID).set({
        uid: COMP_A_ADMIN_UID,
        companyId: COMP_A,
        email: "admin@apex.com",
        displayName: "Apex Company Admin",
        role: "COMPANY_ADMIN",
        status: "APPROVED",
        assignedByUid: PLATFORM_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("companies").doc(COMP_A).collection("admins").doc(COMP_A_VIEWER_UID).set({
        uid: COMP_A_VIEWER_UID,
        companyId: COMP_A,
        email: "auditor@apex.com",
        displayName: "Apex Corporate Viewer",
        role: "VIEWER",
        status: "APPROVED",
        assignedByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("companies").doc(COMP_B).collection("admins").doc(COMP_B_ADMIN_UID).set({
        uid: COMP_B_ADMIN_UID,
        companyId: COMP_B,
        email: "admin@beta.com",
        displayName: "Beta Company Admin",
        role: "COMPANY_ADMIN",
        status: "APPROVED",
        assignedByUid: PLATFORM_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });

      // Sites under Company A and Company B
      await db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).set({
        siteId: SITE_A1,
        companyId: COMP_A,
        siteName: "Pune Fab Phase 1",
        siteLocation: "Pune, India",
        status: "ACTIVE",
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A2).set({
        siteId: SITE_A2,
        companyId: COMP_A,
        siteName: "Chennai Cleanroom Plant",
        siteLocation: "Chennai, India",
        status: "ACTIVE",
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("companies").doc(COMP_B).collection("sites").doc(SITE_B1).set({
        siteId: SITE_B1,
        companyId: COMP_B,
        siteName: "Mumbai Logistics Depot",
        siteLocation: "Mumbai, India",
        status: "ACTIVE",
        createdByUid: COMP_B_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });

      // Site A1 members (EHS Manager, Safety Officer w/ First-Aid capability, Officer 2, Viewer)
      const siteA1Members = db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("members");
      await siteA1Members.doc(SITE_A1_MGR_UID).set({
        uid: SITE_A1_MGR_UID,
        companyId: COMP_A,
        siteId: SITE_A1,
        email: "mgr.a1@apex.com",
        displayName: "Site A1 EHS Manager",
        role: "EHS_MANAGER",
        status: "APPROVED",
        capabilities: [],
        canLogFirstAid: true,
        legacyRole: "MANAGER",
        approvedByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await siteA1Members.doc(SITE_A1_OFF_UID).set({
        uid: SITE_A1_OFF_UID,
        companyId: COMP_A,
        siteId: SITE_A1,
        email: "officer1.a1@apex.com",
        displayName: "Site A1 Safety Officer (First Aider)",
        role: "SAFETY_OFFICER",
        status: "APPROVED",
        capabilities: ["FIRST_AIDER"],
        canLogFirstAid: true,
        legacyRole: "FIRST_AIDER",
        approvedByUid: SITE_A1_MGR_UID,
        createdAt: now,
        updatedAt: now,
      });
      await siteA1Members.doc(SITE_A1_OFF2_UID).set({
        uid: SITE_A1_OFF2_UID,
        companyId: COMP_A,
        siteId: SITE_A1,
        email: "officer2.a1@apex.com",
        displayName: "Site A1 Officer Two",
        role: "SAFETY_OFFICER",
        status: "APPROVED",
        capabilities: [],
        canLogFirstAid: true,
        legacyRole: "OFFICER",
        approvedByUid: SITE_A1_MGR_UID,
        createdAt: now,
        updatedAt: now,
      });
      await siteA1Members.doc(SITE_A1_VIEWER_UID).set({
        uid: SITE_A1_VIEWER_UID,
        companyId: COMP_A,
        siteId: SITE_A1,
        email: "viewer.a1@apex.com",
        displayName: "Client HSE Auditor",
        role: "VIEWER",
        status: "APPROVED",
        capabilities: [],
        canLogFirstAid: false,
        approvedByUid: SITE_A1_MGR_UID,
        createdAt: now,
        updatedAt: now,
      });

      // Site A2 EHS Manager
      await db
        .collection("companies").doc(COMP_A)
        .collection("sites").doc(SITE_A2)
        .collection("members").doc(SITE_A2_MGR_UID)
        .set({
          uid: SITE_A2_MGR_UID,
          companyId: COMP_A,
          siteId: SITE_A2,
          email: "mgr.a2@apex.com",
          displayName: "Site A2 EHS Manager",
          role: "EHS_MANAGER",
          status: "APPROVED",
          capabilities: [],
          canLogFirstAid: true,
          approvedByUid: COMP_A_ADMIN_UID,
          createdAt: now,
          updatedAt: now,
        });

      // Seed active observation in Company A / Site A1
      await db
        .collection("companies").doc(COMP_A)
        .collection("sites").doc(SITE_A1)
        .collection("observations").doc("obs_a1_001")
        .set({
          companyId: COMP_A,
          siteId: SITE_A1,
          userId: SITE_A1_OFF_UID,
          description: "Unsecured cable tray near AHU room",
          status: "OPEN",
          isDeleted: false,
          deletedAt: null,
          deletedBy: "",
          deletionReason: "",
          createdAt: now,
          updatedAt: now,
        });
    });
  }

  test("Phase 2 [T1 & T2]: Unauthenticated & cross-company access are strictly denied", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const anonDb = dbFor(null);
    const compBAdminDb = dbFor(COMP_B_ADMIN_UID, "admin@beta.com");
    const compAAdminDb = dbFor(COMP_A_ADMIN_UID, "admin@apex.com");

    // Unauthenticated denied everywhere in multi-company tree
    await assertFails(anonDb.collection("companies").doc(COMP_A).get());
    await assertFails(anonDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).get());
    await assertFails(
      anonDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );

    // Company B Admin CANNOT read Company A profile, sites, observations, reports, or audit logs
    await assertFails(compBAdminDb.collection("companies").doc(COMP_A).get());
    await assertFails(compBAdminDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).get());
    await assertFails(
      compBAdminDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );
    await assertFails(
      compBAdminDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").get()
    );
    await assertFails(compBAdminDb.collection("companies").doc(COMP_A).collection("auditLogs").get());

    // Company B Admin CANNOT create a site or record under Company A
    const now = recentTimestamp();
    await assertFails(
      compBAdminDb.collection("companies").doc(COMP_A).collection("sites").doc("site_hijack").set({
        siteId: "site_hijack",
        companyId: COMP_A,
        siteName: "Hijacked Site",
        siteLocation: "Nowhere",
        status: "ACTIVE",
        createdByUid: COMP_B_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Company A Admin CAN read own company, sites, and site observations
    await assertSucceeds(compAAdminDb.collection("companies").doc(COMP_A).get());
    await assertSucceeds(compAAdminDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).get());
    await assertSucceeds(
      compAAdminDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );
  });

  test("Phase 2 [T3]: Cross-site isolation denies Site A2 manager from reading or writing Site A1 data", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();
    const siteA2MgrDb = dbFor(SITE_A2_MGR_UID, "mgr.a2@apex.com");
    const siteA1MgrDb = dbFor(SITE_A1_MGR_UID, "mgr.a1@apex.com");

    // Site A2 Manager CANNOT read Site A1 profile, members, observations, or auditLogs
    await assertFails(siteA2MgrDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).get());
    await assertFails(
      siteA2MgrDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );
    await assertFails(
      siteA2MgrDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").get()
    );

    // Site A2 Manager CANNOT create records inside Site A1
    await assertFails(
      siteA2MgrDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_cross_site").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        userId: SITE_A2_MGR_UID,
        description: "Unauthorized cross-site insert",
        status: "OPEN",
        isDeleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Site A1 Manager CAN read Site A1 observations
    await assertSucceeds(
      siteA1MgrDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );
  });

  test("Phase 2 [T4]: Legacy userMemberships pointer spoofing and non-workspace record creation are denied", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");

    // Officer CANNOT spoof userMemberships role to MANAGER or SUPERUSER
    await assertFails(
      officerDb.collection("userMemberships").doc(OFFICER_UID).set({
        uid: OFFICER_UID,
        workspaceId: WS_ID,
        role: "SUPERUSER",
        status: "APPROVED",
        updatedAt: now,
      })
    );

    // Outsider CANNOT attach themselves to WS_ID via userMemberships
    await assertFails(
      outsiderDb.collection("userMemberships").doc(OUTSIDER_UID).set({
        uid: OUTSIDER_UID,
        workspaceId: WS_ID,
        role: "OFFICER",
        status: "APPROVED",
        updatedAt: now,
      })
    );

    // Officer CAN mirror exact verified membership (OFFICER + APPROVED)
    await assertSucceeds(
      officerDb.collection("userMemberships").doc(OFFICER_UID).set({
        uid: OFFICER_UID,
        workspaceId: WS_ID,
        role: "OFFICER",
        status: "APPROVED",
        updatedAt: now,
      })
    );

    // Outsider CANNOT create legacy observation with blank or solo workspaceId
    await assertFails(
      outsiderDb.collection("observations").doc("obs_solo_bypass").set({
        workspaceId: OUTSIDER_UID,
        userId: OUTSIDER_UID,
        submittedByName: "Outsider",
        serialNumber: 1,
        observationDate: "2026-12-08",
        observationType: "UNSAFE_CONDITION",
        openPhotoIds: [],
        description: "Solo bypass attempt",
        category: "Housekeeping",
        areaLocation: "Zone X",
        subcontractorName: "",
        responsiblePerson: "",
        correctiveMeasure: "",
        closingPhotoIds: [],
        complianceDate: "",
        status: "OPEN",
        reportedBy: "Outsider",
        remarks: "",
        createdAt: now,
        updatedAt: now,
      })
    );
  });

  test("Phase 2 [T5]: Role escalation, Company Admin assigning admin roles, unverified email, and Platform Super Admin tenant isolation", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();

    const platformDb = dbFor(PLATFORM_ADMIN_UID, "platform.admin@sentinelsafe.io");
    const compAAdminDb = dbFor(COMP_A_ADMIN_UID, "admin@apex.com");
    const siteA1MgrDb = dbFor(SITE_A1_MGR_UID, "mgr.a1@apex.com");
    const officerDb = dbFor(SITE_A1_OFF_UID, "officer1.a1@apex.com");
    const unverifiedSuperDb = dbFor("spoof_uid", SUPER_ADMIN_EMAIL, false);

    // Unverified email claim matching bootstrap admin email CANNOT act as Platform Super Admin
    await assertFails(
      unverifiedSuperDb.collection("companies").doc("comp_spoof").set({
        companyId: "comp_spoof",
        companyName: "Spoofed Corp",
        status: "ACTIVE",
        createdByUid: "spoof_uid",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Company Admin CANNOT assign COMPANY_ADMIN to another user or themselves
    await assertFails(
      compAAdminDb.collection("companies").doc(COMP_A).collection("admins").doc("new_admin_uid").set({
        uid: "new_admin_uid",
        companyId: COMP_A,
        email: "co.admin@apex.com",
        displayName: "Unauthorized Co-Admin",
        role: "COMPANY_ADMIN",
        status: "APPROVED",
        assignedByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertFails(
      compAAdminDb.collection("companies").doc(COMP_A).collection("admins").doc(COMP_A_VIEWER_UID).update({
        role: "COMPANY_ADMIN",
        updatedAt: recentTimestamp(200),
      })
    );
    await assertFails(
      compAAdminDb.collection("platformAdmins").doc(COMP_A_ADMIN_UID).set({
        uid: COMP_A_ADMIN_UID,
        email: "admin@apex.com",
        active: true,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Platform Super Admin CAN assign COMPANY_ADMIN
    await assertSucceeds(
      platformDb.collection("companies").doc(COMP_A).collection("admins").doc("new_admin_uid").set({
        uid: "new_admin_uid",
        companyId: COMP_A,
        email: "co.admin@apex.com",
        displayName: "Approved Co-Admin",
        role: "COMPANY_ADMIN",
        status: "APPROVED",
        assignedByUid: PLATFORM_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Platform Super Admin does NOT get implicit access to tenant site operational EHS records
    await assertFails(
      platformDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );
    await assertFails(
      platformDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_platform_write").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        userId: PLATFORM_ADMIN_UID,
        description: "Platform admin should not write site EHS records",
        isDeleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Safety Officer CANNOT promote self to EHS_MANAGER
    await assertFails(
      officerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("members").doc(SITE_A1_OFF_UID).update({
        role: "EHS_MANAGER",
        updatedAt: recentTimestamp(200),
      })
    );

    // Site EHS Manager CANNOT assign another EHS_MANAGER
    await assertFails(
      siteA1MgrDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("members").doc("new_mgr_uid").set({
        uid: "new_mgr_uid",
        companyId: COMP_A,
        siteId: SITE_A1,
        email: "new.mgr@apex.com",
        displayName: "Unauthorized Manager",
        role: "EHS_MANAGER",
        status: "APPROVED",
        approvedByUid: SITE_A1_MGR_UID,
        createdAt: now,
        updatedAt: now,
      })
    );
  });

  test("Phase 2 [T6]: Viewer has strictly read-only access and is denied all write operations", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();
    const siteViewerDb = dbFor(SITE_A1_VIEWER_UID, "viewer.a1@apex.com");
    const compViewerDb = dbFor(COMP_A_VIEWER_UID, "auditor@apex.com");

    // Both Company Viewer and Site Viewer CAN read authorized records
    await assertSucceeds(
      siteViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );
    await assertSucceeds(
      compViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").get()
    );

    // Site Viewer CANNOT create, update, soft-delete, or delete observations
    await assertFails(
      siteViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_viewer").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        userId: SITE_A1_VIEWER_UID,
        description: "Viewer attempt",
        isDeleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertFails(
      siteViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").update({
        status: "CLOSED",
        updatedAt: recentTimestamp(200),
      })
    );
    await assertFails(
      siteViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").update({
        isDeleted: true,
        deletedAt: now,
        deletedBy: SITE_A1_VIEWER_UID,
        deletionReason: "Viewer attempting soft delete",
        updatedAt: now,
      })
    );
    await assertFails(
      siteViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").delete()
    );

    // Viewer CANNOT create audit logs or modify company reports
    await assertFails(
      compViewerDb.collection("companies").doc(COMP_A).collection("reports").doc("rep_viewer").set({
        companyId: COMP_A,
        siteId: "",
        userId: COMP_A_VIEWER_UID,
        isDeleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertFails(
      siteViewerDb.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("auditLogs").doc("log_viewer").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        entityType: "observations",
        recordId: "obs_a1_001",
        action: "CREATE",
        actorUid: SITE_A1_VIEWER_UID,
        actorEmail: "viewer.a1@apex.com",
        actorRole: "VIEWER",
        previousValuesJson: "{}",
        updatedValuesJson: "{}",
        reason: "",
        timestamp: now,
      })
    );
  });

  test("Phase 2 [T7]: Safety Officer is denied administrative actions and HIRA/JSA/WMS writes while retaining field & First-Aid logging", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();
    const officer1Db = dbFor(SITE_A1_OFF_UID, "officer1.a1@apex.com");
    const officer2Db = dbFor(SITE_A1_OFF2_UID, "officer2.a1@apex.com");

    // Safety Officer (with First-Aid capability) CAN create First Aid & Observation records
    await assertSucceeds(
      officer1Db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("firstAidRecords").doc("fa_001").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        userId: SITE_A1_OFF_UID,
        injuredPersonName: "Worker A",
        treatmentGiven: "Antiseptic dressing",
        isDeleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Safety Officer CANNOT write HIRA/JSA/WMS or Safety Library controlled documents
    await assertFails(
      officer1Db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("siteReferenceDocuments").doc("hira_001").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        userId: SITE_A1_OFF_UID,
        category: "HIRA",
        title: "Unauthorized HIRA",
        isDeleted: false,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Safety Officer CANNOT edit another officer's observation
    await assertFails(
      officer2Db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001").update({
        status: "CLOSED",
        updatedAt: recentTimestamp(200),
      })
    );

    // Safety Officer CANNOT create sites or add members
    await assertFails(
      officer1Db.collection("companies").doc(COMP_A).collection("sites").doc("site_unauth").set({
        siteId: "site_unauth",
        companyId: COMP_A,
        siteName: "Rogue Site",
        siteLocation: "Nowhere",
        status: "ACTIVE",
        createdByUid: SITE_A1_OFF_UID,
        createdAt: now,
        updatedAt: now,
      })
    );
    await assertFails(
      officer1Db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("members").doc("rogue_member").set({
        uid: "rogue_member",
        companyId: COMP_A,
        siteId: SITE_A1,
        email: "rogue@apex.com",
        displayName: "Rogue",
        role: "SAFETY_OFFICER",
        status: "APPROVED",
        approvedByUid: SITE_A1_OFF_UID,
        createdAt: now,
        updatedAt: now,
      })
    );
  });

  test("Phase 2 [T8]: Company Admin can manage own company sites, non-admin staff, and company viewers, but NOT company status or other companies", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();
    const compAAdminDb = dbFor(COMP_A_ADMIN_UID, "admin@apex.com");

    // CAN create new site inside own company
    await assertSucceeds(
      compAAdminDb.collection("companies").doc(COMP_A).collection("sites").doc("site_a3_hyd").set({
        siteId: "site_a3_hyd",
        companyId: COMP_A,
        siteName: "Hyderabad Cleanroom",
        siteLocation: "Hyderabad, India",
        status: "ACTIVE",
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // CAN update own company branding/name
    await assertSucceeds(
      compAAdminDb.collection("companies").doc(COMP_A).update({
        displayName: "Apex Cleanroom Global",
        updatedAt: recentTimestamp(200),
      })
    );

    // CANNOT suspend or alter company lifecycle status (Platform Super Admin only)
    await assertFails(
      compAAdminDb.collection("companies").doc(COMP_A).update({
        status: "SUSPENDED",
        updatedAt: recentTimestamp(200),
      })
    );

    // CAN assign a Company-level VIEWER
    await assertSucceeds(
      compAAdminDb.collection("companies").doc(COMP_A).collection("admins").doc("corp_viewer_2").set({
        uid: "corp_viewer_2",
        companyId: COMP_A,
        email: "vp.hse@apex.com",
        displayName: "VP HSE",
        role: "VIEWER",
        status: "APPROVED",
        assignedByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // CANNOT manage Company B
    await assertFails(
      compAAdminDb.collection("companies").doc(COMP_B).update({
        displayName: "Tampered Beta",
        updatedAt: recentTimestamp(200),
      })
    );
  });

  test("Phase 2 [T9]: High-entropy expiring invites deny expired, exhausted, short, and admin-role tokens", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();
    const futureExpiry = new Date(Date.now() + 24 * 60 * 60 * 1000);
    const pastExpiry = new Date(Date.now() - 60 * 60 * 1000);

    const compAAdminDb = dbFor(COMP_A_ADMIN_UID, "admin@apex.com");
    const joinerDb = dbFor("joiner_uid", "new.officer@apex.com");

    const validToken = "Ab9Xk2Pq7Lm4Nr8Vw5Yz";
    const expiredToken = "Ex9Xk2Pq7Lm4Nr8Vw5Yz";
    const maxedToken = "Mx9Xk2Pq7Lm4Nr8Vw5Yz";

    // Short (< 16 char) token is DENIED
    await assertFails(
      compAAdminDb.collection("companies").doc(COMP_A).collection("invites").doc("SHORT1").set({
        token: "SHORT1",
        companyId: COMP_A,
        siteId: SITE_A1,
        assignedRole: "SAFETY_OFFICER",
        active: true,
        expiresAt: futureExpiry,
        maxUses: 5,
        usedCount: 0,
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Invite assigning COMPANY_ADMIN is DENIED
    await assertFails(
      compAAdminDb.collection("companies").doc(COMP_A).collection("invites").doc(validToken).set({
        token: validToken,
        companyId: COMP_A,
        siteId: SITE_A1,
        assignedRole: "COMPANY_ADMIN",
        active: true,
        expiresAt: futureExpiry,
        maxUses: 1,
        usedCount: 0,
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Valid high-entropy expiring invite succeeds
    await assertSucceeds(
      compAAdminDb.collection("companies").doc(COMP_A).collection("invites").doc(validToken).set({
        token: validToken,
        companyId: COMP_A,
        siteId: SITE_A1,
        assignedRole: "SAFETY_OFFICER",
        active: true,
        expiresAt: futureExpiry,
        maxUses: 3,
        usedCount: 0,
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      })
    );

    // Seed expired and usage-exhausted invites
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      await db.collection("companies").doc(COMP_A).collection("invites").doc(expiredToken).set({
        token: expiredToken,
        companyId: COMP_A,
        siteId: SITE_A1,
        assignedRole: "SAFETY_OFFICER",
        active: true,
        expiresAt: pastExpiry,
        maxUses: 3,
        usedCount: 0,
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
      await db.collection("companies").doc(COMP_A).collection("invites").doc(maxedToken).set({
        token: maxedToken,
        companyId: COMP_A,
        siteId: SITE_A1,
        assignedRole: "SAFETY_OFFICER",
        active: true,
        expiresAt: futureExpiry,
        maxUses: 1,
        usedCount: 1,
        createdByUid: COMP_A_ADMIN_UID,
        createdAt: now,
        updatedAt: now,
      });
    });

    // Verified joiner CAN read valid active non-expired token
    await assertSucceeds(joinerDb.collection("companies").doc(COMP_A).collection("invites").doc(validToken).get());

    // Verified joiner is DENIED expired token and usage-exhausted token
    await assertFails(joinerDb.collection("companies").doc(COMP_A).collection("invites").doc(expiredToken).get());
    await assertFails(joinerDb.collection("companies").doc(COMP_A).collection("invites").doc(maxedToken).get());
  });

  test("Phase 2 [T11]: Permanent EHS record deletion is denied for ALL roles; soft-delete & restore preserve original fields", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();

    const platformDb = dbFor(PLATFORM_ADMIN_UID, "platform.admin@sentinelsafe.io");
    const compAAdminDb = dbFor(COMP_A_ADMIN_UID, "admin@apex.com");
    const siteA1MgrDb = dbFor(SITE_A1_MGR_UID, "mgr.a1@apex.com");
    const officer1Db = dbFor(SITE_A1_OFF_UID, "officer1.a1@apex.com");
    const viewerDb = dbFor(SITE_A1_VIEWER_UID, "viewer.a1@apex.com");

    const obsPath = (db) =>
      db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("observations").doc("obs_a1_001");

    // Permanent delete() DENIED for ALL 5 roles
    await assertFails(platformDb.doc(`companies/${COMP_A}/sites/${SITE_A1}/observations/obs_a1_001`).delete());
    await assertFails(obsPath(compAAdminDb).delete());
    await assertFails(obsPath(siteA1MgrDb).delete());
    await assertFails(obsPath(officer1Db).delete());
    await assertFails(obsPath(viewerDb).delete());

    // Soft-delete WITHOUT deletionReason (>= 3 chars) is DENIED
    await assertFails(
      obsPath(officer1Db).update({
        isDeleted: true,
        deletedAt: now,
        deletedBy: SITE_A1_OFF_UID,
        deletionReason: "",
        updatedAt: now,
      })
    );

    // Soft-delete that attempts to wipe/alter original description is DENIED
    await assertFails(
      obsPath(officer1Db).update({
        description: "Wiped description",
        isDeleted: true,
        deletedAt: now,
        deletedBy: SITE_A1_OFF_UID,
        deletionReason: "Duplicate submission",
        updatedAt: now,
      })
    );

    // Valid soft-delete by creator within 24h SUCCEEDS while preserving original fields
    await assertSucceeds(
      obsPath(officer1Db).update({
        isDeleted: true,
        deletedAt: now,
        deletedBy: SITE_A1_OFF_UID,
        deletionReason: "Duplicate entry logged by mistake",
        updatedAt: now,
      })
    );

    // Safety Officer CANNOT restore a soft-deleted record (EHS Manager / Company Admin only)
    await assertFails(
      obsPath(officer1Db).update({
        isDeleted: false,
        restoredAt: recentTimestamp(200),
        restoredBy: SITE_A1_OFF_UID,
        restoreReason: "Trying to restore myself",
        updatedAt: recentTimestamp(200),
      })
    );

    // Site EHS Manager CAN restore soft-deleted record with valid restoreReason
    await assertSucceeds(
      obsPath(siteA1MgrDb).update({
        isDeleted: false,
        restoredAt: recentTimestamp(200),
        restoredBy: SITE_A1_MGR_UID,
        restoreReason: "Verified valid hazard after field walkdown",
        updatedAt: recentTimestamp(200),
      })
    );
  });

  test("Phase 2 [T12]: Audit trail logs are strictly append-only (no update/delete by any role) and validate actor/reason", async () => {
    await testEnv.clearFirestore();
    await seedMultiCompanyWorld();
    const now = recentTimestamp();

    const platformDb = dbFor(PLATFORM_ADMIN_UID, "platform.admin@sentinelsafe.io");
    const compAAdminDb = dbFor(COMP_A_ADMIN_UID, "admin@apex.com");
    const siteA1MgrDb = dbFor(SITE_A1_MGR_UID, "mgr.a1@apex.com");
    const officer1Db = dbFor(SITE_A1_OFF_UID, "officer1.a1@apex.com");

    const siteLogs = (db) =>
      db.collection("companies").doc(COMP_A).collection("sites").doc(SITE_A1).collection("auditLogs");

    // Spoofing actorUid is DENIED
    await assertFails(
      siteLogs(officer1Db).doc("log_spoof").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        entityType: "observations",
        recordId: "obs_a1_001",
        action: "SOFT_DELETE",
        actorUid: SITE_A1_MGR_UID,
        actorEmail: "mgr.a1@apex.com",
        actorRole: "EHS_MANAGER",
        previousValuesJson: "{\"status\":\"OPEN\"}",
        updatedValuesJson: "{\"isDeleted\":true}",
        reason: "Spoofed actor",
        timestamp: now,
      })
    );

    // Missing reason on SOFT_DELETE audit log is DENIED
    await assertFails(
      siteLogs(officer1Db).doc("log_no_reason").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        entityType: "observations",
        recordId: "obs_a1_001",
        action: "SOFT_DELETE",
        actorUid: SITE_A1_OFF_UID,
        actorEmail: "officer1.a1@apex.com",
        actorRole: "SAFETY_OFFICER",
        previousValuesJson: "{\"status\":\"OPEN\"}",
        updatedValuesJson: "{\"isDeleted\":true}",
        reason: "",
        timestamp: now,
      })
    );

    // Valid append-only audit log creation SUCCEEDS
    await assertSucceeds(
      siteLogs(siteA1MgrDb).doc("log_valid_001").set({
        companyId: COMP_A,
        siteId: SITE_A1,
        entityType: "observations",
        recordId: "obs_a1_001",
        action: "SOFT_DELETE",
        actorUid: SITE_A1_MGR_UID,
        actorEmail: "mgr.a1@apex.com",
        actorRole: "EHS_MANAGER",
        previousValuesJson: "{\"status\":\"OPEN\",\"isDeleted\":false}",
        updatedValuesJson: "{\"status\":\"OPEN\",\"isDeleted\":true}",
        reason: "Duplicate submission verified by EHS Manager",
        clientSource: "android-client-untrusted",
        timestamp: now,
      })
    );

    // Updating or deleting auditLogs is DENIED for ALL roles (including Company Admin & Platform Super Admin)
    await assertFails(
      siteLogs(siteA1MgrDb).doc("log_valid_001").update({ reason: "Tampered reason" })
    );
    await assertFails(
      siteLogs(compAAdminDb).doc("log_valid_001").update({ reason: "Admin tampered reason" })
    );
    await assertFails(siteLogs(siteA1MgrDb).doc("log_valid_001").delete());
    await assertFails(siteLogs(compAAdminDb).doc("log_valid_001").delete());
    await assertFails(siteLogs(platformDb).doc("log_valid_001").delete());
  });

  test("ICLEAN EHS DOCUMENTS: teammates upload & read PDF/Excel/Image/DOCX; unsupported types blocked; Admins-only delete", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();

    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officer1Db = dbFor(OFFICER_UID, "officer1@site.com");
    const officer2Db = dbFor(OTHER_OFFICER_UID, "officer2@site.com");
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");
    const anonDb = dbFor(null);

    const validExcelDoc = {
      workspaceId: WS_ID,
      userId: OFFICER_UID,
      uploadedByName: "Officer One",
      title: "Monthly PPE Inspection Register",
      category: "CHECKLIST_REGISTER",
      notes: "Updated for December shift",
      fileName: "monthly_ppe_register.xlsx",
      fileType: "EXCEL",
      fileExtension: "xlsx",
      mimeType: "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
      fileSizeBytes: 84200,
      chunkCount: 1,
      fileRevisionId: "rev_excel_001",
      createdAt: now,
      updatedAt: now,
    };

    const validChunk = {
      workspaceId: WS_ID,
      userId: OFFICER_UID,
      documentId: "idoc_excel_001",
      fileRevisionId: "rev_excel_001",
      chunkIndex: 0,
      totalChunks: 1,
      dataBase64: "UEsDBBQAAAAI",
      createdAt: now,
    };

    // Approved teammate (Officer) CAN upload valid Excel, PDF, Image, and DOCX documents + chunks
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocumentChunks").doc("idoc_excel_001_rev_excel_001_0").set(validChunk)
    );
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_excel_001").set(validExcelDoc)
    );
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_docx_001").set({
        ...validExcelDoc,
        title: "Work Method Statement Draft",
        category: "SOP_POLICY",
        fileName: "wms_draft.docx",
        fileType: "DOCX",
        fileExtension: "docx",
        mimeType: "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        fileRevisionId: "rev_docx_001",
      })
    );
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_img_001").set({
        ...validExcelDoc,
        title: "Cleanroom Evacuation Map",
        category: "SITE_PHOTO_MAP",
        fileName: "evacuation_map.png",
        fileType: "IMAGE",
        fileExtension: "png",
        mimeType: "image/png",
        fileRevisionId: "rev_img_001",
      })
    );
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_pdf_001").set({
        ...validExcelDoc,
        title: "ISO 45001 Audit Checklist",
        category: "AUDIT_INSPECTION",
        fileName: "iso45001_audit.pdf",
        fileType: "PDF",
        fileExtension: "pdf",
        mimeType: "application/pdf",
        fileRevisionId: "rev_pdf_001",
      })
    );

    // Teammate CAN broadcast ICLEAN_DOCS workspace notification
    await assertSucceeds(
      officer1Db.collection("workspaceNotifications").doc("ntf_iclean_doc_1").set({
        workspaceId: WS_ID,
        actorUid: OFFICER_UID,
        actorName: "Officer One",
        moduleKey: "ICLEAN_DOCS",
        actionType: "UPLOADED",
        recordId: "idoc_excel_001",
        recordTitle: "EXCEL · Monthly PPE Inspection Register",
        summaryText: "Shared EXCEL file in ICLEAN EHS DOCUMENTS",
        createdAt: now,
      })
    );

    // Unsupported file types (e.g., APK / ZIP / spoofed MIME mismatch) are DENIED
    await assertFails(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_bad_apk").set({
        ...validExcelDoc,
        fileName: "payload.apk",
        fileType: "APK",
        fileExtension: "apk",
        mimeType: "application/vnd.android.package-archive",
      })
    );
    await assertFails(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_bad_mismatch").set({
        ...validExcelDoc,
        fileName: "fake.pdf",
        fileType: "PDF",
        fileExtension: "pdf",
        mimeType: "image/png",
      })
    );

    // Another logged-in teammate in the SAME workspace CAN list & read docs + chunks
    await assertSucceeds(
      officer2Db.collection("icleanEhsDocuments").where("workspaceId", "==", WS_ID).get()
    );
    await assertSucceeds(
      officer2Db.collection("icleanEhsDocumentChunks")
        .where("workspaceId", "==", WS_ID)
        .where("documentId", "==", "idoc_excel_001")
        .get()
    );

    // Unauthenticated & outside-workspace users CANNOT read or upload
    await assertFails(anonDb.collection("icleanEhsDocuments").doc("idoc_excel_001").get());
    await assertFails(outsiderDb.collection("icleanEhsDocuments").doc("idoc_excel_001").get());
    await assertFails(
      outsiderDb.collection("icleanEhsDocuments").where("workspaceId", "==", WS_ID).get()
    );
    await assertFails(
      outsiderDb.collection("icleanEhsDocuments").doc("idoc_outsider").set({
        ...validExcelDoc,
        userId: OUTSIDER_UID,
      })
    );

    // Non-admin teammates (even the uploader) CANNOT delete documents or chunks
    await assertFails(officer1Db.collection("icleanEhsDocuments").doc("idoc_excel_001").delete());
    await assertFails(officer2Db.collection("icleanEhsDocuments").doc("idoc_excel_001").delete());
    await assertFails(
      officer1Db.collection("icleanEhsDocumentChunks").doc("idoc_excel_001_rev_excel_001_0").delete()
    );

    // Workspace Admin (SUPERUSER / MANAGER) CAN delete documents and chunks
    await assertSucceeds(
      superDb.collection("icleanEhsDocumentChunks").doc("idoc_excel_001_rev_excel_001_0").delete()
    );
    await assertSucceeds(
      superDb.collection("icleanEhsDocuments").doc("idoc_excel_001").delete()
    );
  });

  test("UserProfile first-login details: self-only read/write, cross-user denied", async () => {
    await testEnv.clearFirestore();
    const now = recentTimestamp();
    const officer1Db = dbFor(OFFICER_UID, "officer1@site.com");
    const officer2Db = dbFor(OTHER_OFFICER_UID, "officer2@site.com");
    const phoneOnlyDb = dbFor("phone_user_uid");

    const profilePayload = {
      uid: OFFICER_UID,
      fullName: "Ramesh Kumar",
      designation: "EHS Engineer",
      phoneNumber: "+919876543210",
      department: "Cleanroom Operations",
      employeeId: "EMP-4021",
      email: "officer1@site.com",
      profileCompleted: true,
      createdAt: now,
      updatedAt: now,
    };

    // Owner CAN create & read own profile
    await assertSucceeds(officer1Db.collection("userProfiles").doc(OFFICER_UID).set(profilePayload));
    await assertSucceeds(officer1Db.collection("userProfiles").doc(OFFICER_UID).get());

    // Phone-authenticated user (no email) CAN create own profile
    await assertSucceeds(
      phoneOnlyDb.collection("userProfiles").doc("phone_user_uid").set({
        ...profilePayload,
        uid: "phone_user_uid",
        email: "",
      })
    );

    // Another user CANNOT read, list, or overwrite someone else's profile
    await assertFails(officer2Db.collection("userProfiles").doc(OFFICER_UID).get());
    await assertFails(officer2Db.collection("userProfiles").get());
    await assertFails(
      officer2Db.collection("userProfiles").doc(OFFICER_UID).update({
        designation: "Tampered",
        updatedAt: recentTimestamp(200),
      })
    );
  });

  test("Manager access requests enforce 24-hour validity on Super-Admin approval and allow expired resubmission", async () => {
    await testEnv.clearFirestore();
    const expiredTime = new Date(Date.now() - 25 * 60 * 60 * 1000);
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const reqDb = dbFor(MANAGER_REQ_UID, "lead@contractor.com");

    // Seed a 25-hour-old PENDING manager request
    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      await db.collection("managerAccessRequests").doc(MANAGER_REQ_UID).set({
        uid: MANAGER_REQ_UID,
        email: "lead@contractor.com",
        phoneNumber: "+919876500000",
        displayName: "Site Lead",
        companyName: "Metro Engineering",
        siteName: "Fab Phase 2",
        siteLocation: "Hyderabad",
        reason: "Need site setup",
        status: "PENDING",
        reviewedByEmail: "",
        expiresAt: new Date(expiredTime.getTime() + 24 * 60 * 60 * 1000),
        createdAt: expiredTime,
        updatedAt: expiredTime,
      });
    });

    // Super-Admin CANNOT approve a PENDING request older than 24 hours
    await assertFails(
      superDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).update({
        status: "APPROVED",
        reviewedByEmail: SUPER_ADMIN_EMAIL,
        updatedAt: recentTimestamp(500),
      })
    );

    // Applicant CAN resubmit expired PENDING request with fresh timestamps
    const freshNow = recentTimestamp(1000);
    await assertSucceeds(
      reqDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).update({
        displayName: "Site Lead",
        email: "lead@contractor.com",
        phoneNumber: "+919876500000",
        companyName: "Metro Engineering",
        siteName: "Fab Phase 2",
        siteLocation: "Hyderabad",
        reason: "Renewed request",
        status: "PENDING",
        reviewedByEmail: "",
        expiresAt: new Date(freshNow.getTime() + 24 * 60 * 60 * 1000),
        createdAt: freshNow,
        updatedAt: freshNow,
      })
    );

    // Now within 24 hours, Super-Admin CAN approve
    await assertSucceeds(
      superDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).update({
        status: "APPROVED",
        reviewedByEmail: SUPER_ADMIN_EMAIL,
        updatedAt: recentTimestamp(300),
      })
    );
  });

  test("ICLEAN EHS DOCUMENTS: custom + Category by teammates and Rename by uploader/Admin only", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officer1Db = dbFor(OFFICER_UID, "officer1@site.com");
    const officer2Db = dbFor(OTHER_OFFICER_UID, "officer2@site.com");

    // Any approved teammate CAN create a custom category
    await assertSucceeds(
      officer1Db.collection("icleanEhsCategories").doc("cat_cleanroom_sop").set({
        workspaceId: WS_ID,
        userId: OFFICER_UID,
        createdByName: "Officer One",
        name: "Cleanroom SOPs",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Another teammate CANNOT rename Officer One's category, while creator & Admin CAN
    await assertFails(
      officer2Db.collection("icleanEhsCategories").doc("cat_cleanroom_sop").update({
        name: "Hijacked Category",
        updatedAt: recentTimestamp(300),
      })
    );
    await assertSucceeds(
      officer1Db.collection("icleanEhsCategories").doc("cat_cleanroom_sop").update({
        name: "Cleanroom Protocols",
        updatedAt: recentTimestamp(250),
      })
    );
    await assertSucceeds(
      superDb.collection("icleanEhsCategories").doc("cat_cleanroom_sop").update({
        name: "Cleanroom Standard Ops",
        updatedAt: recentTimestamp(200),
      })
    );

    // Teammate CAN upload document using the custom category
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_custom_cat").set({
        workspaceId: WS_ID,
        userId: OFFICER_UID,
        uploadedByName: "Officer One",
        title: "HEPA Filter Checklist",
        category: "Cleanroom Standard Ops",
        notes: "",
        fileName: "hepa_checklist.pdf",
        fileType: "PDF",
        fileExtension: "pdf",
        mimeType: "application/pdf",
        fileSizeBytes: 24000,
        chunkCount: 1,
        fileRevisionId: "rev_hepa_001",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Non-uploader non-admin teammate CANNOT rename document
    await assertFails(
      officer2Db.collection("icleanEhsDocuments").doc("idoc_custom_cat").update({
        title: "Unauthorized Rename",
        updatedAt: recentTimestamp(150),
      })
    );

    // Uploader CAN rename own document
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_custom_cat").update({
        title: "HEPA Filter Verification Rev 2",
        updatedAt: recentTimestamp(120),
      })
    );

    // Admin CAN also rename any workspace document
    await assertSucceeds(
      superDb.collection("icleanEhsDocuments").doc("idoc_custom_cat").update({
        title: "HEPA Filter Master Rev 3",
        updatedAt: recentTimestamp(80),
      })
    );
  });

  test("ICLEAN EHS DOCUMENTS: preset + custom tags (max 10) on create & Admin/uploader-only tag updates", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const officer1Db = dbFor(OFFICER_UID, "officer1@site.com");
    const officer2Db = dbFor(OTHER_OFFICER_UID, "officer2@site.com");
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);

    // Teammate CAN upload document with preset + custom tags (<= 10)
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_tagged_001").set({
        workspaceId: WS_ID,
        userId: OFFICER_UID,
        uploadedByName: "Officer One",
        title: "Crane TPI Lifting Certificate",
        category: "AUDIT_INSPECTION",
        notes: "Valid Q4 lifting inspection",
        tags: ["Lifting", "TPI", "Phase-2", "Bay-4"],
        fileName: "crane_tpi.pdf",
        fileType: "PDF",
        fileExtension: "pdf",
        mimeType: "application/pdf",
        fileSizeBytes: 42000,
        chunkCount: 1,
        fileRevisionId: "rev_tagged_001",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Teammate CANNOT upload document with more than 10 tags
    await assertFails(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_too_many_tags").set({
        workspaceId: WS_ID,
        userId: OFFICER_UID,
        uploadedByName: "Officer One",
        title: "Overtagged Doc",
        category: "GENERAL_EHS",
        notes: "",
        tags: ["t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "t11"],
        fileName: "overtagged.pdf",
        fileType: "PDF",
        fileExtension: "pdf",
        mimeType: "application/pdf",
        fileSizeBytes: 12000,
        chunkCount: 1,
        fileRevisionId: "rev_overtagged_001",
        createdAt: now,
        updatedAt: now,
      })
    );

    // Non-uploader non-admin CANNOT edit document tags
    await assertFails(
      officer2Db.collection("icleanEhsDocuments").doc("idoc_tagged_001").update({
        tags: ["Tampered"],
        updatedAt: recentTimestamp(150),
      })
    );

    // Uploader CAN edit tags on own document
    await assertSucceeds(
      officer1Db.collection("icleanEhsDocuments").doc("idoc_tagged_001").update({
        tags: ["Lifting", "TPI", "Phase-2", "Urgent"],
        updatedAt: recentTimestamp(120),
      })
    );

    // Admin CAN also edit tags on any workspace document
    await assertSucceeds(
      superDb.collection("icleanEhsDocuments").doc("idoc_tagged_001").update({
        tags: ["Lifting", "TPI", "Audit"],
        updatedAt: recentTimestamp(80),
      })
    );
  });

  test("Daily Manpower & Permit Summary writes are restricted strictly to Super Admin while teammates can read", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");

    const permitPayload = {
      workspaceId: WS_ID,
      userId: SUPER_ADMIN_UID,
      submittedByName: "Rajesh Singh",
      serialNumber: 1,
      customSerial: "PTW-01",
      dateIso: "2026-12-12",
      dayHotWork: 2,
      dayGeneralCold: 5,
      dayLifting: 1,
      dayHeight: 3,
      dayOtherPermits: 0,
      totalDayPermits: 13,
      nightHotWork: 0,
      nightGeneralCold: 2,
      nightLifting: 0,
      nightHeight: 1,
      nightOtherPermits: 0,
      totalNightPermits: 4,
      grandTotal: 17,
      remarks: "All verified",
      customCategoriesJson: JSON.stringify({
        labels: { hotWork: "Hot Work", generalCold: "Cold", lifting: "Lifting", height: "Height", other: "Other" },
        extras: [{ id: "cat_1", name: "Confined Space", day: 2, night: 1 }],
      }),
      createdAt: now,
      updatedAt: now,
      lastEditedByUid: "",
      lastEditedByName: "",
      lastEditReason: "",
      editHistoryJson: "[]",
    };

    // Officer CANNOT create Daily Permit Summary
    await assertFails(
      officerDb.collection("dailyPermitLogs").doc(`${WS_ID}_2026-12-12`).set({
        ...permitPayload,
        userId: OFFICER_UID,
      })
    );

    // Super Admin CAN create Daily Permit Summary with customCategoriesJson
    await assertSucceeds(
      superDb.collection("dailyPermitLogs").doc(`${WS_ID}_2026-12-12`).set(permitPayload)
    );

    // Approved Officer CAN read & list Daily Permit Summary
    await assertSucceeds(
      officerDb.collection("dailyPermitLogs").where("workspaceId", "==", WS_ID).get()
    );

    // Officer CANNOT update or delete Daily Permit Summary
    await assertFails(
      officerDb.collection("dailyPermitLogs").doc(`${WS_ID}_2026-12-12`).update({
        dayHotWork: 99,
        updatedAt: recentTimestamp(200),
      })
    );
    await assertFails(
      officerDb.collection("dailyPermitLogs").doc(`${WS_ID}_2026-12-12`).delete()
    );

    // Outsider CANNOT read
    await assertFails(
      outsiderDb.collection("dailyPermitLogs").doc(`${WS_ID}_2026-12-12`).get()
    );

    // Super Admin CAN delete
    await assertSucceeds(
      superDb.collection("dailyPermitLogs").doc(`${WS_ID}_2026-12-12`).delete()
    );
  });

  test("TATA QR CODES allow approved teammates full CRUD with URL validation and deny outsiders", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const now = recentTimestamp();
    const officer1Db = dbFor(OFFICER_UID, "officer1@site.com");
    const officer2Db = dbFor(OTHER_OFFICER_UID, "officer2@site.com");
    const outsiderDb = dbFor(OUTSIDER_UID, "outsider@other.com");

    const qrPayload = {
      workspaceId: WS_ID,
      userId: OFFICER_UID,
      submittedByName: "Officer One",
      title: "Lifting Tools & Tackles Inspection Register",
      url: "https://forms.office.com/r/i5ikzxuUsN?origin=QRCode",
      category: "Inspection",
      sourceType: "LINK",
      qrImageBase64: null,
      sortOrder: 1,
      createdAt: now,
      updatedAt: now,
    };

    // Approved teammate CAN add TATA QR link
    await assertSucceeds(
      officer1Db.collection("tataQrCodes").doc("qr_01").set(qrPayload)
    );

    // Non-HTTP(S) URL is REJECTED
    await assertFails(
      officer1Db.collection("tataQrCodes").doc("qr_bad_url").set({
        ...qrPayload,
        url: "javascript:alert(1)",
      })
    );

    // Another approved teammate CAN read, edit title/link, and delete
    await assertSucceeds(
      officer2Db.collection("tataQrCodes").where("workspaceId", "==", WS_ID).get()
    );
    await assertSucceeds(
      officer2Db.collection("tataQrCodes").doc("qr_01").update({
        title: "Lifting Tools Inspection (Updated)",
        updatedAt: recentTimestamp(200),
      })
    );

    // Outsider CANNOT read or create
    await assertFails(outsiderDb.collection("tataQrCodes").doc("qr_01").get());
    await assertFails(
      outsiderDb.collection("tataQrCodes").doc("qr_outsider").set({
        ...qrPayload,
        userId: OUTSIDER_UID,
      })
    );

    // Approved teammate CAN delete
    await assertSucceeds(officer2Db.collection("tataQrCodes").doc("qr_01").delete());
  });

  test("Super Admin can remove Declined Manager Workspace requests while non-Super-Admin cannot", async () => {
    await testEnv.clearFirestore();
    const now = recentTimestamp();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");

    await testEnv.withSecurityRulesDisabled(async (ctx) => {
      const db = ctx.firestore(DATABASE_ID);
      await db.collection("managerAccessRequests").doc(MANAGER_REQ_UID).set({
        uid: MANAGER_REQ_UID,
        email: "declined@contractor.com",
        displayName: "Declined User",
        companyName: "Test Co",
        siteName: "Site Z",
        siteLocation: "City",
        reason: "Test",
        status: "DECLINED",
        reviewedByEmail: SUPER_ADMIN_EMAIL,
        createdAt: now,
        updatedAt: now,
      });
    });

    // Regular user CANNOT delete another user's manager request
    await assertFails(officerDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).delete());

    // Super Admin CAN delete Declined manager request
    await assertSucceeds(superDb.collection("managerAccessRequests").doc(MANAGER_REQ_UID).delete());
  });

  test("Workspace pcPortalUrl allows Super Admin HTTPS updates, rejects non-HTTPS URLs, and denies officers", async () => {
    await testEnv.clearFirestore();
    await seedWorkspace();
    const superDb = dbFor(SUPER_ADMIN_UID, SUPER_ADMIN_EMAIL);
    const officerDb = dbFor(OFFICER_UID, "officer1@site.com");

    // Officer CANNOT set pcPortalUrl
    await assertFails(
      officerDb.collection("workspaces").doc(WS_ID).update({
        pcPortalUrl: "https://example.github.io/sentinel-safe/",
        updatedAt: recentTimestamp(200),
      })
    );

    // Super Admin CANNOT set non-HTTPS or javascript: pcPortalUrl
    await assertFails(
      superDb.collection("workspaces").doc(WS_ID).update({
        pcPortalUrl: "javascript:alert(1)",
        updatedAt: recentTimestamp(200),
      })
    );
    await assertFails(
      superDb.collection("workspaces").doc(WS_ID).update({
        pcPortalUrl: "http://insecure.example.com",
        updatedAt: recentTimestamp(200),
      })
    );

    // Super Admin CAN save valid HTTPS pcPortalUrl and clear it to empty string
    await assertSucceeds(
      superDb.collection("workspaces").doc(WS_ID).update({
        pcPortalUrl: "https://sentrix-ehs.github.io/sentrix-ehs/",
        updatedAt: recentTimestamp(200),
      })
    );
    await assertSucceeds(
      superDb.collection("workspaces").doc(WS_ID).update({
        pcPortalUrl: "",
        updatedAt: recentTimestamp(100),
      })
    );
  });
});
