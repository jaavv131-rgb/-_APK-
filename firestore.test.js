const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("public_profiles").where("publicDirectory", "==", true).get());
  await assertFails(unauth.collection("posts").where("visibility", "==", "public").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Unauth",
      membershipCode: "THW-0000",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Private user PII isolation: owner can read/update; another user is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد الشامي",
      email: "ahmad@example.com",
      governorate: "درعا",
      membershipCode: "THW-2026-ALICE",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      governorate: "دمشق",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or mutate Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").where("userId", "==", ALICE_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      membershipCode: "THW-HACKED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Public profiles and follow relationships enforce ownership and bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد",
      handle: "@ahmad",
      governorate: "درعا",
      followersCount: 0,
      followingCount: 0,
      online: true,
      publicDirectory: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "ليلى",
      handle: "@layla",
      governorate: "دمشق",
      followersCount: 0,
      followingCount: 0,
      online: true,
      publicDirectory: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("public_profiles").where("publicDirectory", "==", true).get());

  // Follow edge
  const followId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("follows").doc(followId).set({
      followerId: ALICE_UID,
      targetId: BOB_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot forge follow for someone else
  await assertFails(
    aliceDb.collection("follows").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerId: BOB_UID,
      targetId: ALICE_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Chats and messages enforce participantIds isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const participants = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").set({
      createdBy: ALICE_UID,
      title: "محادثة بصرى",
      peerName: "ليلى",
      peerOnline: true,
      participantIds: participants,
      lastMessage: "مرحبا",
      lastSenderId: ALICE_UID,
      unreadCount: 1,
      wallpaperRegion: "DARAA",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("chats").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Charlie cannot list or read Alice-Bob chat
  await assertFails(charlieDb.collection("chats").doc("chat_1").get());
  await assertFails(charlieDb.collection("chats").get());

  // Message creation & reading
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      senderName: "أحمد",
      participantIds: participants,
      text: "أهلاً بك في ثورة بلس",
      attachmentType: "NONE",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    bobDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .where("participantIds", "array-contains", BOB_UID)
      .get()
  );

  await assertFails(charlieDb.collection("chats").doc("chat_1").collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("chats").doc("chat_1").collection("messages").get());
  const charlieMsgs = await assertSucceeds(
    charlieDb
      .collection("chats")
      .doc("chat_1")
      .collection("messages")
      .where("participantIds", "array-contains", CHARLIE_UID)
      .get()
  );
  if (charlieMsgs.size !== 0) {
    throw new Error("Charlie should see 0 messages from Alice/Bob thread");
  }
});

test("Social posts, likes, and comments enforce schema and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "أحمد",
      governorate: "درعا",
      visibility: "public",
      content: "من قلب مدرج بصرى الشام!",
      likesCount: 0,
      commentsCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List public posts
  await assertSucceeds(aliceDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(aliceDb.collection("posts").get());

  // Bob likes post_1 and increments counter
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID).set({
      userId: BOB_UID,
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot delete Alice's post or edit content
  await assertFails(bobDb.collection("posts").doc("post_1").delete());
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      content: "تم التعديل",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob adds comment
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "ليلى",
      text: "تحية كبيرة!",
      createdAt: new Date(Date.now() - 1000),
    })
  );
});

test("Support tickets and replies isolate access to ticket owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").set({
      ticketNumber: "THW-TKT-1001",
      userId: ALICE_UID,
      userName: "أحمد",
      userEmail: "ahmad@example.com",
      title: "مشكلة في مزامنة الخلفية",
      description: "أحتاج مساعدة في تحديث خلفية بصرى.",
      status: "OPEN",
      repliesCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("support_tickets").doc("tkt_1").get());
  await assertFails(bobDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").collection("replies").doc("rep_1").set({
      ticketId: "tkt_1",
      ticketOwnerId: ALICE_UID,
      senderId: ALICE_UID,
      senderName: "أحمد",
      senderRole: "USER",
      message: "تم إرفاق التفاصيل الإضافية.",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").collection("replies").where("ticketOwnerId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("support_tickets").doc("tkt_1").collection("replies").doc("rep_1").get());
});

test("Subscriptions, payment requests, trial config, and developer dashboard enforce strict zero-trust rules", async () => {
  const DEV_UID = "dev_uid_smadya";
  const DEV_EMAIL = "smadya005@gmail.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const fakeDevDb = testEnv.authenticatedContext("fake_dev", { email: DEV_EMAIL, email_verified: false }).firestore();
  const devDb = testEnv.authenticatedContext(DEV_UID, { email: DEV_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);
  const nextMonth = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);

  // 1. Developer initializes platform trial & pricing config; normal users & unverified email denied
  await assertFails(
    aliceDb.collection("app_config").doc("platform_settings").set({
      trialEnabled: true,
      trialDurationDays: 30,
      trialStartAt: now,
      trialEndAt: nextMonth,
      updatedAt: now,
    })
  );
  await assertFails(
    fakeDevDb.collection("app_config").doc("platform_settings").set({
      trialEnabled: false,
      trialDurationDays: 0,
      trialStartAt: now,
      trialEndAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    devDb.collection("app_config").doc("platform_settings").set({
      trialEnabled: true,
      trialDurationDays: 30,
      trialStartAt: now,
      trialEndAt: nextMonth,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("platform_settings").get());

  // 2. Normal user CANNOT write/grant themselves a subscription
  await assertFails(
    aliceDb.collection("subscriptions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      userName: "Alice",
      planType: "YEARLY",
      status: "ACTIVE",
      startAt: now,
      endAt: nextMonth,
      updatedAt: now,
    })
  );

  // 3. Normal user CAN submit a PENDING payment request but CANNOT self-approve or forge another user
  await assertFails(
    aliceDb.collection("subscription_requests").doc("req_forged").set({
      requestCode: "THW-PAY-999999",
      userId: ALICE_UID,
      userName: "Alice",
      paymentMethod: "SHAM_CASH",
      planDuration: "MONTHLY",
      amountSyp: 500,
      transactionRef: "TX-123456",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("subscription_requests").doc("req_1").set({
      requestCode: "THW-PAY-100001",
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      paymentMethod: "SHAM_CASH",
      planDuration: "MONTHLY",
      amountSyp: 500,
      transactionRef: "SHAM-987654",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("subscription_requests").doc("req_1").update({
      status: "APPROVED",
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("subscription_requests").doc("req_1").get());

  // 4. Alice can create a NEW_PAYMENT developer notification for herself, but CANNOT read developer_notifications
  await assertSucceeds(
    aliceDb.collection("developer_notifications").doc("notif_1").set({
      type: "NEW_PAYMENT",
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      paymentMethod: "SHAM_CASH",
      amountSyp: 500,
      planDuration: "MONTHLY",
      requestCode: "THW-PAY-100001",
      message: "طلب اشتراك جديد",
      read: false,
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("developer_notifications").doc("notif_1").get());
  await assertFails(aliceDb.collection("developer_notifications").get());

  // 5. Developer CAN read all requests, notifications, list users, approve request, activate subscription, and write audit log
  await assertSucceeds(devDb.collection("developer_notifications").get());
  await assertSucceeds(devDb.collection("subscription_requests").get());
  await assertSucceeds(devDb.collection("users").get());
  await assertSucceeds(
    devDb.collection("subscription_requests").doc("req_1").update({
      status: "APPROVED",
      reviewedBy: DEV_EMAIL,
      updatedAt: new Date(Date.now()),
    })
  );
  await assertSucceeds(
    devDb.collection("subscriptions").doc(ALICE_UID).set({
      userId: ALICE_UID,
      userName: "Alice",
      userEmail: "alice@example.com",
      planType: "MONTHLY",
      status: "ACTIVE",
      sourceRequestId: "req_1",
      grantedBy: DEV_EMAIL,
      startAt: now,
      endAt: nextMonth,
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("subscriptions").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("subscriptions").doc(ALICE_UID).get());
  await assertSucceeds(
    devDb.collection("admin_audit_logs").doc("audit_1").set({
      actorEmail: DEV_EMAIL,
      action: "APPROVE_SUBSCRIPTION",
      targetId: ALICE_UID,
      details: "Approved MONTHLY plan",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("admin_audit_logs").get());
});

test("Public site_content and apk_releases are readable by visitors, writable only by developer, and user_notifications are isolated", async () => {
  const DEV_UID = "dev_uid_smadya";
  const DEV_EMAIL = "smadya005@gmail.com";
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const devDb = testEnv.authenticatedContext(DEV_UID, { email: DEV_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    aliceDb.collection("apk_releases").doc("v1_0").set({
      versionName: "1.0",
      versionCode: 1,
      sha256: "abc",
      downloadUrl: "/downloads/thawra-plus-v1.0.apk",
      isLatest: true,
      createdAt: now,
    })
  );
  await assertSucceeds(
    devDb.collection("apk_releases").doc("v1_0").set({
      versionName: "1.0",
      versionCode: 1,
      fileName: "thawra-plus-v1.0.apk",
      fileSizeBytes: 34977081,
      sha256: "458694d5e27ec2503d53571fd7d8cb128b333c1abfe6ccb1a695d37a465bede0",
      downloadUrl: "/downloads/thawra-plus-v1.0.apk",
      isLatest: true,
      publishedBy: DEV_EMAIL,
      createdAt: now,
    })
  );
  await assertSucceeds(
    devDb.collection("app_config").doc("site_content").set({
      heroTitleAr: "ثورة بلس | THAWRA PLUS",
      updatedAt: now,
    })
  );

  // Public visitors can read APK releases and site_content without login
  await assertSucceeds(unauthDb.collection("apk_releases").get());
  await assertSucceeds(unauthDb.collection("app_config").doc("site_content").get());
  // Visitors cannot read payment_settings or users
  await assertFails(unauthDb.collection("app_config").doc("payment_settings").get());

  // User notifications: developer writes for Alice; Bob cannot read Alice's alert
  await assertFails(
    aliceDb.collection("user_notifications").doc("un_1").set({
      targetUserId: ALICE_UID,
      title: "Fake",
      message: "Nope",
      createdAt: now,
    })
  );
  await assertSucceeds(
    devDb.collection("user_notifications").doc("un_1").set({
      targetUserId: ALICE_UID,
      title: "تم التفعيل",
      message: "مرحباً بك في ثورة بلس",
      senderEmail: DEV_EMAIL,
      createdAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("user_notifications").doc("un_1").get());
  await assertFails(bobDb.collection("user_notifications").doc("un_1").get());
});


